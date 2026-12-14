package dev.alisonsantos.appgastos.email;

/** O servidor de e-mail recusou ou não respondeu. */
public class EmailException extends RuntimeException {

    public EmailException(String mensagem, Throwable causa) {
        super(mensagem, causa);
    }
}
