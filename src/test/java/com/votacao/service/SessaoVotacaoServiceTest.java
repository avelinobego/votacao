package com.votacao.service;

import com.votacao.dto.VotacaoDTOs.AbrirSessaoRequest;
import com.votacao.exception.RecursoNaoEncontradoException;
import com.votacao.exception.RegraDeNegocioException;
import com.votacao.model.Pauta;
import com.votacao.model.SessaoVotacao;
import com.votacao.repository.SessaoVotacaoRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.LocalDateTime;
import java.util.Optional;

import static org.assertj.core.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
@DisplayName("SessaoVotacaoService")
class SessaoVotacaoServiceTest {

    @Mock private SessaoVotacaoRepository sessaoRepository;
    @Mock private PautaService pautaService;

    @InjectMocks private SessaoVotacaoService sessaoService;

    private Pauta pauta;

    @BeforeEach
    void setUp() {
        pauta = new Pauta("Pauta Teste", "Desc");
        try {
            var f = Pauta.class.getDeclaredField("id");
            f.setAccessible(true);
            f.set(pauta, 1L);
        } catch (Exception ignored) {}
    }

    @Test
    @DisplayName("deve abrir sessão com duração padrão de 1 minuto quando não informada")
    void deveAbrirSessaoComDuracaoPadrao() {
        when(sessaoRepository.existsByPautaId(1L)).thenReturn(false);
        when(pautaService.obterEntidade(1L)).thenReturn(pauta);
        when(sessaoRepository.save(any())).thenAnswer(inv -> inv.getArgument(0));

        var response = sessaoService.abrirSessao(1L, new AbrirSessaoRequest(null));

        assertThat(response.encerramento())
            .isAfter(response.abertura())
            .isBefore(LocalDateTime.now().plusMinutes(2));
    }

    @Test
    @DisplayName("deve abrir sessão com duração informada")
    void deveAbrirSessaoComDuracaoInformada() {
        when(sessaoRepository.existsByPautaId(1L)).thenReturn(false);
        when(pautaService.obterEntidade(1L)).thenReturn(pauta);
        when(sessaoRepository.save(any())).thenAnswer(inv -> inv.getArgument(0));

        var response = sessaoService.abrirSessao(1L, new AbrirSessaoRequest(10));

        assertThat(response.encerramento())
            .isAfter(LocalDateTime.now().plusMinutes(9));
        assertThat(response.aberta()).isTrue();
    }

    @Test
    @DisplayName("deve lançar exceção ao tentar abrir segunda sessão para a mesma pauta")
    void deveLancarExcecaoSessaoDuplicada() {
        when(sessaoRepository.existsByPautaId(1L)).thenReturn(true);

        assertThatThrownBy(() -> sessaoService.abrirSessao(1L, new AbrirSessaoRequest(5)))
            .isInstanceOf(RegraDeNegocioException.class)
            .hasMessageContaining("sessão");
    }

    @Test
    @DisplayName("deve lançar exceção ao buscar sessão aberta quando nenhuma existe")
    void deveLancarExcecaoSessaoNaoEncontrada() {
        when(sessaoRepository.findByPautaId(1L)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> sessaoService.obterSessaoAberta(1L))
            .isInstanceOf(RecursoNaoEncontradoException.class);
    }

    @Test
    @DisplayName("deve lançar exceção ao buscar sessão aberta quando sessão está encerrada")
    void deveLancarExcecaoSessaoEncerrada() {
        var sessaoEncerrada = new SessaoVotacao(pauta, LocalDateTime.now().minusMinutes(1));
        when(sessaoRepository.findByPautaId(1L)).thenReturn(Optional.of(sessaoEncerrada));

        assertThatThrownBy(() -> sessaoService.obterSessaoAberta(1L))
            .isInstanceOf(RegraDeNegocioException.class)
            .hasMessageContaining("encerrada");
    }

    @Test
    @DisplayName("deve retornar sessão quando está aberta")
    void deveRetornarSessaoAberta() {
        var sessaoAberta = new SessaoVotacao(pauta, LocalDateTime.now().plusMinutes(5));
        when(sessaoRepository.findByPautaId(1L)).thenReturn(Optional.of(sessaoAberta));

        var sessao = sessaoService.obterSessaoAberta(1L);

        assertThat(sessao.isAberta()).isTrue();
        verify(sessaoRepository).findByPautaId(1L);
    }
}
