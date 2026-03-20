package com.votacao.controller;

import com.votacao.dto.VotacaoDTOs.*;
import com.votacao.service.PautaService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.web.PageableDefault;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;

/**
 * Endpoints REST de domínio para gerenciamento de pautas.
 *
 * <p>Esses endpoints retornam recursos de domínio (JSON de pauta).
 * Para as telas do app mobile (SDUI), use {@code /api/v1/telas/**}.
 *
 * <p>Versionamento por URL: nova versão = novo prefixo (/api/v2/pautas)
 * com novo controller, mantendo compatibilidade retroativa com v1.
 */
@RestController
@RequestMapping("${api.prefix}/pautas")
@RequiredArgsConstructor
@Tag(name = "Pautas", description = "Gerenciamento de pautas para votação")
public class PautaController {

    private final PautaService pautaService;

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    @Operation(summary = "Cadastrar nova pauta")
    public PautaResponse cadastrar(@Valid @RequestBody CadastrarPautaRequest request) {
        return pautaService.cadastrar(request);
    }

    @GetMapping
    @Operation(summary = "Listar pautas (paginado)")
    public Page<PautaResponse> listar(@PageableDefault(size = 20) Pageable pageable) {
        return pautaService.listar(pageable);
    }

    @GetMapping("/{id}")
    @Operation(summary = "Buscar pauta por ID")
    public PautaResponse buscarPorId(@PathVariable Long id) {
        return pautaService.buscarPorId(id);
    }
}
