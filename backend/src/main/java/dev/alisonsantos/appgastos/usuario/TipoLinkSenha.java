package dev.alisonsantos.appgastos.usuario;

import java.time.Duration;

/**
 * Para que serve o link de senha, e quanto tempo ele vale.
 *
 * CONVITE:     primeiro acesso. Vale 3 dias, porque a pessoa pode demorar
 *              para ver o e-mail.
 * REDEFINICAO: "esqueci minha senha". Vale 1 hora: quem pediu está com o
 *              e-mail aberto, e um link curto é mais seguro.
 */
public enum TipoLinkSenha {

    CONVITE(Duration.ofDays(3)),
    REDEFINICAO(Duration.ofHours(1));

    private final Duration validade;

    TipoLinkSenha(Duration validade) {
        this.validade = validade;
    }

    public Duration getValidade() {
        return validade;
    }
}
