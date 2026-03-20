package com.votacao.controller;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.votacao.client.CpfValidationClient;
import com.votacao.dto.VotacaoDTOs.*;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;

import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

/**
 * Testes de integração do fluxo completo de votação.
 */
@SpringBootTest
@AutoConfigureMockMvc
@Transactional
@DisplayName("Fluxo de Votação - Integração")
class VotacaoFluxoIntegrationTest {

    @Autowired MockMvc mockMvc;
    @Autowired ObjectMapper mapper;

    // Fixa o comportamento do client fake para que os testes sejam determinísticos
    @MockBean CpfValidationClient cpfClient;

    private Long pautaId;
    private static final String CPF_VALIDO = "52998224725"; // CPF válido gerado

    @BeforeEach
    void criarPauta() throws Exception {
        when(cpfClient.verificarHabilitacao(anyString()))
            .thenReturn(CpfValidationClient.VotoStatus.ABLE_TO_VOTE);

        var body = new CadastrarPautaRequest("Pauta Fluxo Teste", "Desc");
        var result = mockMvc.perform(post("/api/v1/pautas")
                .contentType(MediaType.APPLICATION_JSON)
                .content(mapper.writeValueAsString(body)))
            .andReturn();

        var response = mapper.readTree(result.getResponse().getContentAsString());
        pautaId = response.get("id").asLong();
    }

    @Test
    @DisplayName("fluxo completo: pauta → sessão → voto → resultado")
    void deveExecutarFluxoCompleto() throws Exception {
        // 1. Abrir sessão (5 minutos)
        mockMvc.perform(post("/api/v1/pautas/" + pautaId + "/sessao")
                .contentType(MediaType.APPLICATION_JSON)
                .content(mapper.writeValueAsString(new AbrirSessaoRequest(5))))
            .andExpect(status().isCreated())
            .andExpect(jsonPath("$.aberta").value(true));

        // 2. Registrar voto Sim
        mockMvc.perform(post("/api/v1/pautas/" + pautaId + "/votos")
                .contentType(MediaType.APPLICATION_JSON)
                .content(mapper.writeValueAsString(new RegistrarVotoRequest(CPF_VALIDO, "Sim"))))
            .andExpect(status().isCreated());

        // 3. Tentar votar novamente → 422
        mockMvc.perform(post("/api/v1/pautas/" + pautaId + "/votos")
                .contentType(MediaType.APPLICATION_JSON)
                .content(mapper.writeValueAsString(new RegistrarVotoRequest(CPF_VALIDO, "Não"))))
            .andExpect(status().isUnprocessableEntity());

        // 4. Consultar resultado
        mockMvc.perform(get("/api/v1/pautas/" + pautaId + "/resultado"))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.totalVotos").value(1))
            .andExpect(jsonPath("$.votosSim").value(1))
            .andExpect(jsonPath("$.resultado").value("APROVADA"));
    }

    @Test
    @DisplayName("não deve abrir segunda sessão para a mesma pauta")
    void naoDeveAbrirDuasSessoes() throws Exception {
        mockMvc.perform(post("/api/v1/pautas/" + pautaId + "/sessao")
                .contentType(MediaType.APPLICATION_JSON)
                .content(mapper.writeValueAsString(new AbrirSessaoRequest(5))))
            .andExpect(status().isCreated());

        mockMvc.perform(post("/api/v1/pautas/" + pautaId + "/sessao")
                .contentType(MediaType.APPLICATION_JSON)
                .content(mapper.writeValueAsString(new AbrirSessaoRequest(5))))
            .andExpect(status().isUnprocessableEntity());
    }

    @Test
    @DisplayName("não deve votar sem sessão aberta")
    void naoDeveVotarSemSessao() throws Exception {
        mockMvc.perform(post("/api/v1/pautas/" + pautaId + "/votos")
                .contentType(MediaType.APPLICATION_JSON)
                .content(mapper.writeValueAsString(new RegistrarVotoRequest(CPF_VALIDO, "Sim"))))
            .andExpect(status().isNotFound());
    }
}
