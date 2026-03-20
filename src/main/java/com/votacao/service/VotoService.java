package com.votacao.service;

import com.votacao.client.CpfValidationClient;
import com.votacao.client.CpfValidationClient.VotoStatus;
import com.votacao.dto.VotacaoDTOs.*;
import com.votacao.exception.RegraDeNegocioException;
import com.votacao.model.Voto;
import com.votacao.repository.VotoRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Serviço responsável por registrar votos e contabilizar resultados.
 */
@Service
@RequiredArgsConstructor
@Slf4j
public class VotoService {

    private final VotoRepository votoRepository;
    private final SessaoVotacaoService sessaoService;
    private final CpfValidationClient cpfClient;

    /**
     * Registra o voto de um associado em uma pauta.
     * Valida: CPF, sessão aberta, voto duplicado.
     */
    @Transactional
    public void registrarVoto(Long pautaId, RegistrarVotoRequest request) {
        // Bônus 1: validação de CPF
        VotoStatus status = cpfClient.verificarHabilitacao(request.associadoId());
        if (status == VotoStatus.UNABLE_TO_VOTE) {
            throw new RegraDeNegocioException(
                "Associado não está habilitado a votar neste momento");
        }

        var sessao = sessaoService.obterSessaoAberta(pautaId);

        if (votoRepository.existsBySessaoIdAndAssociadoId(sessao.getId(), request.associadoId())) {
            throw new RegraDeNegocioException("Associado já votou nesta pauta");
        }

        var voto = new Voto(sessao, request.associadoId(), request.respostaBoolean());
        votoRepository.save(voto);

        log.info("Voto registrado: pautaId={}, associadoId={}, resposta={}",
            pautaId, request.associadoId(), request.resposta());
    }

    /**
     * Contabiliza e retorna o resultado da votação de uma pauta.
     * Pode ser consultado mesmo com a sessão encerrada.
     */
    @Transactional(readOnly = true)
    public ResultadoResponse contabilizar(Long pautaId) {
        var sessaoResponse = sessaoService.consultarSessao(pautaId);
        Long sessaoId = sessaoResponse.id();

        long total = votoRepository.countBySessaoId(sessaoId);
        long sim   = votoRepository.countSimBySessaoId(sessaoId);
        long nao   = votoRepository.countNaoBySessaoId(sessaoId);

        String resultado = switch (Long.compare(sim, nao)) {
            case 1  -> "APROVADA";
            case -1 -> "REPROVADA";
            default -> "EMPATE";
        };

        log.info("Resultado pauta {}: {} (sim={}, nao={})", pautaId, resultado, sim, nao);

        return new ResultadoResponse(pautaId, sessaoResponse.pautaTitulo(), total, sim, nao, resultado);
    }
}
