package com.votacao.controller;

import com.votacao.dto.VotacaoDTOs.*;
import com.votacao.service.VotoService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;

/**
 * Endpoints REST para registro de votos e consulta de resultados.
 */
@RestController
@RequestMapping("${api.prefix}/pautas/{pautaId}")
@RequiredArgsConstructor
@Tag(name = "Votos", description = "Registro de votos e resultado da votação")
public class VotoController {

    private final VotoService votoService;

    @PostMapping("/votos")
    @ResponseStatus(HttpStatus.CREATED)
    @Operation(summary = "Registrar voto de um associado",
               description = "O associado pode votar 'Sim' ou 'Não'. Cada associado vota apenas uma vez por pauta.")
    public void votar(
        @PathVariable Long pautaId,
        @Valid @RequestBody RegistrarVotoRequest request
    ) {
        votoService.registrarVoto(pautaId, request);
    }

    @GetMapping("/resultado")
    @Operation(summary = "Obter resultado da votação de uma pauta")
    public ResultadoResponse resultado(@PathVariable Long pautaId) {
        return votoService.contabilizar(pautaId);
    }
}
