package dev.alisonsantos.appgastos.usuario;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.HashSet;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;

@DisplayName("Segurança: código do link de senha")
class CodigoSeguroTest {

    @Test
    @DisplayName("O código tem 43 caracteres que cabem num link, e nunca se repete")
    void codigoAleatorio() {
        Set<String> codigos = new HashSet<>();
        for (int i = 0; i < 1000; i++) {
            String codigo = CodigoSeguro.gerar();
            assertThat(codigo).hasSize(43).matches("[A-Za-z0-9_-]+");
            codigos.add(codigo);
        }
        assertThat(codigos).hasSize(1000);
    }

    @Test
    @DisplayName("O hash é sempre o mesmo para o mesmo código, e diferente do código")
    void hash() {
        String codigo = CodigoSeguro.gerar();

        assertThat(CodigoSeguro.hash(codigo))
                .isEqualTo(CodigoSeguro.hash(codigo))
                .hasSize(64)
                .isNotEqualTo(codigo)
                .isNotEqualTo(CodigoSeguro.hash(codigo + "x"));
    }
}
