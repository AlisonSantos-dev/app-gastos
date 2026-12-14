package dev.alisonsantos.appgastos.sync;

import dev.alisonsantos.appgastos.conta.Conta;
import dev.alisonsantos.appgastos.conta.TipoConta;
import dev.alisonsantos.appgastos.fatura.Fatura;
import dev.alisonsantos.appgastos.pluggy.dto.PluggyCreditData;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.time.LocalDate;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

/** Em qual fatura aberta cai a compra que o banco ainda não fechou. */
@DisplayName("Fatura aberta prevista")
class PrevisaoFaturaTest {

    /** "Hoje" nos testes: depois de todas as compras dos cenários (que já aconteceram) */
    private static final LocalDate HOJE = LocalDate.of(2027, 1, 10);

    private final Conta conta = new Conta("Santander", "Cartão Santander", TipoConta.CARTAO_CREDITO);

    /** Fecha 30/12, vence 09/01/2027 (a fatura de janeiro) */
    private final Fatura janeiro = aberta(LocalDate.of(2026, 12, 30), LocalDate.of(2027, 1, 9));

    @Test
    @DisplayName("Compra de dezembro (antes do fechamento) cai na fatura de janeiro")
    void compraDeDezembroVaiParaJaneiro() {
        PrevisaoFatura.Escolha escolha = PrevisaoFatura.escolher(LocalDate.of(2026, 12, 14), List.of(janeiro), HOJE);

        assertThat(escolha).isEqualTo(new PrevisaoFatura.Escolha.Esta(janeiro));
    }

    @Test
    @DisplayName("Compra no dia do fechamento ainda entra nessa fatura")
    void noDiaDoFechamento() {
        assertThat(PrevisaoFatura.escolher(LocalDate.of(2026, 12, 30), List.of(janeiro), HOJE))
                .isEqualTo(new PrevisaoFatura.Escolha.Esta(janeiro));
    }

    @Test
    @DisplayName("Compra depois do fechamento precisa da fatura seguinte (fevereiro)")
    void depoisDoFechamento() {
        assertThat(PrevisaoFatura.escolher(LocalDate.of(2026, 12, 31), List.of(janeiro), HOJE))
                .isInstanceOf(PrevisaoFatura.Escolha.PrecisaDaSeguinte.class);

        Fatura fevereiro = PrevisaoFatura.seguinte(janeiro);
        assertThat(fevereiro.getDataVencimento()).isEqualTo(LocalDate.of(2027, 2, 9));
        assertThat(fevereiro.getDataFechamento()).isEqualTo(LocalDate.of(2027, 1, 30));
        assertThat(fevereiro.isAberta()).isTrue();
    }

    @Test
    @DisplayName("Com janeiro e fevereiro abertas, cada compra vai para a sua")
    void duasAbertas() {
        Fatura fevereiro = PrevisaoFatura.seguinte(janeiro);

        assertThat(PrevisaoFatura.escolher(LocalDate.of(2026, 12, 20), List.of(janeiro, fevereiro), HOJE))
                .isEqualTo(new PrevisaoFatura.Escolha.Esta(janeiro));
        assertThat(PrevisaoFatura.escolher(LocalDate.of(2027, 1, 5), List.of(janeiro, fevereiro), HOJE))
                .isEqualTo(new PrevisaoFatura.Escolha.Esta(fevereiro));
    }

    @Test
    @DisplayName("Lançamento antigo sem fatura no banco não infla a fatura aberta")
    void lancamentoAntigo() {
        assertThat(PrevisaoFatura.escolher(LocalDate.of(2025, 6, 10), List.of(janeiro), HOJE))
                .isInstanceOf(PrevisaoFatura.Escolha.Nenhuma.class);
    }

    @Test
    @DisplayName("Sem fatura aberta (a Pluggy não informou as datas): fica sem fatura, como antes")
    void semAberta() {
        assertThat(PrevisaoFatura.escolher(LocalDate.of(2026, 12, 14), List.of(), HOJE))
                .isInstanceOf(PrevisaoFatura.Escolha.Nenhuma.class);
    }

    @Test
    @DisplayName("As datas do cartão na Pluggy: só a data, ou data com hora")
    void datasDaPluggy() {
        PluggyCreditData soData = new PluggyCreditData("2026-12-30", "2027-01-09");
        PluggyCreditData comHora = new PluggyCreditData("2026-12-30T00:00:00.000Z", "2027-01-09T03:00:00.000Z");
        PluggyCreditData vazio = new PluggyCreditData(null, "lixo");

        assertThat(soData.fechamento()).isEqualTo(LocalDate.of(2026, 12, 30));
        assertThat(comHora.vencimento()).isEqualTo(LocalDate.of(2027, 1, 9));
        assertThat(vazio.fechamento()).isNull();
        assertThat(vazio.vencimento()).isNull();
    }

    @Test
    @DisplayName("Parcela futura (o Nubank manda as dos próximos meses) não entra na fatura de agora")
    void parcelaFutura() {
        assertThat(PrevisaoFatura.escolher(LocalDate.of(2027, 10, 2), List.of(janeiro), HOJE))
                .isInstanceOf(PrevisaoFatura.Escolha.Nenhuma.class);
    }

    // ------------------------------------------------------------------
    // As datas da fatura aberta de agora
    // ------------------------------------------------------------------

    @Test
    @DisplayName("Plano B: sem as datas da Pluggy, a aberta é a seguinte à última fechada")
    void planoBSemDatasDaPluggy() {
        Fatura dezembro = fechada(LocalDate.of(2026, 12, 2), LocalDate.of(2026, 12, 9));

        assertThat(PrevisaoFatura.faturaAbertaAtual(null, dezembro)).contains(
                new PrevisaoFatura.Datas(LocalDate.of(2027, 1, 2), LocalDate.of(2027, 1, 9)));
    }

    @Test
    @DisplayName("Plano B: a Pluggy mandou as datas da fatura que JÁ fechou (atrasadas)")
    void planoBDatasAtrasadas() {
        Fatura dezembro = fechada(LocalDate.of(2026, 12, 2), LocalDate.of(2026, 12, 9));
        PluggyCreditData atrasada = new PluggyCreditData("2026-12-02", "2026-12-09");

        assertThat(PrevisaoFatura.faturaAbertaAtual(atrasada, dezembro)).contains(
                new PrevisaoFatura.Datas(LocalDate.of(2027, 1, 2), LocalDate.of(2027, 1, 9)));
    }

    @Test
    @DisplayName("Com as datas certas da Pluggy, valem as da Pluggy")
    void datasDaPluggyValem() {
        Fatura dezembro = fechada(LocalDate.of(2026, 12, 2), LocalDate.of(2026, 12, 9));
        PluggyCreditData atual = new PluggyCreditData("2027-01-04", "2027-01-11");

        assertThat(PrevisaoFatura.faturaAbertaAtual(atual, dezembro)).contains(
                new PrevisaoFatura.Datas(LocalDate.of(2027, 1, 4), LocalDate.of(2027, 1, 11)));
    }

    @Test
    @DisplayName("Sem datas da Pluggy e sem nenhuma fatura fechada: não dá para prever")
    void semNada() {
        assertThat(PrevisaoFatura.faturaAbertaAtual(null, null)).isEmpty();
    }

    private Fatura fechada(LocalDate fechamento, LocalDate vencimento) {
        Fatura f = aberta(fechamento, vencimento);
        f.setPluggyBillId("bill-" + vencimento);
        return f;
    }

    private Fatura aberta(LocalDate fechamento, LocalDate vencimento) {
        Fatura f = new Fatura(conta, vencimento);
        f.setDataFechamento(fechamento);
        return f;
    }
}
