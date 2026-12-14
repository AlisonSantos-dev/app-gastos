package dev.alisonsantos.appgastos.usuario;

import dev.alisonsantos.appgastos.email.Email;
import dev.alisonsantos.appgastos.email.EmailException;
import dev.alisonsantos.appgastos.email.EnvioEmail;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

import java.time.Duration;
import java.time.Instant;
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Convite e "esqueci minha senha": gera o link e manda o e-mail.
 *
 * Sem @Transactional de propósito: o link é gravado (LinkSenhaService,
 * transação curta) e SÓ DEPOIS o e-mail é enviado.
 */
@Service
public class AcessoPorEmailService {

    private static final Logger log = LoggerFactory.getLogger(AcessoPorEmailService.class);

    /** Um "esqueci minha senha" por e-mail a cada 2 minutos (evita encher a caixa de alguém). */
    static final Duration INTERVALO_MINIMO = Duration.ofMinutes(2);

    private final LinkSenhaService linkSenhaService;
    private final EnvioEmail envioEmail;
    private final Map<String, Instant> ultimosPedidos = new ConcurrentHashMap<>();

    public AcessoPorEmailService(LinkSenhaService linkSenhaService, EnvioEmail envioEmail) {
        this.linkSenhaService = linkSenhaService;
        this.envioEmail = envioEmail;
    }

    /**
     * O administrador convida alguém. O link também volta na resposta: se
     * o e-mail falhar (ou não estiver configurado), dá para mandar o link
     * por outro caminho.
     */
    public ConviteResponse convidar(Long usuarioId) {
        LinkSenhaService.LinkGerado link = linkSenhaService.gerar(usuarioId, TipoLinkSenha.CONVITE);
        Email email = Email.convite(link.nome(), link.email(), link.link(), TipoLinkSenha.CONVITE.getValidade());
        try {
            boolean enviado = envioEmail.enviar(link.email(), email);
            String mensagem = enviado
                    ? "Convite enviado para " + link.email() + "."
                    : "O envio de e-mail não está configurado. Copie o link e mande para a pessoa.";
            return new ConviteResponse(link.email(), enviado, link.link(), link.expiraEm(), mensagem);
        } catch (EmailException e) {
            return new ConviteResponse(link.email(), false, link.link(), link.expiraEm(),
                    e.getMessage() + " Você ainda pode copiar o link e mandar para a pessoa.");
        }
    }

    /**
     * "Esqueci minha senha". Nunca conta para quem pediu se o e-mail existe:
     * a resposta é sempre a mesma. Senão, qualquer um descobriria quais
     * e-mails têm login no app.
     */
    public void esqueciSenha(String emailInformado) {
        String chave = emailInformado == null ? "" : emailInformado.trim().toLowerCase(Locale.ROOT);
        Instant agora = Instant.now();
        Instant anterior = ultimosPedidos.put(chave, agora);
        if (anterior != null && anterior.plus(INTERVALO_MINIMO).isAfter(agora)) {
            log.info("Esqueci a senha: pedido repetido em menos de {} min, ignorado", INTERVALO_MINIMO.toMinutes());
            return;
        }

        linkSenhaService.gerarRedefinicao(chave).ifPresent(link -> {
            Email email = Email.redefinicao(link.nome(), link.link(), TipoLinkSenha.REDEFINICAO.getValidade());
            try {
                envioEmail.enviar(link.email(), email);
            } catch (EmailException e) {
                // Já foi para o log no EnvioEmail. A resposta continua igual.
            }
        });
    }
}
