package dev.alisonsantos.appgastos.seguranca;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;

import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * Testes da proteção contra força bruta no login.
 */
@DisplayName("Segurança: limite de tentativas de login")
class LimitadorTentativasTest {

    private static final String EMAIL = "alison@exemplo.com";

    /** Um relógio que o teste consegue "avançar". */
    private static final class RelogioDeTeste extends Clock {
        private Instant agora = Instant.parse("2026-11-29T12:00:00Z");

        void avancar(Duration tempo) {
            agora = agora.plus(tempo);
        }

        @Override
        public Instant instant() {
            return agora;
        }

        @Override
        public java.time.ZoneId getZone() {
            return ZoneOffset.UTC;
        }

        @Override
        public Clock withZone(java.time.ZoneId zona) {
            return this;
        }
    }

    private final RelogioDeTeste relogio = new RelogioDeTeste();
    private final LimitadorTentativas limitador = new LimitadorTentativas(relogio);

    @Test
    @DisplayName("Depois de 5 senhas erradas, o e-mail fica bloqueado")
    void bloqueiaDepoisDeCinco() {
        errar(4);
        assertThatCode(() -> limitador.verificar(EMAIL)).doesNotThrowAnyException();

        errar(1);
        assertThatThrownBy(() -> limitador.verificar(EMAIL)).isInstanceOf(MuitasTentativasException.class);
    }

    @Test
    @DisplayName("Depois de 15 minutos, o bloqueio acaba")
    void liberaDepoisDoTempo() {
        errar(5);
        relogio.avancar(Duration.ofMinutes(16));

        assertThatCode(() -> limitador.verificar(EMAIL)).doesNotThrowAnyException();
    }

    @Test
    @DisplayName("Um login certo zera as falhas")
    void loginCertoZera() {
        errar(4);
        limitador.limpar(EMAIL);
        errar(4);

        assertThatCode(() -> limitador.verificar(EMAIL)).doesNotThrowAnyException();
    }

    @Test
    @DisplayName("Maiúsculas e espaços no e-mail não driblam o limite")
    void mesmoEmailEscritoDiferente() {
        errar(3);
        limitador.registrarFalha("  ALISON@Exemplo.com ");
        limitador.registrarFalha("Alison@exemplo.COM");

        assertThatThrownBy(() -> limitador.verificar(EMAIL)).isInstanceOf(MuitasTentativasException.class);
    }

    private void errar(int vezes) {
        for (int i = 0; i < vezes; i++) {
            limitador.registrarFalha(EMAIL);
        }
    }
}
