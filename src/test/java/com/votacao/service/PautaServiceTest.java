package com.votacao.service;

import com.votacao.dto.VotacaoDTOs.CadastrarPautaRequest;
import com.votacao.exception.RecursoNaoEncontradoException;
import com.votacao.model.Pauta;
import com.votacao.repository.PautaRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.Optional;

import static org.assertj.core.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
@DisplayName("PautaService")
class PautaServiceTest {

    @Mock
    private PautaRepository pautaRepository;

    @InjectMocks
    private PautaService pautaService;

    private Pauta pauta;

    @BeforeEach
    void setUp() {
        pauta = new Pauta("Orçamento 2025", "Aprovação do orçamento anual");
        // simula geração de ID pelo banco
        try {
            var field = Pauta.class.getDeclaredField("id");
            field.setAccessible(true);
            field.set(pauta, 1L);
        } catch (Exception ignored) {}
    }

    @Test
    @DisplayName("deve cadastrar uma pauta e retornar o DTO com id")
    void deveCadastrarPauta() {
        when(pautaRepository.save(any(Pauta.class))).thenReturn(pauta);

        var request = new CadastrarPautaRequest("Orçamento 2025", "Aprovação do orçamento anual");
        var response = pautaService.cadastrar(request);

        assertThat(response.id()).isEqualTo(1L);
        assertThat(response.titulo()).isEqualTo("Orçamento 2025");
        verify(pautaRepository).save(any(Pauta.class));
    }

    @Test
    @DisplayName("deve lançar RecursoNaoEncontradoException ao buscar pauta inexistente")
    void deveLancarExcecaoQuandoPautaNaoEncontrada() {
        when(pautaRepository.findById(99L)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> pautaService.buscarPorId(99L))
            .isInstanceOf(RecursoNaoEncontradoException.class)
            .hasMessageContaining("99");
    }

    @Test
    @DisplayName("deve retornar DTO ao buscar pauta existente")
    void deveBuscarPautaPorId() {
        when(pautaRepository.findById(1L)).thenReturn(Optional.of(pauta));

        var response = pautaService.buscarPorId(1L);

        assertThat(response.titulo()).isEqualTo("Orçamento 2025");
    }
}
