package dev.alisonsantos.appgastos.seguranca;

/**
 * E-mail ou senha errados (ou usuário desativado). Vira HTTP 401.
 * A mensagem é sempre a mesma, para não revelar qual dos dois estava errado.
 */
public class CredenciaisInvalidasException extends RuntimeException {

    public CredenciaisInvalidasException() {
        super("E-mail ou senha inválidos.");
    }
}
