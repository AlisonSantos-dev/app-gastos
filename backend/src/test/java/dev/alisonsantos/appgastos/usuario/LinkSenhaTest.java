package dev.alisonsantos.appgastos.usuario;

import dev.alisonsantos.appgastos.acesso.PerfilAcesso;
import dev.alisonsantos.appgastos.acesso.Permissao;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.time.Duration;
import java.time.Instant;
import java.util.EnumSet;

import static org.assertj.core.api.Assertions.assertThat;

@DisplayName("Link de senha: validade")
class LinkSenhaTest {

    private final Instant agora = Instant.parse("2026-12-14T18:00:00Z");
    private final Usuario usuario = new Usuario("gabi@teste.com", "hash",
            new PerfilAcesso("Administrador", EnumSet.allOf(Permissao.class)), null);

    @Test
    @DisplayName("Convite vale 3 dias; redefinição vale 1 hora")
    void prazos() {
        assertThat(new LinkSenha(usuario, TipoLinkSenha.CONVITE, "h1", agora).getExpiraEm())
                .isEqualTo(agora.plus(Duration.ofDays(3)));
        assertThat(new LinkSenha(usuario, TipoLinkSenha.REDEFINICAO, "h2", agora).getExpiraEm())
                .isEqualTo(agora.plus(Duration.ofHours(1)));
    }

    @Test
    @DisplayName("Depois do prazo, o link não vale mais")
    void vencido() {
        LinkSenha link = new LinkSenha(usuario, TipoLinkSenha.REDEFINICAO, "h", agora);

        assertThat(link.valido(agora.plus(Duration.ofMinutes(59)))).isTrue();
        assertThat(link.valido(agora.plus(Duration.ofMinutes(61)))).isFalse();
    }

    @Test
    @DisplayName("Usado uma vez, o link não vale mais")
    void usado() {
        LinkSenha link = new LinkSenha(usuario, TipoLinkSenha.CONVITE, "h", agora);
        link.marcarUsado(agora.plusSeconds(10));

        assertThat(link.valido(agora.plusSeconds(20))).isFalse();
    }
}
