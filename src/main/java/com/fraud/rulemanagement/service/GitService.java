package com.fraud.rulemanagement.service;

import com.fraud.rulemanagement.entity.Deployment;
import com.fraud.rulemanagement.entity.Rule;
import lombok.extern.slf4j.Slf4j;
import org.eclipse.jgit.api.Git;
import org.eclipse.jgit.api.errors.GitAPIException;
import org.eclipse.jgit.lib.Repository;
import org.eclipse.jgit.lib.StoredConfig;
import org.eclipse.jgit.revwalk.RevCommit;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import jakarta.annotation.PostConstruct;
import java.io.File;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.stream.Collectors;

@Service
@Slf4j
@org.springframework.context.annotation.Profile("!local")
public class GitService implements RuleDeploymentService {

    @Value("${git.repository.path:./business-service-repo}")
    private String repositoryPath;

    @Value("${git.repository.rules.path:src/main/resources/rules}")
    private String rulesPath;

    @PostConstruct
    public void initializeRepository() {
        try {
            File repoDir = new File(repositoryPath);
            if (!repoDir.exists()) {
                if (!repoDir.mkdirs()) {
                    throw new IOException("Failed to create repository directory: " + repoDir.getAbsolutePath());
                }
            }

            File gitDir = new File(repoDir, ".git");
            File rulesDir = new File(repoDir, rulesPath);
            if (!rulesDir.exists() && !rulesDir.mkdirs()) {
                throw new IOException("Failed to create rules directory: " + rulesDir.getAbsolutePath());
            }

            if (!gitDir.exists()) {
                try (Git git = Git.init().setDirectory(repoDir).call()) {
                    Path readme = repoDir.toPath().resolve("README.md");
                    if (!Files.exists(readme)) {
                        Files.writeString(readme, "# Business Service Rule Repository\n", StandardCharsets.UTF_8);
                    }
                    git.add().addFilepattern(".").call();
                    git.commit().setMessage("Initial commit").call();
                    configureIdentityIfMissing(git.getRepository());
                    log.info("Initialized local git repository at {}", repoDir.getAbsolutePath());
                }
            }
        } catch (Exception ex) {
            throw new IllegalStateException("Failed to initialize git repository", ex);
        }
    }

    @Override
    public String deployRules(List<Rule> rules, Deployment deployment) {
        return commitRulesToGit(rules, deployment);
    }

    @Override
    public void rollback() {
        rollbackWorkingTree();
    }

    public String commitRulesToGit(List<Rule> rules, Deployment deployment) {
        File repoDir = new File(repositoryPath);
        File rulesDir = new File(repoDir, rulesPath);

        try (Git git = Git.open(repoDir)) {
            configureIdentityIfMissing(git.getRepository());
            deleteAllDrlFiles(rulesDir.toPath());

            for (Rule rule : rules) {
                if (Boolean.TRUE.equals(rule.getEnabled())) {
                    Path drlFile = rulesDir.toPath().resolve(rule.getRuleName() + ".drl");
                    Files.writeString(drlFile, rule.getDrlContent(), StandardCharsets.UTF_8);
                }
            }

            git.add().addFilepattern(rulesPath).call();

            String commitMessage = String.format(
                "Deploy rules - %s\n\nDeployment ID: %d\nDeployed by: %s\nRules: %s",
                deployment.getDeploymentName(),
                deployment.getId(),
                deployment.getDeployedBy(),
                rules.stream().map(Rule::getRuleName).collect(Collectors.joining(", "))
            );

            RevCommit commit = git.commit().setMessage(commitMessage).call();
            pushIfRemoteConfigured(git);
            log.info("Committed deployment {} to git with commit {}", deployment.getId(), commit.getName());
            return commit.getName();
        } catch (Exception ex) {
            rollbackWorkingTree();
            throw new RuntimeException("Failed to commit rules to git: " + ex.getMessage(), ex);
        }
    }

    public void rollbackWorkingTree() {
        File repoDir = new File(repositoryPath);
        if (!new File(repoDir, ".git").exists()) {
            return;
        }

        try (Git git = Git.open(repoDir)) {
            git.reset().setMode(org.eclipse.jgit.api.ResetCommand.ResetType.HARD).call();
            git.clean().setCleanDirectories(true).setIgnore(false).call();
            log.info("Rolled back working tree changes in git repository");
        } catch (Exception ex) {
            log.warn("Failed to rollback working tree: {}", ex.getMessage());
        }
    }

    private void deleteAllDrlFiles(Path rulesDir) throws IOException {
        if (!Files.exists(rulesDir)) {
            Files.createDirectories(rulesDir);
        }

        try (var stream = Files.list(rulesDir)) {
            stream.filter(path -> path.getFileName().toString().endsWith(".drl"))
                .forEach(path -> {
                    try {
                        Files.deleteIfExists(path);
                    } catch (IOException e) {
                        throw new RuntimeException("Failed to delete DRL file " + path, e);
                    }
                });
        }
    }

    private void pushIfRemoteConfigured(Git git) {
        try {
            StoredConfig config = git.getRepository().getConfig();
            String remoteUrl = config.getString("remote", "origin", "url");
            if (remoteUrl != null && !remoteUrl.isBlank()) {
                git.push().setRemote("origin").call();
                log.info("Pushed latest rules commit to origin");
            } else {
                log.info("No git remote configured, skipping push");
            }
        } catch (GitAPIException ex) {
            log.warn("Push failed: {}", ex.getMessage());
        }
    }

    private void configureIdentityIfMissing(Repository repository) throws IOException {
        StoredConfig config = repository.getConfig();
        boolean changed = false;

        if (isBlank(config.getString("user", null, "name"))) {
            config.setString("user", null, "name", "rule-management-service");
            changed = true;
        }

        if (isBlank(config.getString("user", null, "email"))) {
            config.setString("user", null, "email", "rule-management-service@local");
            changed = true;
        }

        if (changed) {
            config.save();
        }
    }

    private boolean isBlank(String value) {
        return value == null || value.isBlank();
    }
}
