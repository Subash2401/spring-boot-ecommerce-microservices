package com.subash.notificationservice.config;

import org.springframework.context.annotation.Configuration;

import io.swagger.v3.oas.annotations.OpenAPIDefinition;
import io.swagger.v3.oas.annotations.enums.SecuritySchemeType;
import io.swagger.v3.oas.annotations.info.Info;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.security.SecurityScheme;
import io.swagger.v3.oas.annotations.servers.Server;

// Serves this service's API description at /v3/api-docs; the Swagger UI is in the gateway.
// bearerAuth adds the "Authorize" button, where you paste an access token from POST /users/login.
@Configuration
@OpenAPIDefinition(
		info = @Info(title = "Notification Service API", version = "v1", description = "Your notifications: list, unread, mark as read."),
		servers = @Server(url = "/", description = "Through the API gateway"),
		security = @SecurityRequirement(name = "bearerAuth"))
@SecurityScheme(name = "bearerAuth", type = SecuritySchemeType.HTTP, scheme = "bearer", bearerFormat = "JWT")
public class OpenApiConfig {
}
