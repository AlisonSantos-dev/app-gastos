package dev.alisonsantos.appgastos.email;

import java.time.Duration;

/**
 * Um e-mail pronto (assunto e texto), e os modelos que o app usa.
 *
 * Texto simples (sem HTML): abre bem em qualquer celular e quase nunca
 * cai no spam.
 */
public record Email(String assunto, String texto) {

    /** Primeiro acesso: o administrador criou o login, a pessoa cria a senha. */
    public static Email convite(String nome, String login, String link, Duration validade) {
        return new Email("Seu acesso ao App Gastos", """
                Olá, %s!

                Você foi convidado(a) para o App Gastos, onde você acompanha os seus gastos de cada mês.

                Para criar a sua senha, abra o link abaixo (ele vale por %s):
                %s

                Depois, é só entrar com o seu e-mail (%s) e a senha que você criou.

                Se você não esperava este e-mail, pode ignorar.
                """.formatted(nome, prazo(validade), link, login));
    }

    /** "Esqueci minha senha". */
    public static Email redefinicao(String nome, String link, Duration validade) {
        return new Email("Redefinir a senha do App Gastos", """
                Olá, %s!

                Recebemos um pedido para redefinir a sua senha do App Gastos.

                Para criar uma senha nova, abra o link abaixo (ele vale por %s):
                %s

                Se não foi você que pediu, pode ignorar este e-mail: a sua senha atual continua valendo.
                """.formatted(nome, prazo(validade), link));
    }

    /** 1 hora / 3 dias, em português. */
    static String prazo(Duration validade) {
        long dias = validade.toDays();
        if (dias >= 1) {
            return dias == 1 ? "1 dia" : dias + " dias";
        }
        long horas = validade.toHours();
        return horas == 1 ? "1 hora" : horas + " horas";
    }
}
