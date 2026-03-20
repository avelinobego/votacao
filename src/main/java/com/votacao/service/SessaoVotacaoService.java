package com.votacao.service;

import com.votacao.dto.VotacaoDTOs.*;
import com.votacao.exception.RecursoNaoEncontradoException;
import com.votacao.exception.RegraDeNegocioException;
import com.votacao.model.SessaoVotacao;
import com.votacao.repository.SessaoVotacaoRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;

/**
 * Serviço responsável pela abertura e consulta de sessões de votação.
 */
@Service
@RequiredArgsConstructor
@Slf4j
public class SessaoVotacaoService {

    private final SessaoVotacaoRepository sessaoRepository;
    private final PautaService pautaService;

    /**
     * Abre uma sessão de votação para a pauta informada.
     * Cada pauta admite apenas uma sessão de votação.
     */
    @Transactional
    public SessaoResponse abrirSessao(Long pautaId, AbrirSessaoRequest request) {
        if (sessaoRepository.existsByPautaId(pautaId)) {
            throw new RegraDeNegocioException(
                "Já existe uma sessão de votação para a pauta id=" + pautaId);
        }

        var pauta = pautaService.obterEntidade(pautaId);
        int duracao = (request != null) ? request.duracaoEfetiva() : 1;
        var encerramento = LocalDateTime.now().plusMinutes(duracao);

        var sessao = new SessaoVotacao(pauta, encerramento);
        sessao = sessaoRepository.save(sessao);

        log.info("Sessão aberta: pautaId={}, duração={}min, encerramento={}", pautaId, duracao, encerramento);
        return SessaoResponse.from(sessao);
    }

    /**
     * Busca sessão pelo id da pauta e valida se está aberta.
     */
    @Transactional(readOnly = true)
    public SessaoVotacao obterSessaoAberta(Long pautaId) {
        var sessao = sessaoRepository.findByPautaId(pautaId)
            .orElseThrow(() -> new RecursoNaoEncontradoException(
                "Nenhuma sessão de votação encontrada para a pauta id=" + pautaId));

        if (!sessao.isAberta()) {
            throw new RegraDeNegocioException("A sessão de votação está encerrada");
        }
        return sessao;
    }

    /**
     * Consulta o status da sessão de uma pauta.
     */
    @Transactional(readOnly = true)
    public SessaoResponse consultarSessao(Long pautaId) {
        var sessao = sessaoRepository.findByPautaId(pautaId)
            .orElseThrow(() -> new RecursoNaoEncontradoException(
                "Nenhuma sessão de votação encontrada para a pauta id=" + pautaId));
        return SessaoResponse.from(sessao);
    }
}
