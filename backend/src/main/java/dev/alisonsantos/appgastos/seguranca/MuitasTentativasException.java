package dev.alisonsantos.appgastos.seguranca;

/** Tentativas de login demais em pouco tempo. Vira HTTP 429. */
public class MuitasTentativasException extends RuntimeException {

    public MuitasTentativasException(long minutos) {
        super("Muitas tentativas de login. Tente de novo em " + minutos + " minuto(s).");
    }
}
