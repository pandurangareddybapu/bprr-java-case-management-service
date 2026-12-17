package com.bprr.casemanagement.config;

import io.swagger.v3.oas.models.OpenAPI;
import io.swagger.v3.oas.models.info.Info;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class OpenApiConfig {

    @Bean
    OpenAPI caseManagementOpenApi() {
        return new OpenAPI().info(new Info()
                .title("Case Management Service API")
                .description("REST API for creating, assigning and resolving cases")
                .version("v1"));
    }
}
