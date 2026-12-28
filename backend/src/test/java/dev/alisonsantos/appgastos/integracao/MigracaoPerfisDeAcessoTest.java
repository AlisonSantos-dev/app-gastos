package dev.alisonsantos.appgastos.integracao;

import dev.alisonsantos.appgastos.acesso.Permissao;
import org.flywaydb.core.Flyway;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.testcontainers.postgresql.PostgreSQLContainer;

import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.EnumSet;
import java.util.HashSet;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * A migration V19 (perfis de acesso) e a V20 (remove a coluna antiga) mantêm o comportamento atual: depois dela,
 * cada usuário antigo cai no perfil equivalente e nada muda para ninguém.
 *
 * Este teste usa um Postgres PRÓPRIO (não o compartilhado dos outros testes), porque
 * precisa parar o banco na V18, criar usuários "do jeito antigo" e só então migrar.
 */
@DisplayName("Migration V19: usuários antigos viram perfis equivalentes")
class MigracaoPerfisDeAcessoTest {

    @Test
    @DisplayName("ADMIN vira Administrador (tudo) e MEMBRO vira Membro (exatamente o que via antes)")
    void usuariosAntigosCaemNoPerfilEquivalente() throws Exception {
        try (PostgreSQLContainer postgres = new PostgreSQLContainer("postgres:17-alpine")) {
            postgres.start();

            // 1. O banco como estava ANTES: migrations até a V18, com um ADMIN e dois MEMBROs
            flyway(postgres).target("18").load().migrate();
            try (Connection c = conexao(postgres); Statement s = c.createStatement()) {
                s.execute("INSERT INTO pessoa (nome) VALUES ('Pessoa Migracao Um'), ('Pessoa Migracao Dois')");
                s.execute("INSERT INTO usuario (email, senha_hash, perfil, pessoa_id) VALUES "
                        + "('admin.migracao@teste.com', 'hash', 'ADMIN', NULL), "
                        + "('membro.um@teste.com', 'hash', 'MEMBRO', (SELECT id FROM pessoa WHERE nome = 'Pessoa Migracao Um')), "
                        + "('membro.dois@teste.com', 'hash', 'MEMBRO', (SELECT id FROM pessoa WHERE nome = 'Pessoa Migracao Dois'))");
            }

            // 2. A migration nova
            flyway(postgres).load().migrate();

            // 3. Cada usuário foi para o perfil equivalente
            try (Connection c = conexao(postgres); Statement s = c.createStatement()) {
                assertThat(perfilDe(s, "admin.migracao@teste.com")).isEqualTo("Administrador");
                assertThat(perfilDe(s, "membro.um@teste.com")).isEqualTo("Membro");
                assertThat(perfilDe(s, "membro.dois@teste.com")).isEqualTo("Membro");

                // O Administrador tem TODAS as permissões do catálogo
                assertThat(permissoesDe(s, "Administrador")).isEqualTo(EnumSet.allOf(Permissao.class));

                // O Membro tem exatamente o que o membro via antes: o próprio dashboard, os meses e contestar
                assertThat(permissoesDe(s, "Membro")).isEqualTo(
                        EnumSet.of(Permissao.DASHBOARD_VER, Permissao.MEUS_MESES_VER, Permissao.MEUS_MESES_EDITAR));
                assertThat(permissoesDe(s, "Membro")).doesNotContain(Permissao.DADOS_FAMILIA_VER);

                // Só existem os dois perfis semeados
                ResultSet perfis = s.executeQuery("SELECT count(*) FROM perfil_acesso");
                perfis.next();
                assertThat(perfis.getInt(1)).isEqualTo(2);

                // Nenhum usuário ficou sem perfil (a coluna é NOT NULL e tem chave estrangeira)
                ResultSet sem = s.executeQuery("SELECT count(*) FROM usuario WHERE perfil_acesso_id IS NULL");
                sem.next();
                assertThat(sem.getInt(1)).isZero();

                // A V20 tirou a coluna antiga (usuario.perfil): só o perfil de acesso identifica o perfil
                ResultSet antiga = s.executeQuery("SELECT count(*) FROM information_schema.columns "
                        + "WHERE table_name = 'usuario' AND column_name = 'perfil'");
                antiga.next();
                assertThat(antiga.getInt(1)).isZero();

                // Usuário novo só precisa do perfil de acesso
                s.execute("INSERT INTO usuario (email, senha_hash, perfil_acesso_id) VALUES "
                        + "('depois@teste.com', 'hash', (SELECT id FROM perfil_acesso WHERE nome = 'Administrador'))");
            }
        }
    }

    private static org.flywaydb.core.api.configuration.FluentConfiguration flyway(PostgreSQLContainer postgres) {
        return Flyway.configure()
                .dataSource(postgres.getJdbcUrl(), postgres.getUsername(), postgres.getPassword())
                .locations("classpath:db/migration");
    }

    private static Connection conexao(PostgreSQLContainer postgres) throws SQLException {
        return DriverManager.getConnection(postgres.getJdbcUrl(), postgres.getUsername(), postgres.getPassword());
    }

    private static String perfilDe(Statement s, String email) throws SQLException {
        ResultSet r = s.executeQuery("SELECT p.nome FROM usuario u JOIN perfil_acesso p ON p.id = u.perfil_acesso_id "
                + "WHERE u.email = '" + email + "'");
        assertThat(r.next()).as("usuário %s", email).isTrue();
        return r.getString(1);
    }

    private static Set<Permissao> permissoesDe(Statement s, String perfil) throws SQLException {
        ResultSet r = s.executeQuery("SELECT pp.permissao FROM perfil_permissao pp JOIN perfil_acesso p ON p.id = pp.perfil_id "
                + "WHERE p.nome = '" + perfil + "'");
        Set<Permissao> permissoes = new HashSet<>();
        while (r.next()) {
            permissoes.add(Permissao.valueOf(r.getString(1)));
        }
        return permissoes;
    }
}
