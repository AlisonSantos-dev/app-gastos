package dev.alisonsantos.appgastos.acesso;

import org.springframework.core.convert.converter.Converter;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.server.resource.InvalidBearerTokenException;
import org.springframework.security.oauth2.server.resource.authentication.AbstractOAuth2TokenAuthenticationToken;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;
import org.springframework.stereotype.Component;

import java.util.List;

/**
 * Transforma o token conferido em "quem é e o que pode".
 *
 * O token só diz QUEM é (o subject = id do usuário). As permissões vêm do banco,
 * pelo ProvedorPermissoes, a cada requisição. Cada uma vira uma "authority" com o
 * próprio nome do enum (ex.: CAIXA_VER), que é o que o hasAuthority(...) dos
 * controllers confere.
 */
@Component
public class ConversorDePermissoes implements Converter<Jwt, AbstractOAuth2TokenAuthenticationToken<Jwt>> {

    private final ProvedorPermissoes provedor;

    public ConversorDePermissoes(ProvedorPermissoes provedor) {
        this.provedor = provedor;
    }

    @Override
    public AbstractOAuth2TokenAuthenticationToken<Jwt> convert(Jwt token) {
        long usuarioId;
        try {
            usuarioId = Long.parseLong(token.getSubject());
        } catch (NumberFormatException e) {
            throw new InvalidBearerTokenException("Token sem usuário válido.");
        }
        // Usuário apagado ou desativado: o token deixa de valer na hora (401)
        List<GrantedAuthority> autoridades = provedor.permissoesDe(usuarioId)
                .orElseThrow(() -> new InvalidBearerTokenException("Usuário inexistente ou desativado."))
                .stream()
                .<GrantedAuthority>map(permissao -> new SimpleGrantedAuthority(permissao.name()))
                .toList();
        return new JwtAuthenticationToken(token, autoridades, token.getSubject());
    }
}
