package dev.alisonsantos.appgastos.seguranca;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Proteção contra "força bruta": depois de 5 senhas erradas para o mesmo
 * e-mail, o login dele fica bloqueado por 15 minutos.
 *
 * Sem isso, um robô poderia testar milhares de senhas por minuto.
 *
 * Fica em memória (ConcurrentHashMap, seguro para várias requisições ao
 * mesmo tempo). Se o app reiniciar, as contagens zeram, o que é aceitável
 * para um app de família com um servidor só.
 */
@Component
public class LimitadorTentativas {

    static final int MAXIMO_FALHAS = 5;
    static final Duration BLOQUEIO = Duration.ofMinutes(15);

    private record Registro(int falhas, Instant primeiraFalha) {
    }

    private final Map<String, Registro> registros = new ConcurrentHashMap<>();
    private final Clock relogio;

    @Autowired
    public LimitadorTentativas() {
        this(Clock.systemUTC());
    }

    /** Recebe o relógio para os testes conseguirem "avançar o tempo". */
    LimitadorTentativas(Clock relogio) {
        this.relogio = relogio;
    }

    /** Antes de conferir a senha: se este e-mail estiver bloqueado, recusa. */
    public void verificar(String email) {
        Registro registro = registros.get(chave(email));
        if (registro == null) {
            return;
        }
        Instant liberaEm = registro.primeiraFalha().plus(BLOQUEIO);
        if (relogio.instant().isAfter(liberaEm)) {
            registros.remove(chave(email)); // o tempo passou: zera
            return;
        }
        if (registro.falhas() >= MAXIMO_FALHAS) {
            long minutos = Math.max(1, Duration.between(relogio.instant(), liberaEm).toMinutes());
            throw new MuitasTentativasException(minutos);
        }
    }

    public void registrarFalha(String email) {
        registros.merge(chave(email), new Registro(1, relogio.instant()),
                (atual, nova) -> new Registro(atual.falhas() + 1, atual.primeiraFalha()));
    }

    /** Login certo: zera as falhas deste e-mail. */
    public void limpar(String email) {
        registros.remove(chave(email));
    }

    private String chave(String email) {
        return email == null ? "" : email.trim().toLowerCase(Locale.ROOT);
    }
}
