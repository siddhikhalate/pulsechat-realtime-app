package com.chatapp.config;

import io.swagger.v3.oas.annotations.OpenAPIDefinition;
import io.swagger.v3.oas.annotations.enums.SecuritySchemeType;
import io.swagger.v3.oas.annotations.info.Info;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.security.SecurityScheme;
import org.springframework.context.annotation.Configuration;

/**
 * Configures Swagger / OpenAPI UI with a global Bearer JWT Authorize button.
 */
@Configuration
@OpenAPIDefinition(
    info = @Info(
        title = "Real-Time Chat API",
        version = "1.0",
        description = "REST + STOMP WebSocket API for 1-to-1 and group messaging with JWT, PostgreSQL, and Redis presence."
    ),
    security = @SecurityRequirement(name = "bearerAuth")
)
@SecurityScheme(
    name = "bearerAuth",
    type = SecuritySchemeType.HTTP,
    scheme = "bearer",
    bearerFormat = "JWT"
)
public class OpenApiConfig {}
