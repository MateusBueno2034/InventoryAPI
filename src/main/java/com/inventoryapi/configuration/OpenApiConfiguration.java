package com.inventoryapi.configuration;

import io.swagger.v3.oas.models.OpenAPI;
import io.swagger.v3.oas.models.info.Info;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class OpenApiConfiguration {
    @Bean
    OpenAPI inventoryOpenApi() {
        return new OpenAPI().info(new Info().title("InventoryAPI").version("0.1.0")
                .description("Catálogo, movimentações e consultas de estoque para demonstração local."));
    }
}
