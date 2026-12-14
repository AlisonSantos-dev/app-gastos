package dev.alisonsantos.appgastos.pluggy;

/**
 * Erro ao conversar com a Pluggy.
 *
 * Traz uma mensagem em português, que explica o que fazer,
 * em vez do erro técnico da biblioteca HTTP.
 *
 * TEMPORÁRIA: um erro que costuma passar sozinho (a Pluggy fora do ar por
 * alguns segundos, limite de requisições, internet oscilando). Nesses
 * casos vale a pena esperar um pouco e tentar de novo. Um erro de
 * credencial ou de id errado não passa sozinho: não adianta repetir.
 */
public class PluggyException extends RuntimeException {

    private final boolean temporaria;

    public PluggyException(String mensagem) {
        this(mensagem, null, false);
    }

    public PluggyException(String mensagem, Throwable causa) {
        this(mensagem, causa, false);
    }

    public PluggyException(String mensagem, Throwable causa, boolean temporaria) {
        super(mensagem, causa);
        this.temporaria = temporaria;
    }

    /** True quando vale a pena tentar de novo daqui a pouco. */
    public boolean isTemporaria() {
        return temporaria;
    }
}
