package com.banco.solicitudes.infrastructure.config;

import io.swagger.v3.oas.models.OpenAPI;
import io.swagger.v3.oas.models.info.Info;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class OpenApiConfig {

    @Bean
    OpenAPI openApi() {
        return new OpenAPI().info(new Info()
                .title("API de solicitudes de apertura")
                .description("Solicitudes de clientes para abrir productos financieros y aprobación por asesor")
                .version("v1"));
    }
}
