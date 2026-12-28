package com.example.gateway.config;
import io.swagger.v3.oas.models.*;
import io.swagger.v3.oas.models.info.Info;
import io.swagger.v3.oas.models.security.SecurityScheme;
import org.springframework.context.annotation.*;
@Configuration
public class OpenApiConfig {
 @Bean OpenAPI gatewayDocs(){return new OpenAPI().info(new Info().title("Rate Limiter + API Gateway").version("2.0").description("Layered Spring Boot gateway with JWT/API-key authentication, atomic MongoDB quotas and monitoring.")).components(new Components()
 .addSecuritySchemes("bearerAuth",new SecurityScheme().type(SecurityScheme.Type.HTTP).scheme("bearer").bearerFormat("JWT"))
 .addSecuritySchemes("apiKey",new SecurityScheme().type(SecurityScheme.Type.APIKEY).in(SecurityScheme.In.HEADER).name("X-API-Key"))
 .addSecuritySchemes("adminKey",new SecurityScheme().type(SecurityScheme.Type.APIKEY).in(SecurityScheme.In.HEADER).name("X-Admin-Key")));}
}
