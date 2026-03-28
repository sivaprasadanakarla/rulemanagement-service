package com.fraud.rulemanagement.integration;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ArrayNode;
import com.fasterxml.jackson.databind.node.ObjectNode;
import com.fraud.rulemanagement.entity.Rule;
import com.fraud.rulemanagement.enums.RuleStatus;
import com.fraud.rulemanagement.repository.RuleAuditLogRepository;
import com.fraud.rulemanagement.repository.RuleRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class RuleManagementIntegrationTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @Autowired
    private RuleRepository ruleRepository;

    @Autowired
    private RuleAuditLogRepository auditLogRepository;

    @BeforeEach
    void setup() {
        auditLogRepository.deleteAll();
        ruleRepository.deleteAll();
    }

    @Test
    void completeRuleLifecycleCreateSubmitApproveDeploy() throws Exception {
        String createPayload = buildCreateRulePayload(
            "HighAmountForeignTransaction",
            "Flag high amount transactions",
            buildRuleJson(
                List.of(condition("amount", ">", 10000)),
                List.of(action("setRiskLevel", "HIGH"))
            ),
            "john.maker@example.com",
            100,
            true
        );

        String createResponse = mockMvc.perform(post("/api/rules")
                .contentType(MediaType.APPLICATION_JSON)
                .content(createPayload))
            .andExpect(status().isCreated())
            .andReturn()
            .getResponse()
            .getContentAsString();

        String ruleId = objectMapper.readTree(createResponse).get("id").asText();

        mockMvc.perform(put("/api/rules/{id}/submit", ruleId)
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"submittedBy\":\"john.maker@example.com\"}"))
            .andExpect(status().isOk());

        mockMvc.perform(put("/api/rules/{id}/approve", ruleId)
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"approvedBy\":\"jane.checker@example.com\",\"comments\":\"approved\"}"))
            .andExpect(status().isOk());

        mockMvc.perform(post("/api/deployments")
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"ruleIds\":[\"" + ruleId + "\"],\"deployedBy\":\"admin@example.com\"}"))
            .andExpect(status().isCreated());

        Rule deployedRule = ruleRepository.findById(ruleId).orElseThrow();
        assertThat(deployedRule.getStatus()).isEqualTo(RuleStatus.DEPLOYED);
        assertThat(auditLogRepository.findByRuleIdOrderByPerformedAtDesc(ruleId)).hasSizeGreaterThanOrEqualTo(4);
    }

    @Test
    void makerCheckerValidationRejectWhenSamePersonApproves() throws Exception {
        String ruleId = createAndSubmitRule("MakerCheckerRule", "same.person@example.com");

        mockMvc.perform(put("/api/rules/{id}/approve", ruleId)
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"approvedBy\":\"same.person@example.com\",\"comments\":\"self approve\"}"))
            .andExpect(status().isBadRequest());
    }

    @Test
    void cannotApproveDraftDirectly() throws Exception {
        String createPayload = buildCreateRulePayload(
            "DraftApprovalRule",
            "test",
            buildRuleJson(
                List.of(condition("amount", ">", 100)),
                List.of(action("setRiskLevel", "LOW"))
            ),
            "maker@example.com",
            null,
            null
        );

        String createResponse = mockMvc.perform(post("/api/rules")
                .contentType(MediaType.APPLICATION_JSON)
                .content(createPayload))
            .andExpect(status().isCreated())
            .andReturn()
            .getResponse()
            .getContentAsString();

        String ruleId = objectMapper.readTree(createResponse).get("id").asText();

        mockMvc.perform(put("/api/rules/{id}/approve", ruleId)
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"approvedBy\":\"checker@example.com\",\"comments\":\"not allowed\"}"))
            .andExpect(status().isBadRequest());
    }

    @Test
    void drlConversionWithMultipleConditionsAndActions() throws Exception {
        String createPayload = buildCreateRulePayload(
            "ComplexDrlRule",
            "test",
            buildRuleJson(
                List.of(
                    condition("amount", ">", 10000),
                    condition("merchantCountry", "!=", "US")
                ),
                List.of(
                    action("setRiskLevel", "HIGH"),
                    action("flagTransaction", true),
                    action("addTag", "foreign_high_amount")
                )
            ),
            "maker2@example.com",
            null,
            null
        );

        String createResponse = mockMvc.perform(post("/api/rules")
                .contentType(MediaType.APPLICATION_JSON)
                .content(createPayload))
            .andExpect(status().isCreated())
            .andReturn()
            .getResponse()
            .getContentAsString();

        String ruleId = objectMapper.readTree(createResponse).get("id").asText();

        mockMvc.perform(put("/api/rules/{id}/submit", ruleId)
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"submittedBy\":\"maker2@example.com\"}"))
            .andExpect(status().isOk());

        Rule rule = ruleRepository.findById(ruleId).orElseThrow();
        assertThat(rule.getDrlContent()).contains("unit TransactionUnit;");
        assertThat(rule.getDrlContent()).contains("$t: /transactions[amount > 10000, merchantCountry != \"US\"]");
        assertThat(rule.getDrlContent()).contains("modify($t) {");
        assertThat(rule.getDrlContent()).contains("setRiskLevel(\"HIGH\")");
        assertThat(rule.getDrlContent()).contains("setFlagged(true)");
        assertThat(rule.getDrlContent()).contains("$t.getTags().add(\"foreign_high_amount\");");
    }

    @Test
    void deploymentWithMultipleRules() throws Exception {
        String rule1 = createAndApproveRule("DeployRuleOne", "maker1@example.com", "checker1@example.com");
        String rule2 = createAndApproveRule("DeployRuleTwo", "maker2@example.com", "checker2@example.com");

        String deployResponse = mockMvc.perform(post("/api/deployments")
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"ruleIds\":[\"" + rule1 + "\",\"" + rule2 + "\"],\"deployedBy\":\"admin@example.com\"}"))
            .andExpect(status().isCreated())
            .andReturn()
            .getResponse()
            .getContentAsString();

        JsonNode node = objectMapper.readTree(deployResponse);
        assertThat(node.get("status").asText()).isEqualTo("SUCCESS");
        assertThat(node.get("ruleCount").asInt()).isEqualTo(2);
    }

    @Test
    void auditLogCreatedOnStateChanges() throws Exception {
        String ruleId = createAndApproveRule("AuditLifecycleRule", "audit.maker@example.com", "audit.checker@example.com");

        mockMvc.perform(get("/api/rules/{id}/audit", ruleId))
            .andExpect(status().isOk())
            .andExpect(result -> {
                JsonNode array = objectMapper.readTree(result.getResponse().getContentAsString());
                List<String> actions = array.findValuesAsText("action");
                assertThat(actions).contains("APPROVED", "SUBMITTED_FOR_APPROVAL", "CREATED");
            });
    }

    private String createAndSubmitRule(String ruleName, String makerEmail) throws Exception {
        String createPayload = buildCreateRulePayload(
            ruleName,
            "test",
            buildRuleJson(
                List.of(condition("amount", ">", 500)),
                List.of(action("setRiskLevel", "MEDIUM"))
            ),
            makerEmail,
            null,
            null
        );

        String createResponse = mockMvc.perform(post("/api/rules")
                .contentType(MediaType.APPLICATION_JSON)
                .content(createPayload))
            .andExpect(status().isCreated())
            .andReturn()
            .getResponse()
            .getContentAsString();

        String ruleId = objectMapper.readTree(createResponse).get("id").asText();

        mockMvc.perform(put("/api/rules/{id}/submit", ruleId)
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"submittedBy\":\"" + makerEmail + "\"}"))
            .andExpect(status().isOk());
        return ruleId;
    }

    private String createAndApproveRule(String ruleName, String makerEmail, String checkerEmail) throws Exception {
        String ruleId = createAndSubmitRule(ruleName, makerEmail);
        mockMvc.perform(put("/api/rules/{id}/approve", ruleId)
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"approvedBy\":\"" + checkerEmail + "\",\"comments\":\"approved\"}"))
            .andExpect(status().isOk());
        return ruleId;
    }

    private String buildCreateRulePayload(
        String ruleName,
        String description,
        String ruleJson,
        String createdBy,
        Integer priority,
        Boolean enabled
    ) throws Exception {
        Map<String, Object> payload = new LinkedHashMap<>();
        payload.put("ruleName", ruleName);
        payload.put("description", description);
        payload.put("ruleJson", ruleJson);
        payload.put("createdBy", createdBy);
        if (priority != null) {
            payload.put("priority", priority);
        }
        if (enabled != null) {
            payload.put("enabled", enabled);
        }
        return objectMapper.writeValueAsString(payload);
    }

    private String buildRuleJson(List<Map<String, Object>> conditions, List<Map<String, Object>> actions) throws Exception {
        ObjectNode root = objectMapper.createObjectNode();
        ArrayNode conditionsNode = root.putArray("conditions");
        for (Map<String, Object> condition : conditions) {
            conditionsNode.add(objectMapper.valueToTree(condition));
        }
        ArrayNode actionsNode = root.putArray("actions");
        for (Map<String, Object> action : actions) {
            actionsNode.add(objectMapper.valueToTree(action));
        }
        return objectMapper.writeValueAsString(root);
    }

    private Map<String, Object> condition(String field, String operator, Object value) {
        Map<String, Object> map = new LinkedHashMap<>();
        map.put("field", field);
        map.put("operator", operator);
        map.put("value", value);
        return map;
    }

    private Map<String, Object> action(String type, Object value) {
        Map<String, Object> map = new LinkedHashMap<>();
        map.put("type", type);
        map.put("value", value);
        return map;
    }
}
