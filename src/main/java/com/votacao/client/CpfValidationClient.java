package com.votacao.client;

import java.util.Random;

import org.springframework.stereotype.Component;

import com.votacao.exception.RegraDeNegocioException;

import br.com.caelum.stella.validation.CPFValidator;
import br.com.caelum.stella.validation.InvalidStateException;
import lombok.extern.slf4j.Slf4j;

/**
 * Facade/Client Fake para validação de CPF (Tarefa Bônus 1).
 *
 * <p>
 * Simula um serviço externo com comportamento aleatório:
 * <ul>
 * <li>CPF inválido (dígitos verificadores errados) → lança exceção equivalente
 * ao HTTP 404</li>
 * <li>CPF válido → retorna aleatoriamente ABLE_TO_VOTE ou UNABLE_TO_VOTE</li>
 * </ul>
 */
@Component
@Slf4j
public class CpfValidationClient {

    private static final Random RANDOM = new Random();

    public enum VotoStatus {
        ABLE_TO_VOTE, UNABLE_TO_VOTE
    }

    /**
     * Verifica se o associado está habilitado a votar pelo CPF informado.
     *
     * @param cpf CPF do associado (apenas dígitos)
     * @return {@link VotoStatus#ABLE_TO_VOTE} ou {@link VotoStatus#UNABLE_TO_VOTE}
     * @throws RegraDeNegocioException quando o CPF é inválido (simula HTTP 404)
     */
    public VotoStatus verificarHabilitacao(String cpf) {

        CPFValidator validator = new CPFValidator();
        try {
            validator.assertValid(cpf);
        } catch (InvalidStateException e) {
            log.warn("CPF inválido recebido: {}", mascarar(cpf));
            throw new RegraDeNegocioException("CPF inválido: associado não encontrado");
        }

        VotoStatus status = RANDOM.nextBoolean() ? VotoStatus.ABLE_TO_VOTE : VotoStatus.UNABLE_TO_VOTE;
        log.debug("CPF {} → {}", mascarar(cpf), status);
        return status;
    }

    private String mascarar(String cpf) {
        if (cpf == null || cpf.length() < 4)
            return "***";
        return cpf.substring(0, 3) + ".***.***-" + cpf.substring(cpf.length() - 2);
    }
}
