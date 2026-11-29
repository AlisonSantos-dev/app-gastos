package dev.alisonsantos.appgastos.seguranca;

import dev.alisonsantos.appgastos.usuario.Usuario;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.security.oauth2.jose.jws.MacAlgorithm;
import org.springframework.security.oauth2.jwt.JwsHeader;
import org.springframework.security.oauth2.jwt.JwtClaimsSet;
import org.springframework.security.oauth2.jwt.JwtEncoder;
import org.springframework.security.oauth2.jwt.JwtEncoderParameters;
import org.springframework.stereotype.Service;

import java.time.Clock;
import java.time.Instant;

/**
 * Gera o token de acesso (JWT) depois do login.
 *
 * O JWT é um texto em três partes (cabeçalho.dados.assinatura). Os dados
 * dizem quem é o usuário e até quando o token vale; a assinatura, feita
 * com a chave secreta do .env, garante que ninguém alterou nada. Por isso
 * o app não precisa guardar sessão: a cada requisição, ele só confere a
 * assinatura e a validade do token.
 *
 * O que vai dentro do token (as "claims"):
 *   sub:      o id do usuário
 *   email:    o e-mail
 *   perfil:   ADMIN ou MEMBRO (vira a permissão ROLE_ADMIN / ROLE_MEMBRO)
 *   pessoaId: a pessoa que ele representa (se houver)
 *
 * O token NÃO é criptografado, só assinado: qualquer um que o tenha
 * consegue LER o que está dentro. Por isso nunca vai nada sigiloso nele.
 */
@Service
public class TokenService {

    static final String EMISSOR = "app-gastos";

    private final JwtEncoder encoder;
    private final SegurancaProperties properties;
    private final Clock relogio;

    /**
     * @Autowired: com mais de um construtor, o Spring precisa saber qual
     * usar. O outro (com o relógio) é só para os testes.
     */
    @Autowired
    public TokenService(JwtEncoder encoder, SegurancaProperties properties) {
        this(encoder, properties, Clock.systemUTC());
    }

    TokenService(JwtEncoder encoder, SegurancaProperties properties, Clock relogio) {
        this.encoder = encoder;
        this.properties = properties;
        this.relogio = relogio;
    }

    public record TokenGerado(String token, Instant expiraEm) {
    }

    public TokenGerado gerar(Usuario usuario) {
        Instant agora = relogio.instant();
        Instant expiraEm = agora.plus(properties.tokenValidade());

        JwtClaimsSet.Builder dados = JwtClaimsSet.builder()
                .issuer(EMISSOR)
                .subject(String.valueOf(usuario.getId()))
                .issuedAt(agora)
                .expiresAt(expiraEm)
                .claim("email", usuario.getEmail())
                .claim("perfil", usuario.getPerfil().name());
        if (usuario.getPessoa() != null) {
            dados.claim("pessoaId", usuario.getPessoa().getId());
        }

        JwsHeader cabecalho = JwsHeader.with(MacAlgorithm.HS256).build();
        String token = encoder.encode(JwtEncoderParameters.from(cabecalho, dados.build())).getTokenValue();
        return new TokenGerado(token, expiraEm);
    }
}
