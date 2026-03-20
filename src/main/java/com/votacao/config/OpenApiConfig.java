package com.votacao.config;

import io.swagger.v3.oas.models.OpenAPI;
import io.swagger.v3.oas.models.info.Contact;
import io.swagger.v3.oas.models.info.Info;
import io.swagger.v3.oas.models.info.License;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class OpenApiConfig {

    @Bean
    public OpenAPI openAPI() {
        return new OpenAPI()
            .info(new Info()
                .title("API de Votação Cooperativa")
                .description("""
                    Sistema para gerenciamento de sessões de votação em assembleias cooperativas.
                    
                    **Fluxo básico:**
                    1. Cadastrar uma pauta (`POST /api/v1/pautas`)
                    2. Abrir sessão de votação (`POST /api/v1/pautas/{id}/sessao`)
                    3. Registrar votos (`POST /api/v1/pautas/{id}/votos`)
                    4. Consultar resultado (`GET /api/v1/pautas/{id}/resultado`)
                    """)
                .version("v1")
                .contact(new Contact().name("Desafio Votação"))
                .license(new License().name("MIT"))
            );
    }
}
