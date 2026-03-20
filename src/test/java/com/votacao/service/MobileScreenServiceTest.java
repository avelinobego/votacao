package com.votacao.service;

import com.votacao.dto.VotacaoDTOs.*;
import com.votacao.model.Pauta;
import com.votacao.model.SessaoVotacao;
import com.votacao.repository.SessaoVotacaoRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.PageImpl;
import org.springframework.test.util.ReflectionTestUtils;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
@DisplayName("MobileScreenService")
class MobileScreenServiceTest {

    @Mock private PautaService pautaService;
    @Mock private SessaoVotacaoRepository sessaoRepository;

    @InjectMocks private MobileScreenService service;

    private PautaResponse pautaResponse;
    private Pauta pauta;

    @BeforeEach
    void setUp() {
        ReflectionTestUtils.setField(service, "apiPrefix", "/api/v1");

        pauta = new Pauta("Orçamento 2025", "Descrição");
        try {
            var f = Pauta.class.getDeclaredField("id");
            f.setAccessible(true);
            f.set(pauta, 1L);
        } catch (Exception ignored) {}

        pautaResponse = PautaResponse.from(pauta);
    }

    // =========================================================================
    // telaListaPautas
    // =========================================================================

    @Nested
    @DisplayName("telaListaPautas")
    class TelaListaPautas {

        @Test
        @DisplayName("deve retornar tela SELECAO com os itens corretos")
        void deveRetornarTelaSelecao() {
            when(pautaService.listar(any()))
                .thenReturn(new PageImpl<>(List.of(pautaResponse)));

            var tela = service.telaListaPautas();

            assertThat(tela.tipo()).isEqualTo(TipoTela.SELECAO);
            assertThat(tela.itens()).hasSize(1);
            assertThat(tela.itens().get(0).label()).isEqualTo("Orçamento 2025");
            assertThat(tela.itens().get(0).url()).contains("/telas/pautas/1");
        }

        @Test
        @DisplayName("deve retornar lista vazia quando não há pautas")
        void deveRetornarListaVazia() {
            when(pautaService.listar(any())).thenReturn(new PageImpl<>(List.of()));

            var tela = service.telaListaPautas();

            assertThat(tela.itens()).isEmpty();
        }
    }

    // =========================================================================
    // telaVotacao — roteamento por estado da sessão
    // =========================================================================

    @Nested
    @DisplayName("telaVotacao — roteamento por estado")
    class TelaVotacaoRoteamento {

        @Test
        @DisplayName("sem sessão: deve retornar tela com campo duracaoMinutos editável")
        void semSessaoDeveRetornarTelaCampoAbertura() {
            when(pautaService.buscarPorId(1L)).thenReturn(pautaResponse);
            when(sessaoRepository.findByPautaId(1L)).thenReturn(Optional.empty());

            var tela = service.telaVotacao(1L);

            assertThat(tela.tipo()).isEqualTo(TipoTela.FORMULARIO);

            // campo status display-only
            var campoStatus = campoPorId(tela, "status");
            assertThat(campoStatus.obrigatorio()).isFalse();
            assertThat(campoStatus.valor()).isNotNull();

            // campo duracaoMinutos editável
            var campoDuracao = campoPorId(tela, "duracaoMinutos");
            assertThat(campoDuracao.obrigatorio()).isTrue();
            assertThat(campoDuracao.tipo()).isEqualTo(TipoCampo.NUMERICO);
            assertThat(campoDuracao.valor()).isNull();

            // botão abrir sessão com URL correta
            var botao = botaoPorLabel(tela, "Abrir sessão de votação");
            assertThat(botao.url()).isEqualTo("/api/v1/pautas/1/sessao");
        }

        @Test
        @DisplayName("sessão aberta: deve retornar campos de voto e body fixo com pautaId")
        void sessaoAbertaDeveRetornarCamposDeVoto() {
            var sessaoAberta = new SessaoVotacao(pauta, LocalDateTime.now().plusMinutes(5));
            when(pautaService.buscarPorId(1L)).thenReturn(pautaResponse);
            when(sessaoRepository.findByPautaId(1L)).thenReturn(Optional.of(sessaoAberta));

            var tela = service.telaVotacao(1L);

            assertThat(tela.titulo()).startsWith("Votação:");

            // campos editáveis
            var campoAssociado = campoPorId(tela, "associadoId");
            assertThat(campoAssociado.obrigatorio()).isTrue();
            assertThat(campoAssociado.tipo()).isEqualTo(TipoCampo.TEXTO);

            var campoResposta = campoPorId(tela, "resposta");
            assertThat(campoResposta.obrigatorio()).isTrue();
            assertThat(campoResposta.tipo()).isEqualTo(TipoCampo.SELECAO);
            assertThat(campoResposta.opcoes()).containsExactly("Sim", "Não");

            // body fixo do botão Votar tem pautaId
            var botaoVotar = botaoPorLabel(tela, "Votar");
            assertThat(botaoVotar.url()).contains("/pautas/1/votos");
            @SuppressWarnings("unchecked")
            var bodyMap = (java.util.Map<String, Object>) botaoVotar.body();
            assertThat(bodyMap).containsKey("pautaId");
        }

        @Test
        @DisplayName("sessão encerrada: todos os campos devem ser display-only com valor")
        void sessaoEncerradaTodosOsCamposDisplayOnly() {
            var sessaoEncerrada = new SessaoVotacao(pauta, LocalDateTime.now().minusMinutes(1));
            when(pautaService.buscarPorId(1L)).thenReturn(pautaResponse);
            when(sessaoRepository.findByPautaId(1L)).thenReturn(Optional.of(sessaoEncerrada));

            var tela = service.telaVotacao(1L);

            assertThat(tela.titulo()).contains("encerrada");
            tela.campos().forEach(campo ->
                assertThat(campo.obrigatorio())
                    .as("campo '%s' deve ser display-only", campo.id())
                    .isFalse()
            );
            tela.campos().forEach(campo ->
                assertThat(campo.valor())
                    .as("campo display-only '%s' deve ter valor", campo.id())
                    .isNotNull()
            );
        }

        @Test
        @DisplayName("sessão encerrada: deve ter botão Ver Resultado e Voltar para lista")
        void sessaoEncerradaBotoesCorretos() {
            var sessaoEncerrada = new SessaoVotacao(pauta, LocalDateTime.now().minusMinutes(1));
            when(pautaService.buscarPorId(1L)).thenReturn(pautaResponse);
            when(sessaoRepository.findByPautaId(1L)).thenReturn(Optional.of(sessaoEncerrada));

            var tela = service.telaVotacao(1L);

            assertThat(tela.botoes()).hasSize(2);
            assertThat(botaoPorLabel(tela, "Ver Resultado").url())
                .contains("/telas/pautas/1/resultado");
            assertThat(botaoPorLabel(tela, "Voltar para lista").url())
                .contains("/telas/pautas");
        }
    }

    // =========================================================================
    // telaResultado — valores populados
    // =========================================================================

    @Nested
    @DisplayName("telaResultado")
    class TelaResultadoTest {

        @Test
        @DisplayName("deve popular todos os campos display-only com os valores do resultado")
        void devePopularCamposComValoresReais() {
            when(pautaService.buscarPorId(1L)).thenReturn(pautaResponse);
            var resultado = new ResultadoResponse(1L, "Orçamento 2025", 10L, 7L, 3L, "APROVADA");

            var tela = service.telaResultado(1L, resultado);

            assertThat(tela.tipo()).isEqualTo(TipoTela.FORMULARIO);
            assertThat(tela.titulo()).contains("Resultado");

            assertThat(campoPorId(tela, "resultado").valor()).isEqualTo("APROVADA");
            assertThat(campoPorId(tela, "totalVotos").valor()).isEqualTo(10L);
            assertThat(campoPorId(tela, "votosSim").valor()).isEqualTo(7L);
            assertThat(campoPorId(tela, "votosNao").valor()).isEqualTo(3L);
        }

        @Test
        @DisplayName("nenhum campo do resultado deve ser obrigatorio (todos display-only)")
        void nenhumCampoDeveSerObrigatorio() {
            when(pautaService.buscarPorId(1L)).thenReturn(pautaResponse);
            var resultado = new ResultadoResponse(1L, "Orçamento 2025", 0L, 0L, 0L, "EMPATE");

            var tela = service.telaResultado(1L, resultado);

            tela.campos().forEach(campo ->
                assertThat(campo.obrigatorio())
                    .as("campo '%s' não deve ser obrigatorio na tela de resultado", campo.id())
                    .isFalse()
            );
        }

        @Test
        @DisplayName("deve ter exatamente um botão Voltar para lista")
        void deveTerminarComBotaoVoltar() {
            when(pautaService.buscarPorId(1L)).thenReturn(pautaResponse);
            var resultado = new ResultadoResponse(1L, "Orçamento 2025", 0L, 0L, 0L, "EMPATE");

            var tela = service.telaResultado(1L, resultado);

            assertThat(tela.botoes()).hasSize(1);
            assertThat(tela.botoes().get(0).label()).isEqualTo("Voltar para lista");
        }
    }

    // =========================================================================
    // Helpers
    // =========================================================================

    private TelaFormularioResponse.Campo campoPorId(TelaFormularioResponse tela, String id) {
        return tela.campos().stream()
            .filter(c -> id.equals(c.id()))
            .findFirst()
            .orElseThrow(() -> new AssertionError("Campo '" + id + "' não encontrado na tela"));
    }

    private TelaFormularioResponse.Botao botaoPorLabel(TelaFormularioResponse tela, String label) {
        return tela.botoes().stream()
            .filter(b -> label.equals(b.label()))
            .findFirst()
            .orElseThrow(() -> new AssertionError("Botão '" + label + "' não encontrado na tela"));
    }
}
