package dev.alisonsantos.appgastos.seguranca;

import com.nimbusds.jose.jwk.source.ImmutableSecret;
import dev.alisonsantos.appgastos.pessoa.Pessoa;
import dev.alisonsantos.appgastos.pessoa.TipoPessoa;
import dev.alisonsantos.appgastos.acesso.PerfilAcesso;
import dev.alisonsantos.appgastos.acesso.Permissao;
import dev.alisonsantos.appgastos.usuario.Usuario;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.security.oauth2.jose.jws.MacAlgorithm;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.security.oauth2.jwt.JwtException;
import org.springframework.security.oauth2.jwt.NimbusJwtDecoder;
import org.springframework.security.oauth2.jwt.NimbusJwtEncoder;
import org.springframework.test.util.ReflectionTestUtils;

import javax.crypto.SecretKey;
import javax.crypto.spec.SecretKeySpec;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.EnumSet;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * Testes do token de acesso (JWT), com as bibliotecas de verdade:
 * gera um token e confere com o mesmo decodificador que o app usa.
 */
@DisplayName("Segurança: token de acesso")
class TokenServiceTest {

    private static final String SEGREDO = "um-segredo-de-teste-com-mais-de-32-caracteres";

    private final SegurancaProperties properties =
            new SegurancaProperties(SEGREDO, Duration.ofHours(8), null, null);
    private final TokenService tokenService =
            new TokenService(new NimbusJwtEncoder(new ImmutableSecret<>(chave(SEGREDO))), properties);

    @Test
    @DisplayName("O token gerado no login traz o usuário e a pessoa (e NÃO o perfil: as permissões vêm do banco)")
    void tokenComOsDados() {
        Usuario gabriella = usuario(7L, "gabriella@exemplo.com", perfil("Membro"), 2L);

        TokenService.TokenGerado gerado = tokenService.gerar(gabriella);
        Jwt token = decodificador(SEGREDO).decode(gerado.token());

        assertThat(token.getSubject()).isEqualTo("7");
        assertThat(token.getClaimAsString("email")).isEqualTo("gabriella@exemplo.com");
        assertThat(token.getClaims()).doesNotContainKeys("perfil", "permissoes");
        assertThat(token.<Long>getClaim("pessoaId")).isEqualTo(2L);
        assertThat(token.getClaimAsString("iss")).isEqualTo(TokenService.EMISSOR);
    }

    @Test
    @DisplayName("O token vence depois de 8 horas")
    void validade() {
        TokenService.TokenGerado gerado = tokenService.gerar(usuario(1L, "alison@exemplo.com", perfil("Administrador"), null));
        Jwt token = decodificador(SEGREDO).decode(gerado.token());

        assertThat(Duration.between(token.getIssuedAt(), token.getExpiresAt())).isEqualTo(Duration.ofHours(8));
    }

    @Test
    @DisplayName("Um token assinado com outra chave é recusado (ninguém consegue falsificar um token)")
    void outraChave() {
        TokenService.TokenGerado gerado = tokenService.gerar(usuario(1L, "alison@exemplo.com", perfil("Administrador"), null));

        JwtDecoder comOutraChave = decodificador("outro-segredo-qualquer-com-mais-de-32-caracteres");

        assertThatThrownBy(() -> comOutraChave.decode(gerado.token())).isInstanceOf(JwtException.class);
    }

    // ------------------------------------------------------------------
    // Apoio
    // ------------------------------------------------------------------

    private static SecretKey chave(String segredo) {
        return new SecretKeySpec(segredo.getBytes(StandardCharsets.UTF_8), "HmacSHA256");
    }

    private static JwtDecoder decodificador(String segredo) {
        return NimbusJwtDecoder.withSecretKey(chave(segredo)).macAlgorithm(MacAlgorithm.HS256).build();
    }

    /** As entidades não têm setter de id (quem dá o id é o banco), então o teste coloca à força. */
    private static Usuario usuario(Long id, String email, PerfilAcesso perfil, Long pessoaId) {
        Pessoa pessoa = null;
        if (pessoaId != null) {
            pessoa = new Pessoa("Pessoa " + pessoaId, TipoPessoa.PESSOA);
            ReflectionTestUtils.setField(pessoa, "id", pessoaId);
        }
        Usuario usuario = new Usuario(email, "hash", perfil, pessoa);
        ReflectionTestUtils.setField(usuario, "id", id);
        return usuario;
    }

    private static PerfilAcesso perfil(String nome) {
        return new PerfilAcesso(nome, EnumSet.of(Permissao.DASHBOARD_VER));
    }
}
