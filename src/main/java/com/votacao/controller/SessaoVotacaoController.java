package com.votacao.controller;

import com.votacao.dto.VotacaoDTOs.*;
import com.votacao.service.SessaoVotacaoService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;

/**
 * Endpoints REST para abertura e consulta de sessões de votação.
 */
@RestController
@RequestMapping("${api.prefix}/pautas/{pautaId}/sessao")
@RequiredArgsConstructor
@Tag(name = "Sessões de Votação", description = "Abertura e consulta de sessões de votação")
public class SessaoVotacaoController {

    private final SessaoVotacaoService sessaoService;

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    @Operation(summary = "Abrir sessão de votação para uma pauta",
               description = "Se duracaoMinutos não for informado, a sessão dura 1 minuto por padrão.")
    public SessaoResponse abrirSessao(
        @PathVariable Long pautaId,
        @RequestBody(required = false) AbrirSessaoRequest request
    ) {
        return sessaoService.abrirSessao(pautaId, request);
    }

    @GetMapping
    @Operation(summary = "Consultar status da sessão de votação de uma pauta")
    public SessaoResponse consultarSessao(@PathVariable Long pautaId) {
        return sessaoService.consultarSessao(pautaId);
    }
}
