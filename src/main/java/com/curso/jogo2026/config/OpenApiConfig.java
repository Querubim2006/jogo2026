package com.curso.jogo2026.config;

import io.swagger.v3.oas.models.OpenAPI;
import io.swagger.v3.oas.models.info.Contact;
import io.swagger.v3.oas.models.info.Info;
import io.swagger.v3.oas.models.Components;
import io.swagger.v3.oas.models.security.SecurityRequirement;
import io.swagger.v3.oas.models.security.SecurityScheme;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class OpenApiConfig {

    @Bean
    OpenAPI gamePortOpenApi() {
        return new OpenAPI()
                .info(new Info()
                        .title("GamePort API")
                        .description("API GamePort protegida por JWT Bearer. OPERADOR acessa "
                                + "as operações cotidianas; ADMINISTRADOR também administra "
                                + "contas e executa exclusões. O JWT é assinado e não criptografa o payload.")
                        .version("1.0.0")
                        .contact(new Contact().name("Projeto GamePort")))
                .components(new Components()
                        .addSecuritySchemes("bearerAuth", new SecurityScheme()
                                .type(SecurityScheme.Type.HTTP)
                                .scheme("bearer")
                                .bearerFormat("JWT")))
                .addSecurityItem(new SecurityRequirement().addList("bearerAuth"));
    }
}
