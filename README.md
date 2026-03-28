# Rule Management Service

Spring Boot 3.2 based Rule Management Service for fraud detection workflows with maker-checker approval and DRL deployment to a local Git repository.

## Features

- Full rule lifecycle: `DRAFT -> PENDING_APPROVAL -> APPROVED -> DEPLOYED`
- Rejection flow from `PENDING_APPROVAL -> REJECTED`
- Maker-checker validation: approver cannot be creator
- JSON to DRL conversion on submit (not on draft save)
- Deployment of approved rules to local Git repository
- Full audit trail for lifecycle transitions

## Tech Stack

- Java 17
- Spring Boot 3.2.x
- Spring Data JPA + Hibernate
- MySQL 8+
- JGit
- Maven

## Project Structure

```text
rule-management-service/
├── pom.xml
├── src/main/java/com/fraud/rulemanagement/
│   ├── config/
│   ├── controller/
│   ├── dto/request/
│   ├── dto/response/
│   ├── entity/
│   ├── enums/
│   ├── exception/
│   ├── repository/
│   ├── service/
│   └── RuleManagementApplication.java
├── src/main/resources/application.properties
└── src/test/
```

## MySQL Setup

### 1. Create Database

```sql
CREATE DATABASE fbrules CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci;
```

### 2. Use Database

```sql
USE fbrules;
```

### 3. Create Tables

```sql
CREATE TABLE rules (
    id VARCHAR(36) PRIMARY KEY,
    rule_name VARCHAR(255) NOT NULL UNIQUE,
    description TEXT,
    rule_json TEXT NOT NULL,
    drl_content TEXT,
    status VARCHAR(50) NOT NULL DEFAULT 'DRAFT',
    priority INT DEFAULT 100,
    enabled TINYINT(1) DEFAULT 1,
    created_by VARCHAR(255) NOT NULL,
    created_at DATETIME NOT NULL,
    updated_by VARCHAR(255),
    updated_at DATETIME,
    submitted_at DATETIME,
    approved_by VARCHAR(255),
    approved_at DATETIME,
    rejected_by VARCHAR(255),
    rejected_at DATETIME,
    rejection_reason TEXT,
    deployed_at DATETIME,
    deployed_by VARCHAR(255),
    INDEX idx_status (status),
    INDEX idx_created_at (created_at)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

CREATE TABLE rule_audit_log (
    id BIGINT PRIMARY KEY AUTO_INCREMENT,
    rule_id VARCHAR(36) NOT NULL,
    action VARCHAR(50) NOT NULL,
    performed_by VARCHAR(255) NOT NULL,
    performed_at DATETIME NOT NULL,
    old_status VARCHAR(50),
    new_status VARCHAR(50),
    comments TEXT,
    INDEX idx_rule_id (rule_id),
    INDEX idx_performed_at (performed_at),
    CONSTRAINT fk_rule_audit_rule FOREIGN KEY (rule_id) REFERENCES rules(id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

CREATE TABLE deployments (
    id BIGINT PRIMARY KEY AUTO_INCREMENT,
    deployment_name VARCHAR(255) NOT NULL,
    deployed_at DATETIME NOT NULL,
    deployed_by VARCHAR(255) NOT NULL,
    git_commit_hash VARCHAR(40),
    status VARCHAR(50) NOT NULL,
    rule_count INT NOT NULL,
    error_message TEXT,
    INDEX idx_deployed_at (deployed_at),
    INDEX idx_status (status)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

CREATE TABLE deployment_rules (
    deployment_id BIGINT NOT NULL,
    rule_id VARCHAR(36) NOT NULL,
    rule_name VARCHAR(255) NOT NULL,
    PRIMARY KEY (deployment_id, rule_id),
    CONSTRAINT fk_deployment_rules_deployment FOREIGN KEY (deployment_id) REFERENCES deployments(id),
    CONSTRAINT fk_deployment_rules_rule FOREIGN KEY (rule_id) REFERENCES rules(id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;
```

## Configuration

Edit `src/main/resources/application.properties` for local credentials:

```properties
spring.datasource.url=jdbc:mysql://localhost:3306/fbrules?useSSL=false&serverTimezone=UTC&allowPublicKeyRetrieval=true
spring.datasource.username=root
spring.datasource.password=password
spring.jpa.hibernate.ddl-auto=validate
```

Notes:

- `spring.jpa.hibernate.ddl-auto=validate` is required because tables are created manually.
- CORS is enabled for `http://localhost:5173`.

## Run Locally

```bash
mvn clean spring-boot:run
```

Application runs on `http://localhost:8080`.

## Swagger Documentation

After starting the service, API documentation is available at:

- Swagger UI: `http://localhost:8080/swagger-ui.html`
- OpenAPI JSON: `http://localhost:8080/v3/api-docs`

You can execute all endpoints directly from Swagger UI for local testing.

## API Endpoints

### Rules

- `POST /api/rules`
- `GET /api/rules?status=PENDING_APPROVAL`
- `GET /api/rules/{id}`
- `PUT /api/rules/{id}`
- `PUT /api/rules/{id}/submit`
- `PUT /api/rules/{id}/approve`
- `PUT /api/rules/{id}/reject`
- `GET /api/rules/{id}/audit`

### Deployments

- `POST /api/deployments`
- `GET /api/deployments?limit=10`
- `GET /api/deployments/{id}`

## curl Examples

### Create Draft Rule

```bash
curl -X POST http://localhost:8080/api/rules \
  -H "Content-Type: application/json" \
  -d '{
    "ruleName": "HighAmountForeignTransaction",
    "description": "Flag high amount transactions in foreign countries",
    "ruleJson": "{\"conditions\":[{\"field\":\"amount\",\"operator\":\">\",\"value\":10000},{\"field\":\"merchantCountry\",\"operator\":\"!=\",\"value\":\"US\"}],\"actions\":[{\"type\":\"setRiskLevel\",\"value\":\"HIGH\"}]}",
    "createdBy": "john.maker@example.com",
    "priority": 100,
    "enabled": true
  }'
```

### Submit for Approval

```bash
curl -X PUT http://localhost:8080/api/rules/{RULE_ID}/submit \
  -H "Content-Type: application/json" \
  -d '{"submittedBy":"john.maker@example.com"}'
```

### Approve Rule (Checker)

```bash
curl -X PUT http://localhost:8080/api/rules/{RULE_ID}/approve \
  -H "Content-Type: application/json" \
  -d '{
    "approvedBy":"jane.checker@example.com",
    "comments":"Looks good, approved for deployment"
  }'
```

### Deploy Approved Rules

```bash
curl -X POST http://localhost:8080/api/deployments \
  -H "Content-Type: application/json" \
  -d '{
    "ruleIds": ["RULE_ID_1", "RULE_ID_2"],
    "deployedBy": "admin@example.com"
  }'
```

### Fetch Audit Trail

```bash
curl http://localhost:8080/api/rules/{RULE_ID}/audit
```

## Business Rules Implemented

- JSON to DRL conversion only happens on submit (`PUT /api/rules/{id}/submit`)
- Approver cannot be the same as creator
- Only `APPROVED` rules can be deployed
- Rule status transitions are validated
- Every transition creates an audit log record

## DRL Output Example

```drl
package com.fraud.rules;

import com.fraud.model.Transaction;

rule "HighAmountForeignTransaction"
    salience 100
when
    $t: Transaction(amount > 10000, merchantCountry != "US")
then
    $t.setRiskLevel("HIGH");
end
```

## Deployment Git Behavior

- Repository path: `./business-service-repo`
- DRL path: `./business-service-repo/src/main/resources/rules`
- If repository does not exist, it is initialized automatically
- On deploy:
  - Existing `.drl` files are replaced
  - New `.drl` files are committed
  - Push is attempted if `origin` remote exists
- On failure:
  - Deployment marked `FAILED`
  - Working tree reset/cleaned
  - Rule statuses are not moved to `DEPLOYED`

## Tests

Integration tests cover:

- Full lifecycle `Create -> Submit -> Approve -> Deploy`
- Maker-checker violation
- Invalid status transition
- DRL conversion with multiple conditions/actions
- Deployment with multiple rules
- Audit log creation

Run tests:

```bash
mvn test
```

## Troubleshooting

### `Schema-validation: missing table`

- Ensure database `fbrules` exists.
- Run the SQL scripts in this README before starting app.
- Keep `spring.jpa.hibernate.ddl-auto=validate`.

### Cannot connect to MySQL

- Confirm MySQL is running on `localhost:3306`.
- Verify username/password in `application.properties`.

### `Cannot approve own rule`

- Expected maker-checker validation.
- Use a different user in `approvedBy` than `createdBy`.

### Deployment fails with Git errors

- Confirm application has write permission for `./business-service-repo`.
- Check if repository path is valid.
- If push fails without remote, commit still succeeds locally.

### CORS issues from React UI

- Ensure frontend runs at `http://localhost:5173`.
- Verify `spring.web.cors.allowed-origins` includes your UI URL.
