package com.fraud.rulemanagement.service;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fraud.rulemanagement.entity.Rule;
import com.fraud.rulemanagement.exception.DrlConversionException;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;

@Service
@RequiredArgsConstructor
public class DrlConverterService {

    private static final String DRL_PACKAGE = "package com.fraud.rules;";
    private static final String DRL_UNIT = "unit TransactionUnit;";
    private static final String DRL_IMPORT = "import com.fraud.model.Transaction;";

    private final ObjectMapper objectMapper;

    public String convertRuleJsonToDrl(Rule rule) {
        try {
            JsonNode root = objectMapper.readTree(rule.getRuleJson());
            JsonNode conditions = root.get("conditions");
            JsonNode actions = root.get("actions");

            if (conditions == null || !conditions.isArray() || conditions.isEmpty()) {
                throw new DrlConversionException("Rule JSON must include at least one condition");
            }
            if (actions == null || !actions.isArray() || actions.isEmpty()) {
                throw new DrlConversionException("Rule JSON must include at least one action");
            }

            StringBuilder drl = new StringBuilder();
            drl.append(DRL_PACKAGE).append("\n\n");
            drl.append(DRL_UNIT).append("\n\n");
            drl.append(DRL_IMPORT).append("\n\n");
            drl.append("rule \"").append(rule.getRuleName()).append("\"\n");
            drl.append("    salience ").append(rule.getPriority() == null ? 100 : rule.getPriority()).append("\n");
            drl.append("when\n");
            drl.append("    $t: /transactions[")
                .append(String.join(", ", buildConditionFragments(conditions)))
                .append("]\n");
            drl.append("then\n");

            ActionFragments actionFragments = buildActionFragments(actions);
            if (!actionFragments.modifySetters().isEmpty()) {
                drl.append("    modify($t) {\n");
                for (int i = 0; i < actionFragments.modifySetters().size(); i++) {
                    String setter = actionFragments.modifySetters().get(i);
                    String suffix = (i < actionFragments.modifySetters().size() - 1) ? "," : "";
                    drl.append("        ").append(setter).append(suffix).append("\n");
                }
                drl.append("    };\n");
            }

            for (String actionLine : actionFragments.additionalLines()) {
                drl.append("    ").append(actionLine).append("\n");
            }

            drl.append("end\n");
            return drl.toString();
        } catch (DrlConversionException ex) {
            throw ex;
        } catch (Exception ex) {
            throw new DrlConversionException("Failed to convert rule JSON to DRL: " + ex.getMessage(), ex);
        }
    }

    public void validateJson(String ruleJson) {
        try {
            objectMapper.readTree(ruleJson);
        } catch (Exception ex) {
            throw new DrlConversionException("ruleJson must be a valid JSON string", ex);
        }
    }

    private List<String> buildConditionFragments(JsonNode conditions) {
        List<String> fragments = new ArrayList<>();
        for (JsonNode condition : conditions) {
            String field = readRequiredText(condition, "field");
            String operator = normalizeOperator(readRequiredText(condition, "operator"));
            JsonNode valueNode = condition.get("value");
            if (valueNode == null || valueNode.isNull()) {
                throw new DrlConversionException("Condition value is required");
            }
            String value = valueNode.isNumber() || valueNode.isBoolean()
                ? valueNode.asText()
                : quote(valueNode.asText());
            fragments.add(field + " " + operator + " " + value);
        }
        return fragments;
    }

    private ActionFragments buildActionFragments(JsonNode actions) {
        List<String> modifySetters = new ArrayList<>();
        List<String> additionalLines = new ArrayList<>();

        Iterator<JsonNode> iterator = actions.iterator();
        while (iterator.hasNext()) {
            JsonNode action = iterator.next();
            String type = readRequiredText(action, "type");
            JsonNode valueNode = action.get("value");
            if (valueNode == null || valueNode.isNull()) {
                throw new DrlConversionException("Action value is required for type: " + type);
            }

            switch (type) {
                case "setRiskLevel" -> modifySetters.add("setRiskLevel(" + quote(valueNode.asText()) + ")");
                case "flagTransaction" -> modifySetters.add("setFlagged(" + valueNode.asBoolean() + ")");
                case "addTag" -> additionalLines.add("$t.getTags().add(" + quote(valueNode.asText()) + ");");
                default -> throw new DrlConversionException("Unsupported action type: " + type);
            }
        }

        if (modifySetters.isEmpty() && additionalLines.isEmpty()) {
            throw new DrlConversionException("Rule JSON must include at least one action");
        }

        return new ActionFragments(modifySetters, additionalLines);
    }

    private String readRequiredText(JsonNode node, String fieldName) {
        JsonNode child = node.get(fieldName);
        if (child == null || child.asText().isBlank()) {
            throw new DrlConversionException("Missing required field: " + fieldName);
        }
        return child.asText();
    }

    private String normalizeOperator(String operator) {
        return "=".equals(operator) ? "==" : operator;
    }

    private String quote(String value) {
        return "\"" + value.replace("\"", "\\\"") + "\"";
    }

    private record ActionFragments(List<String> modifySetters, List<String> additionalLines) {
    }
}
