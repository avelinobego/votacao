package com.votacao.service;

import com.votacao.client.CpfValidationClient;
import com.votacao.client.CpfValidationClient.VotoStatus;
import com.votacao.dto.VotacaoDTOs.*;
import com.votacao.exception.RegraDeNegocioException;
import com.votacao.model.Pauta;
import com.votacao.model.SessaoVotacao;
import com.votacao.repository.VotoRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.LocalDateTime;

import static org.assertj.core.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
@DisplayName("VotoService")
class VotoServiceTest {

    @Mock private VotoRepository votoRepository;
    @Mock private SessaoVotacaoService sessaoService;
    @Mock private CpfValidationClient cpfClient;

    @InjectMocks
    private VotoService votoService;

    private SessaoVotacao sessao;

    @BeforeEach
    void setUp() {
        var pauta = new Pauta("Pauta Teste", null);
        sessao = new SessaoVotacao(pauta, LocalDateTime.now().plusMinutes(5));
    }

    @Test
    @DisplayName("deve registrar voto quando associado está habilitado")
    void deveRegistrarVoto() {
        when(cpfClient.verificarHabilitacao(anyString())).thenReturn(VotoStatus.ABLE_TO_VOTE);
        when(sessaoService.obterSessaoAberta(1L)).thenReturn(sessao);
        when(votoRepository.existsBySessaoIdAndAssociadoId(any(), anyString())).thenReturn(false);

        var request = new RegistrarVotoRequest("52998224725", "Sim");
        assertThatNoException().isThrownBy(() -> votoService.registrarVoto(1L, request));

        verify(votoRepository).save(any());
    }

    @Test
    @DisplayName("deve lançar exceção quando associado não está habilitado a votar")
    void deveLancarExcecaoQuandoNaoHabilitado() {
        when(cpfClient.verificarHabilitacao(anyString())).thenReturn(VotoStatus.UNABLE_TO_VOTE);

        var request = new RegistrarVotoRequest("52998224725", "Sim");
        assertThatThrownBy(() -> votoService.registrarVoto(1L, request))
            .isInstanceOf(RegraDeNegocioException.class)
            .hasMessageContaining("habilitado");
    }

    @Test
    @DisplayName("deve lançar exceção quando associado já votou")
    void deveLancarExcecaoVotoDuplicado() {
        when(cpfClient.verificarHabilitacao(anyString())).thenReturn(VotoStatus.ABLE_TO_VOTE);
        when(sessaoService.obterSessaoAberta(1L)).thenReturn(sessao);
        when(votoRepository.existsBySessaoIdAndAssociadoId(any(), anyString())).thenReturn(true);

        var request = new RegistrarVotoRequest("52998224725", "Sim");
        assertThatThrownBy(() -> votoService.registrarVoto(1L, request))
            .isInstanceOf(RegraDeNegocioException.class)
            .hasMessageContaining("já votou");
    }

    @Test
    @DisplayName("deve retornar resultado APROVADA quando há mais votos Sim")
    void deveRetornarResultadoAprovada() {
        var sessaoResponse = new SessaoResponse(1L, 1L, "Pauta Teste",
            LocalDateTime.now().minusMinutes(10), LocalDateTime.now().minusMinutes(5), false);

        when(sessaoService.consultarSessao(1L)).thenReturn(sessaoResponse);
        when(votoRepository.countBySessaoId(1L)).thenReturn(3L);
        when(votoRepository.countSimBySessaoId(1L)).thenReturn(2L);
        when(votoRepository.countNaoBySessaoId(1L)).thenReturn(1L);

        var resultado = votoService.contabilizar(1L);

        assertThat(resultado.resultado()).isEqualTo("APROVADA");
        assertThat(resultado.totalVotos()).isEqualTo(3L);
        assertThat(resultado.votosSim()).isEqualTo(2L);
    }

    @Test
    @DisplayName("deve retornar resultado EMPATE quando votos iguais")
    void deveRetornarResultadoEmpate() {
        var sessaoResponse = new SessaoResponse(1L, 1L, "Pauta Teste",
            LocalDateTime.now().minusMinutes(10), LocalDateTime.now().minusMinutes(5), false);

        when(sessaoService.consultarSessao(1L)).thenReturn(sessaoResponse);
        when(votoRepository.countBySessaoId(1L)).thenReturn(2L);
        when(votoRepository.countSimBySessaoId(1L)).thenReturn(1L);
        when(votoRepository.countNaoBySessaoId(1L)).thenReturn(1L);

        var resultado = votoService.contabilizar(1L);

        assertThat(resultado.resultado()).isEqualTo("EMPATE");
    }
}
