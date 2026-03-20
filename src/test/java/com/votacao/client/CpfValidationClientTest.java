package com.votacao.client;

import com.votacao.exception.RegraDeNegocioException;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import static org.assertj.core.api.Assertions.*;

@DisplayName("CpfValidationClient")
class CpfValidationClientTest {

    private final CpfValidationClient client = new CpfValidationClient();

    // CPFs matematicamente válidos (dígitos verificadores corretos)
    private static final String[] CPFs_VALIDOS = {
        "52998224725",
        "11144477735",
        "33700394000"
    };

    @ParameterizedTest
    @ValueSource(strings = {"52998224725", "11144477735", "33700394000"})
    @DisplayName("CPF válido deve retornar ABLE_TO_VOTE ou UNABLE_TO_VOTE (aleatório)")
    void cpfValidoDeveRetornarStatusValido(String cpf) {
        // Como o resultado é aleatório, apenas garantimos que não lança exceção
        // e retorna um dos dois valores esperados
        assertThatCode(() -> {
            var status = client.verificarHabilitacao(cpf);
            assertThat(status).isIn(
                CpfValidationClient.VotoStatus.ABLE_TO_VOTE,
                CpfValidationClient.VotoStatus.UNABLE_TO_VOTE
            );
        }).doesNotThrowAnyException();
    }

    @ParameterizedTest
    @ValueSource(strings = {
        "00000000000",  // todos iguais
        "11111111111",  // todos iguais
        "12345678900",  // dígitos errados
        "00000000001",  // dígitos errados
        "abc",          // não numérico
        ""              // vazio
    })
    @DisplayName("CPF inválido deve lançar RegraDeNegocioException")
    void cpfInvalidoDeveLancarExcecao(String cpfInvalido) {
        assertThatThrownBy(() -> client.verificarHabilitacao(cpfInvalido))
            .isInstanceOf(RegraDeNegocioException.class)
            .hasMessageContaining("CPF inválido");
    }

    @Test
    @DisplayName("CPF com formatação (pontos e traço) deve ser aceito se matematicamente válido")
    void cpfComFormatacaoDeveSerAceito() {
        // 529.982.247-25 → remove máscara → 52998224725 (válido)
        assertThatCode(() -> client.verificarHabilitacao("529.982.247-25"))
            .doesNotThrowAnyException();
    }

    @Test
    @DisplayName("CPF com todos dígitos iguais deve ser rejeitado mesmo com dígitos verificadores forjados")
    void cpfComDigitosIguaisDeveSerRejeitado() {
        // 999.999.999-99 passaria na aritmética se não houvesse a regra especial
        assertThatThrownBy(() -> client.verificarHabilitacao("99999999999"))
            .isInstanceOf(RegraDeNegocioException.class);
    }

    @Test
    @DisplayName("deve retornar um dos dois status ao longo de múltiplas chamadas (cobertura probabilística)")
    void deveRetornarAmbosStatusAoLongoDoTempo() {
        // Com 50 chamadas e probabilidade 50/50, a chance de nunca ver os dois é astronomicamente baixa
        var statusEncontrados = new java.util.HashSet<CpfValidationClient.VotoStatus>();

        for (int i = 0; i < 50; i++) {
            try {
                statusEncontrados.add(client.verificarHabilitacao("52998224725"));
            } catch (Exception ignored) {}
        }

        // Garante que a aleatoriedade está funcionando
        assertThat(statusEncontrados)
            .as("Após 50 chamadas, ambos os status devem ter aparecido")
            .hasSizeGreaterThan(1);
    }
}
