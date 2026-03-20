package com.votacao.service;

import com.votacao.dto.VotacaoDTOs.*;
import com.votacao.exception.RecursoNaoEncontradoException;
import com.votacao.model.Pauta;
import com.votacao.repository.PautaRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Serviço responsável pelo ciclo de vida das pautas.
 */
@Service
@RequiredArgsConstructor
@Slf4j
public class PautaService {

    private final PautaRepository pautaRepository;

    /**
     * Cadastra uma nova pauta.
     */
    @Transactional
    public PautaResponse cadastrar(CadastrarPautaRequest request) {
        var pauta = new Pauta(request.titulo(), request.descricao());
        pauta = pautaRepository.save(pauta);
        log.info("Pauta cadastrada: id={}, titulo={}", pauta.getId(), pauta.getTitulo());
        return PautaResponse.from(pauta);
    }

    /**
     * Busca uma pauta por id.
     */
    @Transactional(readOnly = true)
    public PautaResponse buscarPorId(Long id) {
        return pautaRepository.findById(id)
            .map(PautaResponse::from)
            .orElseThrow(() -> new RecursoNaoEncontradoException("Pauta não encontrada: id=" + id));
    }

    /**
     * Lista todas as pautas com paginação.
     */
    @Transactional(readOnly = true)
    public Page<PautaResponse> listar(Pageable pageable) {
        return pautaRepository.findAll(pageable).map(PautaResponse::from);
    }

    /**
     * Retorna a entidade Pauta ou lança exceção.
     */
    @Transactional(readOnly = true)
    public Pauta obterEntidade(Long id) {
        return pautaRepository.findById(id)
            .orElseThrow(() -> new RecursoNaoEncontradoException("Pauta não encontrada: id=" + id));
    }
}
