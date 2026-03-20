package com.votacao.exception;

/**
 * Exceção lançada quando um recurso não é encontrado (resulta em HTTP 404).
 */
public class RecursoNaoEncontradoException extends RuntimeException {
    public RecursoNaoEncontradoException(String mensagem) {
        super(mensagem);
    }
}
