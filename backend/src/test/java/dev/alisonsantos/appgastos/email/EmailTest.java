package dev.alisonsantos.appgastos.email;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.time.Duration;

import static org.assertj.core.api.Assertions.assertThat;

@DisplayName("Modelos de e-mail")
class EmailTest {

    @Test
    @DisplayName("O convite traz o nome, o link, o login e o prazo")
    void convite() {
        Email email = Email.convite("Gabriella", "gabi@teste.com", "http://app/definir-senha?codigo=abc",
                Duration.ofDays(3));

        assertThat(email.assunto()).isEqualTo("Seu acesso ao App Gastos");
        assertThat(email.texto())
                .contains("Olá, Gabriella!")
                .contains("http://app/definir-senha?codigo=abc")
                .contains("gabi@teste.com")
                .contains("3 dias");
    }

    @Test
    @DisplayName("A redefinição avisa que a senha atual continua valendo se não foi a pessoa")
    void redefinicao() {
        Email email = Email.redefinicao("Nelson", "http://app/x", Duration.ofHours(1));

        assertThat(email.texto()).contains("1 hora").contains("http://app/x").contains("continua valendo");
    }

    @Test
    @DisplayName("Prazos em português")
    void prazo() {
        assertThat(Email.prazo(Duration.ofHours(1))).isEqualTo("1 hora");
        assertThat(Email.prazo(Duration.ofHours(5))).isEqualTo("5 horas");
        assertThat(Email.prazo(Duration.ofDays(1))).isEqualTo("1 dia");
        assertThat(Email.prazo(Duration.ofDays(3))).isEqualTo("3 dias");
    }
}
