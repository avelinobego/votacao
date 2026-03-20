package com.votacao.controller;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.votacao.client.CpfValidationClient;
import com.votacao.dto.VotacaoDTOs.*;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.transaction.annotation.Transactional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

/**
 * Testes de integração do fluxo SDUI completo.
 *
 * <p>Cada teste verifica o contrato do Anexo 1:
 * <ul>
 *   <li>Tipo correto da tela ({@code FORMULARIO} ou {@code SELECAO})</li>
 *   <li>Campos com os atributos corretos ({@code id}, {@code tipo}, {@code obrigatorio}, {@code valor})</li>
 *   <li>Botões com as URLs e bodies corretos para o merge</li>
 *   <li>Adaptação da tela ao estado da sessão (sem sessão / aberta / encerrada)</li>
 * </ul>
 */
@SpringBootTest
@AutoConfigureMockMvc
@Transactional
@DisplayName("SDUI — TelaController")
class TelaControllerIntegrationTest {

    @Autowired MockMvc mockMvc;
    @Autowired ObjectMapper mapper;

    @MockBean CpfValidationClient cpfClient;

    private static final String TELAS   = "/api/v1/telas";
    private static final String PAUTAS  = "/api/v1/pautas";
    private static final String CPF_OK  = "52998224725";

    private Long pautaId;

    @BeforeEach
    void criarPauta() throws Exception {
        when(cpfClient.verificarHabilitacao(anyString()))
            .thenReturn(CpfValidationClient.VotoStatus.ABLE_TO_VOTE);

        MvcResult res = mockMvc.perform(post(PAUTAS)
                .contentType(MediaType.APPLICATION_JSON)
                .content(mapper.writeValueAsString(
                    new CadastrarPautaRequest("Orçamento 2025", "Votação do orçamento anual"))))
            .andReturn();

        pautaId = mapper.readTree(res.getResponse().getContentAsString()).get("id").asLong();
    }

    // =========================================================================
    // GET /telas/pautas — tela SELECAO
    // =========================================================================

    @Nested
    @DisplayName("GET /telas/pautas")
    class TelaListaPautas {

        @Test
        @DisplayName("deve retornar tela SELECAO com a pauta cadastrada")
        void deveRetornarTelaSelecao() throws Exception {
            mockMvc.perform(get(TELAS + "/pautas"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.tipo").value("SELECAO"))
                .andExpect(jsonPath("$.titulo").exists())
                .andExpect(jsonPath("$.itens").isArray())
                .andExpect(jsonPath("$.itens[0].label").value("Orçamento 2025"))
                .andExpect(jsonPath("$.itens[0].url").exists())
                .andExpect(jsonPath("$.itens[0].body").exists());
        }

        @Test
        @DisplayName("cada item deve ter URL apontando para a tela da pauta")
        void cadaItemDeveApontarParaTelaVotacao() throws Exception {
            MvcResult res = mockMvc.perform(get(TELAS + "/pautas")).andReturn();
            JsonNode item = mapper.readTree(res.getResponse().getContentAsString())
                .get("itens").get(0);

            assertThat(item.get("url").asText())
                .contains("/telas/pautas/" + pautaId);
        }
    }

    // =========================================================================
    // GET /telas/pautas/{id} — tela FORMULARIO adaptativa
    // =========================================================================

    @Nested
    @DisplayName("GET /telas/pautas/{id} — adaptação ao estado da sessão")
    class TelaVotacaoAdaptativa {

        @Test
        @DisplayName("sem sessão: deve ter campo duracaoMinutos editável e botão Abrir sessão")
        void semSessaoDeveExibirCampoDeAbertura() throws Exception {
            MvcResult res = mockMvc.perform(get(TELAS + "/pautas/" + pautaId)).andReturn();
            JsonNode body = mapper.readTree(res.getResponse().getContentAsString());

            assertThat(body.get("tipo").asText()).isEqualTo("FORMULARIO");

            // campo status display-only
            JsonNode campoStatus = campoById(body, "status");
            assertThat(campoStatus.get("obrigatorio").asBoolean()).isFalse();
            assertThat(campoStatus.get("valor").asText()).contains("Aguardando");

            // campo duracaoMinutos editável
            JsonNode campoDuracao = campoById(body, "duracaoMinutos");
            assertThat(campoDuracao.get("obrigatorio").asBoolean()).isTrue();
            assertThat(campoDuracao.get("tipo").asText()).isEqualTo("NUMERICO");
            assertThat(campoDuracao.has("valor")).isFalse(); // sem valor pré-preenchido

            // botão aponta para o endpoint de domínio correto
            JsonNode botaoAbrir = botaoByLabel(body, "Abrir sessão de votação");
            assertThat(botaoAbrir.get("url").asText()).contains("/pautas/" + pautaId + "/sessao");
        }

        @Test
        @DisplayName("sem sessão: body do botão Abrir sessão deve estar vazio (merge fará o trabalho)")
        void semSessaoBodyDoBotaoDeveEstarVazio() throws Exception {
            MvcResult res = mockMvc.perform(get(TELAS + "/pautas/" + pautaId)).andReturn();
            JsonNode body = mapper.readTree(res.getResponse().getContentAsString());

            JsonNode botaoBody = botaoByLabel(body, "Abrir sessão de votação").get("body");
            // body fixo vazio — app injeta duracaoMinutos via merge
            assertThat(botaoBody.isEmpty()).isTrue();
        }

        @Test
        @DisplayName("sessão aberta: deve ter campos associadoId e resposta editáveis")
        void sessaoAbertaDeveExibirCamposDeVoto() throws Exception {
            abrirSessao(5);

            MvcResult res = mockMvc.perform(get(TELAS + "/pautas/" + pautaId)).andReturn();
            JsonNode body = mapper.readTree(res.getResponse().getContentAsString());

            assertThat(body.get("tipo").asText()).isEqualTo("FORMULARIO");
            assertThat(body.get("titulo").asText()).startsWith("Votação:");

            // campo associadoId
            JsonNode campoAssociado = campoById(body, "associadoId");
            assertThat(campoAssociado.get("obrigatorio").asBoolean()).isTrue();
            assertThat(campoAssociado.get("tipo").asText()).isEqualTo("TEXTO");

            // campo resposta (SELECAO com opcoes)
            JsonNode campoResposta = campoById(body, "resposta");
            assertThat(campoResposta.get("obrigatorio").asBoolean()).isTrue();
            assertThat(campoResposta.get("tipo").asText()).isEqualTo("SELECAO");
            assertThat(campoResposta.get("opcoes")).isNotNull();
            assertThat(campoResposta.get("opcoes").get(0).asText()).isEqualTo("Sim");
            assertThat(campoResposta.get("opcoes").get(1).asText()).isEqualTo("Não");
        }

        @Test
        @DisplayName("sessão aberta: body fixo do botão Votar deve conter pautaId")
        void sessaoAbertaBodyFixoDeveTerPautaId() throws Exception {
            abrirSessao(5);

            MvcResult res = mockMvc.perform(get(TELAS + "/pautas/" + pautaId)).andReturn();
            JsonNode body = mapper.readTree(res.getResponse().getContentAsString());

            JsonNode botaoVotar = botaoByLabel(body, "Votar");
            assertThat(botaoVotar.get("url").asText()).contains("/pautas/" + pautaId + "/votos");
            // body fixo tem pautaId; app injeta associadoId + resposta por cima (merge)
            assertThat(botaoVotar.get("body").get("pautaId").asLong()).isEqualTo(pautaId);
        }

        @Test
        @DisplayName("sessão encerrada: deve exibir campos display-only sem campos editáveis")
        void sessaoEncerradaDeveExibirSomenteDisplayOnly() throws Exception {
            abrirSessao(0); // sessão de 0 minutos → já encerrada

            MvcResult res = mockMvc.perform(get(TELAS + "/pautas/" + pautaId)).andReturn();
            JsonNode body = mapper.readTree(res.getResponse().getContentAsString());

            assertThat(body.get("tipo").asText()).isEqualTo("FORMULARIO");
            assertThat(body.get("titulo").asText()).contains("encerrada");

            // todos os campos devem ser display-only
            body.get("campos").forEach(campo ->
                assertThat(campo.get("obrigatorio").asBoolean())
                    .as("campo %s deve ser display-only", campo.get("id").asText())
                    .isFalse()
            );

            // campo status com valor pré-preenchido
            JsonNode campoStatus = campoById(body, "status");
            assertThat(campoStatus.get("valor").asText()).isEqualTo("Votação encerrada");

            // botão Ver Resultado deve existir
            assertThat(botaoByLabel(body, "Ver Resultado")).isNotNull();
        }
    }

    // =========================================================================
    // GET /telas/pautas/{id}/resultado — tela display-only com valores reais
    // =========================================================================

    @Nested
    @DisplayName("GET /telas/pautas/{id}/resultado")
    class TelaResultado {

        @Test
        @DisplayName("deve retornar campos display-only com valores reais da votação")
        void deveRetornarResultadoComValoresReais() throws Exception {
            abrirSessao(5);
            votar(CPF_OK, "Sim");

            MvcResult res = mockMvc.perform(get(TELAS + "/pautas/" + pautaId + "/resultado")).andReturn();
            JsonNode body = mapper.readTree(res.getResponse().getContentAsString());

            assertThat(body.get("tipo").asText()).isEqualTo("FORMULARIO");

            // resultado populado com valor real
            JsonNode campoResultado = campoById(body, "resultado");
            assertThat(campoResultado.get("obrigatorio").asBoolean()).isFalse();
            assertThat(campoResultado.get("valor").asText()).isEqualTo("APROVADA");

            // totalVotos populado
            JsonNode campoTotal = campoById(body, "totalVotos");
            assertThat(campoTotal.get("obrigatorio").asBoolean()).isFalse();
            assertThat(campoTotal.get("valor").asLong()).isEqualTo(1L);

            // votosSim e votosNao populados
            assertThat(campoById(body, "votosSim").get("valor").asLong()).isEqualTo(1L);
            assertThat(campoById(body, "votosNao").get("valor").asLong()).isEqualTo(0L);
        }

        @Test
        @DisplayName("campos display-only NÃO devem ter valor null (seria renderizado em branco no app)")
        void todosOsCamposDevemTerValorPreenchido() throws Exception {
            abrirSessao(5);

            MvcResult res = mockMvc.perform(get(TELAS + "/pautas/" + pautaId + "/resultado")).andReturn();
            JsonNode body = mapper.readTree(res.getResponse().getContentAsString());

            body.get("campos").forEach(campo -> {
                if (!campo.get("obrigatorio").asBoolean()) {
                    assertThat(campo.has("valor"))
                        .as("campo display-only '%s' deve ter valor populado", campo.get("id").asText())
                        .isTrue();
                    assertThat(campo.get("valor").isNull())
                        .as("campo display-only '%s' não deve ter valor null", campo.get("id").asText())
                        .isFalse();
                }
            });
        }

        @Test
        @DisplayName("deve ter exatamente um botão Voltar para lista")
        void deveTerminarComBotaoVoltar() throws Exception {
            abrirSessao(5);

            MvcResult res = mockMvc.perform(get(TELAS + "/pautas/" + pautaId + "/resultado")).andReturn();
            JsonNode body = mapper.readTree(res.getResponse().getContentAsString());

            long totalBotoes = body.get("botoes").size();
            assertThat(totalBotoes).isEqualTo(1);
            assertThat(botaoByLabel(body, "Voltar para lista").get("url").asText())
                .contains("/telas/pautas");
        }
    }

    // =========================================================================
    // Helpers
    // =========================================================================

    private void abrirSessao(int duracaoMinutos) throws Exception {
        mockMvc.perform(post(PAUTAS + "/" + pautaId + "/sessao")
            .contentType(MediaType.APPLICATION_JSON)
            .content(mapper.writeValueAsString(new AbrirSessaoRequest(duracaoMinutos))));
    }

    private void votar(String cpf, String resposta) throws Exception {
        mockMvc.perform(post(PAUTAS + "/" + pautaId + "/votos")
            .contentType(MediaType.APPLICATION_JSON)
            .content(mapper.writeValueAsString(new RegistrarVotoRequest(cpf, resposta))));
    }

    /** Encontra um campo pelo id dentro do JSON da tela. */
    private JsonNode campoById(JsonNode telaBody, String id) {
        for (JsonNode campo : telaBody.get("campos")) {
            if (id.equals(campo.get("id").asText())) return campo;
        }
        throw new AssertionError("Campo '" + id + "' não encontrado na tela");
    }

    /** Encontra um botão pelo label dentro do JSON da tela. */
    private JsonNode botaoByLabel(JsonNode telaBody, String label) {
        for (JsonNode botao : telaBody.get("botoes")) {
            if (label.equals(botao.get("label").asText())) return botao;
        }
        throw new AssertionError("Botão '" + label + "' não encontrado na tela");
    }
}
