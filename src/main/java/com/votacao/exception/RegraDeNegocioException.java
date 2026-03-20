package com.votacao.exception;

/**
 * Exceção lançada quando uma regra de negócio é violada (resulta em HTTP 422).
 */
public class RegraDeNegocioException extends RuntimeException {
    public RegraDeNegocioException(String mensagem) {
        super(mensagem);
    }
}
