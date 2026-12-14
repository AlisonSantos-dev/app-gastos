package dev.alisonsantos.appgastos.email;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.mail.MailException;
import org.springframework.mail.SimpleMailMessage;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.stereotype.Component;
import org.springframework.util.StringUtils;

/**
 * Manda e-mails de texto simples, pelo servidor SMTP configurado no .env.
 *
 * SMTP é o "correio" dos e-mails: o app entrega a mensagem para um
 * servidor (ex.: o do Gmail, smtp.gmail.com), e ele entrega na caixa
 * de entrada da pessoa. Por isso precisa de usuário e senha (no Gmail,
 * uma "senha de app", nunca a sua senha normal).
 *
 * JavaMailSender: o "cliente de e-mail" do Spring. O Spring Boot cria ele
 * sozinho a partir do bloco "spring.mail" do application.yaml.
 *
 * SEM CONFIGURAÇÃO (MAIL_HOST vazio): não envia nada, só escreve o e-mail
 * no log. Assim dá para desenvolver e testar sem um servidor de e-mail.
 */
@Component
public class EnvioEmail {

    private static final Logger log = LoggerFactory.getLogger(EnvioEmail.class);

    private final ObjectProvider<JavaMailSender> mailSender;
    private final String host;
    private final String remetente;

    public EnvioEmail(ObjectProvider<JavaMailSender> mailSender,
                      @Value("${spring.mail.host:}") String host,
                      @Value("${app.email.remetente:}") String remetente,
                      @Value("${spring.mail.username:}") String usuario) {
        this.mailSender = mailSender;
        this.host = host;
        // Sem remetente definido, usa a própria conta do SMTP (o Gmail exige isso)
        this.remetente = StringUtils.hasText(remetente) ? remetente : usuario;
    }

    /** Se o envio de e-mail está configurado no .env. */
    public boolean configurado() {
        return StringUtils.hasText(host) && mailSender.getIfAvailable() != null;
    }

    /**
     * @return true se o e-mail foi entregue ao servidor; false se o e-mail
     *         não está configurado (aí ele só foi escrito no log)
     * @throws EmailException se o servidor recusou ou não respondeu
     */
    public boolean enviar(String para, Email email) {
        if (!configurado()) {
            log.warn("""
                    E-mail NÃO enviado (MAIL_HOST não está no .env). Era este:
                    Para: {}
                    Assunto: {}

                    {}""", para, email.assunto(), email.texto());
            return false;
        }

        SimpleMailMessage mensagem = new SimpleMailMessage();
        mensagem.setFrom("App Gastos <" + remetente + ">");
        mensagem.setTo(para);
        mensagem.setSubject(email.assunto());
        mensagem.setText(email.texto());
        try {
            mailSender.getObject().send(mensagem);
            log.info("E-mail enviado para {}: {}", para, email.assunto());
            return true;
        } catch (MailException e) {
            log.error("Falha ao enviar e-mail para {}", para, e);
            throw new EmailException("O servidor de e-mail recusou o envio. Confira o MAIL_* no .env.", e);
        }
    }
}
