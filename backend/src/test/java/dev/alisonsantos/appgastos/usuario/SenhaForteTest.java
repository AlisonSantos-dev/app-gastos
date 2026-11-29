package dev.alisonsantos.appgastos.usuario;

import dev.alisonsantos.appgastos.comum.RegraNegocioException;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

@DisplayName("Segurança: regras da senha")
class SenhaForteTest {

    @Test
    @DisplayName("Senha com 8 ou mais caracteres, letras e números é aceita")
    void senhaBoa() {
        assertThatCode(() -> SenhaForte.validar("gastos2026")).doesNotThrowAnyException();
    }

    @ParameterizedTest(name = "\"{0}\" é recusada")
    @ValueSource(strings = {"abc123", "12345678", "senhasemnumero", ""})
    void senhasFracas(String senha) {
        assertThatThrownBy(() -> SenhaForte.validar(senha)).isInstanceOf(RegraNegocioException.class);
    }
}
