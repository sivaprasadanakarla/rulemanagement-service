package com.fraud.rulemanagement.config;

import io.swagger.v3.oas.models.OpenAPI;
import io.swagger.v3.oas.models.info.Contact;
import io.swagger.v3.oas.models.info.Info;
import io.swagger.v3.oas.models.info.License;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class OpenApiConfig {

    @Bean
    public OpenAPI ruleManagementOpenAPI() {
        return new OpenAPI()
            .info(new Info()
                .title("Rule Management Service API")
                .description("API documentation for rule lifecycle management, maker-checker approval, and deployment workflow.")
                .version("v1")
                .contact(new Contact()
                    .name("Fraud Platform Team")
                    .email("fraud-platform@example.com"))
                .license(new License()
                    .name("Internal Use")
                    .url("https://example.com/internal-license")));
    }
}
