package com.votacao.dto;

import com.fasterxml.jackson.annotation.JsonInclude;
import com.votacao.model.Pauta;
import com.votacao.model.SessaoVotacao;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;

import java.time.LocalDateTime;
import java.util.List;

/**
 * Agrupa todos os DTOs de request/response do domínio de votação.
 * Uso de records (Java 16+) para imutabilidade e concisão.
 */
public final class VotacaoDTOs {

    private VotacaoDTOs() {}

    // -------------------------------------------------------------------------
    // Pauta
    // -------------------------------------------------------------------------

    @Schema(description = "Dados para cadastrar uma nova pauta")
    public record CadastrarPautaRequest(
        @NotBlank(message = "O título é obrigatório")
        @Schema(description = "Título da pauta", example = "Aprovação do orçamento 2025")
        String titulo,

        @Schema(description = "Descrição detalhada da pauta", example = "Votação para aprovação do orçamento anual")
        String descricao
    ) {}

    @JsonInclude(JsonInclude.Include.NON_NULL)
    @Schema(description = "Resposta com dados de uma pauta")
    public record PautaResponse(
        Long id,
        String titulo,
        String descricao,
        LocalDateTime criadoEm
    ) {
        public static PautaResponse from(Pauta p) {
            return new PautaResponse(p.getId(), p.getTitulo(), p.getDescricao(), p.getCriadoEm());
        }
    }

    // -------------------------------------------------------------------------
    // Sessão
    // -------------------------------------------------------------------------

    @Schema(description = "Dados para abertura de sessão de votação")
    public record AbrirSessaoRequest(
        @Schema(description = "Duração da sessão em minutos (padrão: 1)", example = "5")
        Integer duracaoMinutos
    ) {
        /** Retorna a duração efetiva; usa 1 minuto como padrão quando não informado. */
        public int duracaoEfetiva() {
            return (duracaoMinutos != null && duracaoMinutos > 0) ? duracaoMinutos : 1;
        }
    }

    @Schema(description = "Resposta com dados da sessão de votação")
    public record SessaoResponse(
        Long id,
        Long pautaId,
        String pautaTitulo,
        LocalDateTime abertura,
        LocalDateTime encerramento,
        boolean aberta
    ) {
        public static SessaoResponse from(SessaoVotacao s) {
            return new SessaoResponse(
                s.getId(),
                s.getPauta().getId(),
                s.getPauta().getTitulo(),
                s.getAbertura(),
                s.getEncerramento(),
                s.isAberta()
            );
        }
    }

    // -------------------------------------------------------------------------
    // Voto
    // -------------------------------------------------------------------------

    @Schema(description = "Dados para registrar um voto")
    public record RegistrarVotoRequest(
        @NotBlank(message = "O id do associado é obrigatório")
        @Schema(description = "Identificador único do associado", example = "12345678900")
        String associadoId,

        @NotNull(message = "A resposta é obrigatória")
        @Pattern(regexp = "SIM|NAO", message = "A resposta deve ser 'SIM' ou 'NAO'")
        @Schema(description = "Voto do associado", example = "SIM", allowableValues = {"SIM", "NAO"})
        String resposta
    ) {
        public boolean respostaBoolean() {
            return "S".equalsIgnoreCase(resposta);
        }
    }

    // -------------------------------------------------------------------------
    // Resultado
    // -------------------------------------------------------------------------

    @Schema(description = "Resultado consolidado da votação de uma pauta")
    public record ResultadoResponse(
        Long pautaId,
        String pautaTitulo,
        long totalVotos,
        long votosSim,
        long votosNao,
        String resultado
    ) {}

    // =========================================================================
    // SDUI — Server-Driven UI (Anexo 1)
    // =========================================================================

    /**
     * Tipos de tela que o cliente mobile sabe renderizar.
     */
    public enum TipoTela { FORMULARIO, SELECAO }

    /**
     * Tipos de campo que o cliente mobile sabe renderizar dentro de FORMULARIO.
     * O app usa o tipo para escolher o widget correto (text input, date picker, etc.).
     */
    public enum TipoCampo { TEXTO, NUMERICO, DATA, SELECAO }

    // -------------------------------------------------------------------------
    // Tela SELECAO
    // -------------------------------------------------------------------------

    /**
     * Tela do tipo SELECAO: exibe uma lista de opções clicáveis.
     *
     * <p>Ao tocar num item, o app dispara {@code POST url} com {@code body} como payload.
     * Não há merge de campos aqui — o body é enviado exatamente como definido pelo servidor.
     */
    @Schema(description = "Tela do tipo SELECAO para o cliente mobile")
    public record TelaSelecaoResponse(
        TipoTela tipo,
        String titulo,
        List<ItemSelecao> itens
    ) {
        public record ItemSelecao(
            @Schema(description = "Texto principal exibido no item")
            String label,

            @Schema(description = "Texto secundário/descritivo", nullable = true)
            @JsonInclude(JsonInclude.Include.NON_NULL)
            String descricao,

            @Schema(description = "URL do POST disparado ao tocar no item")
            String url,

            @Schema(description = "Payload fixo enviado no POST")
            Object body
        ) {}
    }

    // -------------------------------------------------------------------------
    // Tela FORMULARIO
    // -------------------------------------------------------------------------

    /**
     * Tela do tipo FORMULARIO: exibe campos e até dois botões de ação.
     *
     * <h3>Regra de merge (contrato SDUI)</h3>
     * Ao clicar num botão, o app monta o body do POST assim:
     * <pre>
     *   POST body = botao.body  ∪  { campo.id: valorDigitado }  (para campos com obrigatorio=true)
     * </pre>
     * Campos com {@code obrigatorio=false} são <b>display-only</b>: o app exibe o
     * {@code valor} pré-preenchido como label, sem input editável, e <b>não os inclui</b>
     * no body do POST.
     *
     * <h3>Exemplo — tela de votação aberta</h3>
     * Servidor retorna:
     * <pre>{@code
     * {
     *   "tipo": "FORMULARIO",
     *   "titulo": "Votação: Orçamento 2025",
     *   "campos": [
     *     { "id": "associadoId", "label": "CPF", "tipo": "TEXTO", "obrigatorio": true },
     *     { "id": "resposta", "label": "Voto", "tipo": "SELECAO",
     *       "opcoes": ["Sim","Não"], "obrigatorio": true }
     *   ],
     *   "botoes": [
     *     { "label": "Votar", "url": "/api/v1/pautas/1/votos", "body": { "pautaId": 1 } }
     *   ]
     * }
     * }</pre>
     * App dispara ao clicar "Votar":
     * <pre>{@code
     * POST /api/v1/pautas/1/votos
     * { "pautaId": 1, "associadoId": "52998224725", "resposta": "Sim" }
     * }</pre>
     */
    @Schema(description = "Tela do tipo FORMULARIO para o cliente mobile")
    public record TelaFormularioResponse(
        TipoTela tipo,
        String titulo,

        @Schema(description = "Campos da tela. obrigatorio=true → input editável incluso no POST. " +
                              "obrigatorio=false → display-only com valor pré-preenchido, não incluso no POST.")
        List<Campo> campos,

        @Schema(description = "Botões de ação (1 ou 2).")
        List<Botao> botoes
    ) {
        /**
         * Campo da tela FORMULARIO.
         *
         * <ul>
         *   <li>{@code obrigatorio=true}: campo editável pelo usuário; seu valor é incluído
         *       no body do POST usando {@code id} como chave.</li>
         *   <li>{@code obrigatorio=false}: campo somente-leitura; o app exibe {@code valor}
         *       como texto e não o inclui no body do POST.</li>
         * </ul>
         */
        public record Campo(
            @Schema(description = "Chave do campo no body do POST (quando obrigatorio=true)")
            String id,

            @Schema(description = "Rótulo exibido acima do campo")
            String label,

            @Schema(description = "Widget a renderizar: TEXTO, NUMERICO, DATA ou SELECAO")
            TipoCampo tipo,

            @Schema(description = "Opções para SELECAO; null para outros tipos", nullable = true)
            @JsonInclude(JsonInclude.Include.NON_NULL)
            List<String> opcoes,

            @Schema(description = "Valor pré-preenchido (display-only quando obrigatorio=false)", nullable = true)
            @JsonInclude(JsonInclude.Include.NON_NULL)
            Object valor,

            @Schema(description = "true → input editável incluído no POST | false → display-only, não incluído")
            boolean obrigatorio
        ) {
            /** Campo editável, sem valor pré-preenchido e sem opções (TEXTO, NUMERICO, DATA). */
            public static Campo entrada(String id, String label, TipoCampo tipo) {
                return new Campo(id, label, tipo, null, null, true);
            }

            /** Campo editável de seleção com lista de opções. */
            public static Campo selecao(String id, String label, List<String> opcoes) {
                return new Campo(id, label, TipoCampo.SELECAO, opcoes, null, true);
            }

            /** Campo display-only com valor pré-preenchido; não é incluído no POST. */
            public static Campo displayOnly(String id, String label, TipoCampo tipo, Object valor) {
                return new Campo(id, label, tipo, null, valor, false);
            }
        }

        /**
         * Botão de ação.
         *
         * <p>O app faz {@code POST url} com:
         * <pre>
         *   { ...body, campoId1: valor1, ... }   (apenas campos com obrigatorio=true)
         * </pre>
         */
        public record Botao(
            @Schema(description = "Texto exibido no botão")
            String label,

            @Schema(description = "URL do endpoint que recebe o POST")
            String url,

            @Schema(description = "Payload fixo mesclado com os campos editáveis antes do POST")
            Object body
        ) {}
    }
}
