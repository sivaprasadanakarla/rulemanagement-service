package com.fraud.rulemanagement.service;

import com.fraud.rulemanagement.entity.Deployment;
import com.fraud.rulemanagement.entity.Rule;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Service;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.List;

@Service
@Profile("local")
@Slf4j
public class LocalFileSystemDeploymentService implements RuleDeploymentService {

    @Value("${deployment.local.rules.path:/Users/bhavani/Desktop/fraudapp/bamoeruleengine/src/main/resources}")
    private String localRulesPath;

    @Override
    public String deployRules(List<Rule> rules, Deployment deployment) {
        Path rulesDir = Paths.get(localRulesPath);

        try {
            if (!Files.exists(rulesDir)) {
                Files.createDirectories(rulesDir);
                log.info("Created local rules directory: {}", rulesDir.toAbsolutePath());
            }

            for (Rule rule : rules) {
                if (Boolean.TRUE.equals(rule.getEnabled())) {
                    Path drlFile = rulesDir.resolve(rule.getRuleName() + ".drl");
                    Files.writeString(drlFile, rule.getDrlContent(), StandardCharsets.UTF_8);
                    log.debug("Written DRL file: {}", drlFile.toAbsolutePath());
                }
            }

            String deployId = "local-" + LocalDateTime.now().format(DateTimeFormatter.ofPattern("yyyy-MM-dd'T'HH-mm-ss"));
            log.info("Local deployment {} completed. {} rule(s) written to {}",
                deployId,
                rules.stream().filter(r -> Boolean.TRUE.equals(r.getEnabled())).count(),
                rulesDir.toAbsolutePath());
            return deployId;

        } catch (IOException ex) {
            throw new RuntimeException("Failed to deploy rules to local filesystem: " + ex.getMessage(), ex);
        }
    }

    @Override
    public void rollback() {
        log.info("Local filesystem deployment does not support rollback — no action taken");
    }
}
