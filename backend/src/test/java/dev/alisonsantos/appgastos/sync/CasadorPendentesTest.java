package dev.alisonsantos.appgastos.sync;

import dev.alisonsantos.appgastos.conta.Conta;
import dev.alisonsantos.appgastos.conta.TipoConta;
import dev.alisonsantos.appgastos.transacao.StatusTransacao;
import dev.alisonsantos.appgastos.transacao.TipoMovimento;
import dev.alisonsantos.appgastos.transacao.Transacao;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Testes do "casamento" entre a compra PENDENTE que sumiu e a CONFIRMADA
 * que chegou com outro id.
 */
@DisplayName("Pendente que virou confirmada")
class CasadorPendentesTest {

    private final Conta conta = new Conta("Nubank", "Cartão Nubank", TipoConta.CARTAO_CREDITO);
    private final Instant dia10 = Instant.parse("2026-12-10T15:00:00Z");

    @Test
    @DisplayName("Mesmo valor, mesma descrição, 2 dias depois: é a mesma compra")
    void casaMesmoValor() {
        Transacao pendente = transacao("p1", "Padaria Pao Quente", "35.90", dia10, StatusTransacao.PENDENTE);
        Transacao confirmada = transacao("c1", "PADARIA PAO QUENTE LTDA", "35.90", dia10.plus(2, ChronoUnit.DAYS),
                StatusTransacao.CONFIRMADA);

        List<CasadorPendentes.Par> pares = CasadorPendentes.casar(List.of(pendente), List.of(confirmada));

        assertThat(pares).singleElement().satisfies(par -> {
            assertThat(par.pendente()).isSameAs(pendente);
            assertThat(par.confirmada()).isSameAs(confirmada);
        });
    }

    @Test
    @DisplayName("Posto de gasolina: valor 5% diferente, mas a descrição é a mesma")
    void casaValorProximoComMesmaDescricao() {
        Transacao pendente = transacao("p1", "Posto Ipiranga", "200.00", dia10, StatusTransacao.PENDENTE);
        Transacao confirmada = transacao("c1", "POSTO IPIRANGA", "210.00", dia10.plus(1, ChronoUnit.DAYS),
                StatusTransacao.CONFIRMADA);

        assertThat(CasadorPendentes.casar(List.of(pendente), List.of(confirmada))).hasSize(1);
    }

    @Test
    @DisplayName("Valor diferente e descrição diferente: não é a mesma compra")
    void naoCasaValorEDescricaoDiferentes() {
        Transacao pendente = transacao("p1", "Posto Ipiranga", "200.00", dia10, StatusTransacao.PENDENTE);
        Transacao confirmada = transacao("c1", "Mercado Livre", "210.00", dia10, StatusTransacao.CONFIRMADA);

        assertThat(CasadorPendentes.casar(List.of(pendente), List.of(confirmada))).isEmpty();
    }

    @Test
    @DisplayName("Mais de 5 dias de diferença: não é a mesma compra")
    void naoCasaDataLonge() {
        Transacao pendente = transacao("p1", "Uber", "25.00", dia10, StatusTransacao.PENDENTE);
        Transacao confirmada = transacao("c1", "Uber", "25.00", dia10.plus(8, ChronoUnit.DAYS),
                StatusTransacao.CONFIRMADA);

        assertThat(CasadorPendentes.casar(List.of(pendente), List.of(confirmada))).isEmpty();
    }

    @Test
    @DisplayName("Só casa com CONFIRMADA (outra pendente nova não serve)")
    void ignoraOutraPendente() {
        Transacao pendente = transacao("p1", "Uber", "25.00", dia10, StatusTransacao.PENDENTE);
        Transacao outraPendente = transacao("p2", "Uber", "25.00", dia10, StatusTransacao.PENDENTE);

        assertThat(CasadorPendentes.casar(List.of(pendente), List.of(outraPendente))).isEmpty();
    }

    @Test
    @DisplayName("Duas corridas de Uber iguais: cada pendente fica com uma confirmada, a mais próxima")
    void cadaConfirmadaUmaVezSo() {
        Transacao manha = transacao("p1", "Uber", "25.00", dia10, StatusTransacao.PENDENTE);
        Transacao noite = transacao("p2", "Uber", "25.00", dia10.plus(10, ChronoUnit.HOURS), StatusTransacao.PENDENTE);
        Transacao confirmadaManha = transacao("c1", "Uber", "25.00", dia10.plus(1, ChronoUnit.HOURS),
                StatusTransacao.CONFIRMADA);
        Transacao confirmadaNoite = transacao("c2", "Uber", "25.00", dia10.plus(11, ChronoUnit.HOURS),
                StatusTransacao.CONFIRMADA);

        List<CasadorPendentes.Par> pares = CasadorPendentes.casar(
                List.of(noite, manha), List.of(confirmadaNoite, confirmadaManha));

        assertThat(pares).hasSize(2);
        assertThat(pares).anySatisfy(par -> {
            assertThat(par.pendente()).isSameAs(manha);
            assertThat(par.confirmada()).isSameAs(confirmadaManha);
        });
        assertThat(pares).anySatisfy(par -> {
            assertThat(par.pendente()).isSameAs(noite);
            assertThat(par.confirmada()).isSameAs(confirmadaNoite);
        });
    }

    @Test
    @DisplayName("A base da descrição ignora parcela, acentos e espaços")
    void baseDaDescricao() {
        assertThat(CasadorPendentes.baseDaDescricao("Café  Lima 1/3")).isEqualTo("CAFELIMA");
        assertThat(CasadorPendentes.baseDaDescricao("CAFE LIMA LTDA")).isEqualTo("CAFELIMA");
        assertThat(CasadorPendentes.baseDaDescricao(null)).isEmpty();
    }

    private Transacao transacao(String id, String descricao, String valor, Instant data, StatusTransacao status) {
        return new Transacao(id, conta, data, new BigDecimal(valor), descricao, TipoMovimento.DEBITO, status);
    }
}
