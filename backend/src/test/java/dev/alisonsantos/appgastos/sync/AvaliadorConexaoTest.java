package dev.alisonsantos.appgastos.sync;

import dev.alisonsantos.appgastos.pluggy.dto.PluggyItem;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.time.Instant;
import java.time.ZoneId;
import java.time.temporal.ChronoUnit;

import static org.assertj.core.api.Assertions.assertThat;

/** Testes dos avisos sobre a conexão com os bancos. */
@DisplayName("Avisos da conexão com o banco")
class AvaliadorConexaoTest {

    private static final ZoneId BRASILIA = ZoneId.of("America/Sao_Paulo");
    private final Instant agora = Instant.parse("2026-12-14T09:30:00Z");

    @Test
    @DisplayName("Conexão em dia e autorização longe de vencer: nenhum aviso")
    void tudoCerto() {
        ConexaoBanco conexao = avaliar("UPDATED", agora.minus(5, ChronoUnit.HOURS), agora.plus(200, ChronoUnit.DAYS));

        assertThat(conexao.banco()).isEqualTo("Santander");
        assertThat(conexao.avisos()).isEmpty();
    }

    @Test
    @DisplayName("Banco recusou o acesso: pede para conectar de novo")
    void loginErro() {
        ConexaoBanco conexao = avaliar("LOGIN_ERROR", agora.minus(10, ChronoUnit.DAYS), null);

        // Só o aviso do status: o "parado há dias" seria repetitivo
        assertThat(conexao.avisos()).singleElement().asString()
                .contains("Santander").contains("Conecte de novo");
    }

    @Test
    @DisplayName("Dados parados há mais de 3 dias: avisa desde quando")
    void desatualizada() {
        ConexaoBanco conexao = avaliar("UPDATED", Instant.parse("2026-12-09T12:00:00Z"), null);

        assertThat(conexao.avisos()).singleElement().asString().contains("desde 09/12");
    }

    @Test
    @DisplayName("Autorização do Open Finance vence em 10 dias: avisa para renovar")
    void autorizacaoVencendo() {
        ConexaoBanco conexao = avaliar("UPDATED", agora, Instant.parse("2026-12-24T12:00:00Z"));

        assertThat(conexao.avisos()).singleElement().asString().contains("vence em 24/12");
    }

    @Test
    @DisplayName("Autorização já vencida: avisa que venceu")
    void autorizacaoVencida() {
        ConexaoBanco conexao = avaliar("UPDATED", agora, Instant.parse("2026-12-01T12:00:00Z"));

        assertThat(conexao.avisos()).singleElement().asString().contains("venceu em 01/12");
    }

    @Test
    @DisplayName("Sem o nome do banco, usa o id da conexão")
    void semNome() {
        PluggyItem item = new PluggyItem("abc-123", "UPDATED", null, agora, null, null);

        assertThat(AvaliadorConexao.avaliar(item, agora, BRASILIA).banco()).isEqualTo("Conexão abc-123");
    }

    private ConexaoBanco avaliar(String status, Instant atualizadoEm, Instant autorizacaoAte) {
        PluggyItem item = new PluggyItem("item-1", status, "SUCCESS", atualizadoEm, autorizacaoAte,
                new PluggyItem.Conector(208L, "Santander"));
        return AvaliadorConexao.avaliar(item, agora, BRASILIA);
    }
}
