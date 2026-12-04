package com.tribunaltrack.shared.config;

import io.swagger.v3.oas.models.OpenAPI;
import io.swagger.v3.oas.models.Components;
import io.swagger.v3.oas.models.info.Contact;
import io.swagger.v3.oas.models.info.Info;
import io.swagger.v3.oas.models.info.License;
import io.swagger.v3.oas.models.security.SecurityRequirement;
import io.swagger.v3.oas.models.security.SecurityScheme;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * OpenAPI / Swagger UI document metadata (Blueprint §7, §14). Served by
 * springdoc-openapi at {@code /swagger-ui.html} and {@code /v3/api-docs}.
 */
@Configuration
public class OpenApiConfig {

    @Bean
    public OpenAPI tribunalTrackOpenApi(@Value("${spring.application.name:tribunaltrack}") String app) {
        final String scheme = "bearer-jwt";
        return new OpenAPI()
                .info(new Info()
                        .title("TribunalTrack API")
                        .description("DAR Procedure Manager — statutory tribunal case, form, "
                                + "workflow, and compensation management API.")
                        .version("v1")
                        .contact(new Contact().name("TribunalTrack").email("support@tribunaltrack.gov.in"))
                        .license(new License().name("Government of India — Restricted")))
                .addSecurityItem(new SecurityRequirement().addList(scheme))
                .components(new Components().addSecuritySchemes(scheme,
                        new SecurityScheme()
                                .name(scheme)
                                .type(SecurityScheme.Type.HTTP)
                                .scheme("bearer")
                                .bearerFormat("JWT")
                                .description("RS256 access token from POST /api/v1/auth/login")));
    }
}
