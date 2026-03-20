package com.votacao.controller;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.votacao.dto.VotacaoDTOs.*;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;

import static org.hamcrest.Matchers.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

/**
 * Testes de integração usando H2 em memória.
 * Cada teste roda em transação revertida ao final.
 */
@SpringBootTest
@AutoConfigureMockMvc
@Transactional
@DisplayName("PautaController - Integração")
class PautaControllerIntegrationTest {

    @Autowired MockMvc mockMvc;
    @Autowired ObjectMapper objectMapper;

    private static final String BASE = "/api/v1/pautas";

    @Test
    @DisplayName("POST /pautas → 201 com dados da pauta criada")
    void deveCadastrarPauta() throws Exception {
        var body = new CadastrarPautaRequest("Eleição de diretoria", "Voto para nova diretoria");

        mockMvc.perform(post(BASE)
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(body)))
            .andExpect(status().isCreated())
            .andExpect(jsonPath("$.id").isNumber())
            .andExpect(jsonPath("$.titulo").value("Eleição de diretoria"));
    }

    @Test
    @DisplayName("POST /pautas sem título → 400")
    void deveRetornar400SemTitulo() throws Exception {
        var body = new CadastrarPautaRequest("", null);

        mockMvc.perform(post(BASE)
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(body)))
            .andExpect(status().isBadRequest())
            .andExpect(jsonPath("$.campos.titulo").exists());
    }

    @Test
    @DisplayName("GET /pautas → 200 com lista paginada")
    void deveListarPautas() throws Exception {
        // cadastra uma antes
        var body = new CadastrarPautaRequest("Pauta de Teste", null);
        mockMvc.perform(post(BASE)
            .contentType(MediaType.APPLICATION_JSON)
            .content(objectMapper.writeValueAsString(body)));

        mockMvc.perform(get(BASE))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.content").isArray());
    }

    @Test
    @DisplayName("GET /pautas/{id} inexistente → 404")
    void deveRetornar404PautaNaoEncontrada() throws Exception {
        mockMvc.perform(get(BASE + "/9999"))
            .andExpect(status().isNotFound());
    }

    @Test
    @DisplayName("GET /pautas/tela → tela SELECAO mobile")
    void deveRetornarTelaSelecao() throws Exception {
        mockMvc.perform(get(BASE + "/tela"))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.tipo").value("SELECAO"));
    }
}
