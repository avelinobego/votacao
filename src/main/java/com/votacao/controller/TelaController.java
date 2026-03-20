package com.votacao.controller;

import com.votacao.dto.VotacaoDTOs.*;
import com.votacao.service.MobileScreenService;
import com.votacao.service.VotoService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

/**
 * Endpoints exclusivos para o cliente mobile no padrão SDUI (Server-Driven UI).
 *
 * <p>Esses endpoints retornam <em>descrições de tela</em>, não recursos de domínio.
 * Separados dos endpoints REST de domínio ({@code /pautas/**}) por intenção:
 * aqui o contrato é "qual tela renderizar agora", não "qual recurso manipular".
 *
 * <h3>Fluxo do app mobile</h3>
 * <pre>
 *  GET /telas/pautas               → SELECAO com lista de pautas
 *       │ (toca num item)
 *       ▼
 *  GET /telas/pautas/{id}          → FORMULARIO adaptado ao estado da sessão
 *       │ sem sessão: campos duracaoMinutos + botão "Abrir sessão"
 *       │ sessão aberta: campos CPF + voto + botão "Votar"
 *       │ sessão encerrada: display-only + botão "Ver Resultado"
 *       │
 *       ├── (clica "Votar")
 *       │    POST /pautas/{id}/votos  ← endpoint de domínio, não de tela
 *       │
 *       └── (clica "Ver Resultado")
 *            GET /telas/pautas/{id}/resultado → FORMULARIO display-only com totais
 * </pre>
 *
 * <p>Todos os endpoints usam GET porque o app está pedindo
 * "qual tela exibir agora?" — uma leitura de estado, não uma mutação.
 * As mutações (votar, abrir sessão) ficam nos controllers de domínio.
 */
@RestController
@RequestMapping("${api.prefix}/telas")
@RequiredArgsConstructor
@Tag(name = "SDUI — Telas mobile", description = "Server-Driven UI: endpoints que retornam descrições de tela para o app mobile")
public class TelaController {

    private final MobileScreenService mobileScreenService;
    private final VotoService votoService;

    /**
     * Tela inicial: lista de pautas no formato SELECAO.
     *
     * <p>Cada item contém a URL e o body que o app deve usar ao ser tocado.
     * Ao tocar, o app dispara um POST sem merge de campos (sem campos editáveis
     * nesta tela).
     */
    @GetMapping("/pautas")
    @Operation(
        summary = "Tela SELECAO — lista de pautas",
        description = """
            Retorna a tela inicial com todas as pautas no formato SELECAO.

            **Comportamento do app ao tocar num item:**
            ```
            POST {item.url}
            Body: {item.body}   // ex: { "pautaId": 1 }
            ```
            """
    )
    public TelaSelecaoResponse telaListaPautas() {
        return mobileScreenService.telaListaPautas();
    }

    /**
     * Tela de votação de uma pauta, adaptada ao estado atual da sessão.
     *
     * <p>O servidor decide os campos e botões — o app não tem lógica de estado.
     *
     * <h4>Estado: sem sessão aberta</h4>
     * Campos: {@code status} (display-only), {@code duracaoMinutos} (editável)<br>
     * Botões: "Abrir sessão de votação", "Voltar para lista"<br>
     * Merge ao clicar "Abrir sessão":
     * <pre>{@code POST /pautas/{id}/sessao  →  { "duracaoMinutos": 5 } }</pre>
     *
     * <h4>Estado: sessão aberta</h4>
     * Campos: {@code associadoId} (editável), {@code resposta} (SELECAO editável)<br>
     * Botões: "Votar", "Ver Resultado"<br>
     * Merge ao clicar "Votar":
     * <pre>{@code POST /pautas/{id}/votos  →  { "pautaId": 1, "associadoId": "...", "resposta": "Sim" } }</pre>
     *
     * <h4>Estado: sessão encerrada</h4>
     * Campos: {@code status}, {@code encerramento} (ambos display-only)<br>
     * Botões: "Ver Resultado", "Voltar para lista"
     */
    @GetMapping("/pautas/{pautaId}")
    @Operation(
        summary = "Tela FORMULARIO — votação de uma pauta (adaptativa)",
        description = """
            Retorna a tela de votação adaptada ao estado atual da pauta.
            O app nunca precisa conhecer as regras de negócio.

            **Regra de merge ao clicar um botão:**
            ```
            POST body = botao.body ∪ { campo.id: valorDigitado }
                                        (apenas campos com obrigatorio=true)
            ```
            Campos com `obrigatorio=false` são display-only: exibem `valor`
            como texto e **não são incluídos** no body do POST.
            """
    )
    public TelaFormularioResponse telaVotacao(@PathVariable Long pautaId) {
        return mobileScreenService.telaVotacao(pautaId);
    }

    /**
     * Tela de resultado no formato FORMULARIO somente-leitura.
     *
     * <p>Todos os campos têm {@code obrigatorio=false} e {@code valor} populado.
     * Nenhum campo aparece no body de nenhum POST — o único botão leva à lista.
     */
    @GetMapping("/pautas/{pautaId}/resultado")
    @Operation(
        summary = "Tela FORMULARIO — resultado da votação (display-only)",
        description = """
            Resultado da votação no formato FORMULARIO somente-leitura.

            Todos os campos têm `obrigatorio=false` com `valor` pré-preenchido.
            O app os renderiza como labels, não como inputs, e não os inclui em nenhum POST.

            Campos retornados:
            - `resultado`: "APROVADA", "REPROVADA" ou "EMPATE"
            - `totalVotos`: total de votos registrados
            - `votosSim`: votos "Sim"
            - `votosNao`: votos "Não"
            """
    )
    public TelaFormularioResponse telaResultado(@PathVariable Long pautaId) {
        var resultado = votoService.contabilizar(pautaId);
        return mobileScreenService.telaResultado(pautaId, resultado);
    }
}
