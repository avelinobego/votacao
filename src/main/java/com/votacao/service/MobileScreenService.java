package com.votacao.service;

import com.votacao.dto.VotacaoDTOs.*;
import com.votacao.dto.VotacaoDTOs.TelaFormularioResponse.Botao;
import com.votacao.dto.VotacaoDTOs.TelaFormularioResponse.Campo;
import com.votacao.dto.VotacaoDTOs.TelaSelecaoResponse.ItemSelecao;
import com.votacao.repository.SessaoVotacaoRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.Map;

/**
 * Monta as telas no formato SDUI (Server-Driven UI) conforme Anexo 1.
 *
 * <p><b>Responsabilidade central:</b> decidir <em>qual tela</em> exibir e
 * <em>o que ela contém</em> com base no estado atual da pauta/sessão.
 * O app mobile nunca precisa conhecer regras de negócio — ele só sabe
 * renderizar tipos de tela ({@code FORMULARIO}, {@code SELECAO}) e
 * disparar POSTs.
 *
 * <h3>Máquina de estados de uma pauta</h3>
 * <pre>
 *   SEM_SESSÃO  ──── abrir sessão ────►  SESSÃO_ABERTA  ──── tempo esgotado ────►  SESSÃO_ENCERRADA
 *       │                                      │                                          │
 *   telaAguardando()                    telaVotacaoAberta()                    telaEncerrada()
 * </pre>
 *
 * <h3>Contrato de merge (regra de ouro do SDUI)</h3>
 * <pre>
 *   POST body = botao.body  ∪  { campo.id: valorDigitado }  (só campos com obrigatorio=true)
 * </pre>
 * Campos com {@code obrigatorio=false} são display-only: o app exibe o {@code valor}
 * pré-preenchido e <b>não os inclui</b> no body do POST.
 */
@Service
@RequiredArgsConstructor
@Slf4j
public class MobileScreenService {

    private final PautaService pautaService;
    private final SessaoVotacaoRepository sessaoRepository;

    private static final DateTimeFormatter FMT = DateTimeFormatter.ofPattern("dd/MM/yyyy HH:mm");

    @Value("${api.prefix:/api/v1}")
    private String apiPrefix;

    // =========================================================================
    // Tela SELECAO — listagem de pautas
    // =========================================================================

    /**
     * Retorna a tela inicial no formato SELECAO com todas as pautas cadastradas.
     */
    @Transactional(readOnly = true)
    public TelaSelecaoResponse telaListaPautas() {
        var pautas = pautaService.listar(PageRequest.of(0, 50));

        List<ItemSelecao> itens = pautas.getContent().stream()
            .map(p -> new ItemSelecao(
                p.titulo(),
                p.descricao(),
                apiPrefix + "/telas/pautas/" + p.id(),
                Map.of("pautaId", p.id())
            ))
            .toList();

        log.debug("Tela SELECAO montada: {} pautas", itens.size());
        return new TelaSelecaoResponse(TipoTela.SELECAO, "Pautas disponíveis", itens);
    }

    // =========================================================================
    // Tela FORMULARIO — detalhe/votação (adaptativa ao estado da sessão)
    // =========================================================================

    /**
     * Roteador de estado: escolhe qual tela FORMULARIO montar com base no
     * estado atual da sessão da pauta.
     */
    @Transactional(readOnly = true)
    public TelaFormularioResponse telaVotacao(Long pautaId) {
        var pauta = pautaService.buscarPorId(pautaId);
        var sessaoOpt = sessaoRepository.findByPautaId(pautaId);

        if (sessaoOpt.isEmpty()) {
            return telaAguardandoAbertura(pauta);
        }

        var sessao = sessaoOpt.get();
        return sessao.isAberta()
            ? telaVotacaoAberta(pauta, pautaId)
            : telaVotacaoEncerrada(pauta, pautaId, sessao.getEncerramento().format(FMT));
    }

    // =========================================================================
    // Tela FORMULARIO — resultado com valores populados
    // =========================================================================

    /**
     * Tela de resultado no formato FORMULARIO somente-leitura.
     *
     * <p>Os campos têm {@code obrigatorio=false} e {@code valor} pré-preenchido.
     * O app exibe os valores como labels, sem input editável, sem incluí-los no POST.
     */
    @Transactional(readOnly = true)
    public TelaFormularioResponse telaResultado(Long pautaId, ResultadoResponse resultado) {
        var pauta = pautaService.buscarPorId(pautaId);

        var campos = List.of(
            Campo.displayOnly("resultado",  "Resultado",      TipoCampo.TEXTO,    resultado.resultado()),
            Campo.displayOnly("totalVotos", "Total de votos", TipoCampo.NUMERICO, resultado.totalVotos()),
            Campo.displayOnly("votosSim",   "Votos Sim",      TipoCampo.NUMERICO, resultado.votosSim()),
            Campo.displayOnly("votosNao",   "Votos Não",      TipoCampo.NUMERICO, resultado.votosNao())
        );

        var botoes = List.of(
            new Botao("Voltar para lista", apiPrefix + "/telas/pautas", Map.of())
        );

        log.debug("Tela resultado montada para pauta {}: {}", pautaId, resultado.resultado());
        return new TelaFormularioResponse(TipoTela.FORMULARIO, "Resultado: " + pauta.titulo(), campos, botoes);
    }

    // =========================================================================
    // Telas por estado (privadas)
    // =========================================================================

    /**
     * Estado: sem sessão aberta.
     *
     * <p>Oferece um campo editável para a duração e o botão para abrir a sessão.
     * O app injeta o valor de {@code duracaoMinutos} via merge no body do POST.
     *
     * Contrato de merge para "Abrir sessão":
     * <pre>
     *   body fixo:    {}
     *   campos merge: { "duracaoMinutos": 5 }
     *   POST body:    { "duracaoMinutos": 5 }
     *   → POST /api/v1/pautas/{id}/sessao  com body { duracaoMinutos: 5 }
     * </pre>
     */
    private TelaFormularioResponse telaAguardandoAbertura(PautaResponse pauta) {
        log.debug("Tela: sem sessão para pauta {}", pauta.id());

        var campos = List.of(
            Campo.displayOnly("status", "Status", TipoCampo.TEXTO, "Aguardando abertura da sessão"),
            Campo.entrada("duracaoMinutos", "Duração da sessão (minutos)", TipoCampo.NUMERICO)
        );

        var botoes = List.of(
            new Botao(
                "Abrir sessão de votação",
                apiPrefix + "/pautas/" + pauta.id() + "/sessao",
                Map.of()    // duracaoMinutos vem do merge com o campo editável
            ),
            new Botao("Voltar para lista", apiPrefix + "/telas/pautas", Map.of())
        );

        return new TelaFormularioResponse(TipoTela.FORMULARIO, pauta.titulo(), campos, botoes);
    }

    /**
     * Estado: sessão aberta — o associado pode votar agora.
     *
     * <p>Contrato de merge para o botão "Votar":
     * <pre>
     *   body fixo:    { "pautaId": 1 }
     *   campos merge: { "associadoId": "52998224725", "resposta": "Sim" }
     *   POST body:    { "pautaId": 1, "associadoId": "52998224725", "resposta": "Sim" }
     * </pre>
     */
    private TelaFormularioResponse telaVotacaoAberta(PautaResponse pauta, Long pautaId) {
        log.debug("Tela: sessão aberta para pauta {}", pautaId);

        var campos = List.of(
            Campo.entrada("associadoId", "CPF do Associado", TipoCampo.TEXTO),
            Campo.selecao("resposta", "Seu Voto", List.of("Sim", "Não"))
        );

        var botoes = List.of(
            new Botao("Votar",         apiPrefix + "/pautas/" + pautaId + "/votos",            Map.of("pautaId", pautaId)),
            new Botao("Ver Resultado", apiPrefix + "/telas/pautas/" + pautaId + "/resultado",  Map.of())
        );

        return new TelaFormularioResponse(TipoTela.FORMULARIO, "Votação: " + pauta.titulo(), campos, botoes);
    }

    /**
     * Estado: sessão encerrada — não é mais possível votar.
     *
     * <p>Sem campos editáveis — sem merge. Exibe informações display-only
     * e botões de navegação.
     */
    private TelaFormularioResponse telaVotacaoEncerrada(PautaResponse pauta, Long pautaId, String encerramento) {
        log.debug("Tela: sessão encerrada para pauta {}", pautaId);

        var campos = List.of(
            Campo.displayOnly("status",       "Status",     TipoCampo.TEXTO, "Votação encerrada"),
            Campo.displayOnly("encerramento", "Encerrada em", TipoCampo.TEXTO, encerramento)
        );

        var botoes = List.of(
            new Botao("Ver Resultado",     apiPrefix + "/telas/pautas/" + pautaId + "/resultado", Map.of()),
            new Botao("Voltar para lista", apiPrefix + "/telas/pautas",                           Map.of())
        );

        return new TelaFormularioResponse(TipoTela.FORMULARIO, pauta.titulo() + " — encerrada", campos, botoes);
    }
}
