package dev.alisonsantos.appgastos.sync;

import dev.alisonsantos.appgastos.fatura.Fatura;
import dev.alisonsantos.appgastos.pluggy.dto.PluggyCreditData;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

/**
 * Em qual fatura ABERTA cai um lançamento do cartão que o banco ainda não
 * colocou numa fatura fechada.
 *
 * A regra é a do próprio cartão: a compra entra na primeira fatura que
 * fecha no dia dela ou depois. Exemplo (fecha dia 30, vence dia 9):
 *   compra em 10/12  → fatura que fecha 30/12 e vence 09/01 (janeiro)
 *   compra em 31/12  → fatura seguinte, que fecha 30/01 e vence 09/02
 *
 * E quais são as datas da fatura aberta de agora (faturaAbertaAtual).
 *
 * Classe "pura" (sem banco): recebe as faturas e as datas, e responde.
 */
public final class PrevisaoFatura {

    /** Um ciclo tem ~30 dias; o que for mais antigo que isso não é da fatura aberta. */
    static final int CICLO_MAXIMO_DIAS = 40;

    /**
     * Lançamento com data mais de X dias no futuro é uma PARCELA FUTURA (o
     * Nubank manda as parcelas dos próximos meses). Ela não é da fatura de
     * agora: fica sem fatura até a fatura dela fechar.
     */
    static final int FOLGA_FUTURO_DIAS = 5;

    /** As datas de uma fatura: quando fecha e quando vence. */
    public record Datas(LocalDate fechamento, LocalDate vencimento) {
    }

    /**
     * As datas da fatura ABERTA de agora.
     *
     * 1º a Pluggy: o cartão informa quando a fatura aberta fecha e vence.
     *    Mas às vezes (ex.: conexões pelo Meu Pluggy) essas datas não vêm, ou
     *    vêm atrasadas (ainda são as da fatura que já fechou).
     * 2º o plano B: a fatura seguinte à última fechada, 1 mês depois
     *    (fechou 02/12 e venceu 09/12 → a aberta fecha 02/01 e vence 09/01).
     *
     * @param credito      as datas que a Pluggy mandou (pode ser null)
     * @param ultimaFechada a última fatura fechada do cartão (pode ser null)
     */
    public static Optional<Datas> faturaAbertaAtual(PluggyCreditData credito, Fatura ultimaFechada) {
        LocalDate vencimentoPluggy = credito == null ? null : credito.vencimento();
        LocalDate vencimentoFechada = ultimaFechada == null ? null : ultimaFechada.getDataVencimento();

        // As datas da Pluggy valem se são de uma fatura DEPOIS da última fechada
        boolean pluggyAtual = vencimentoPluggy != null
                && (vencimentoFechada == null || vencimentoPluggy.isAfter(vencimentoFechada.plusDays(7)));
        if (pluggyAtual) {
            return Optional.of(new Datas(credito.fechamento(), vencimentoPluggy));
        }
        if (vencimentoFechada != null && ultimaFechada.getDataFechamento() != null) {
            return Optional.of(new Datas(ultimaFechada.getDataFechamento().plusMonths(1),
                    vencimentoFechada.plusMonths(1)));
        }
        return Optional.empty();
    }

    /** O resultado: a fatura escolhida, ou "precisa prever a seguinte", ou "nenhuma". */
    public sealed interface Escolha {
        record Esta(Fatura fatura) implements Escolha {
        }

        /** O lançamento é depois do fechamento da última aberta: falta prever a seguinte. */
        record PrecisaDaSeguinte() implements Escolha {
        }

        /** Sem fatura aberta, ou lançamento antigo demais: fica sem fatura. */
        record Nenhuma() implements Escolha {
        }
    }

    private PrevisaoFatura() {
    }

    /**
     * @param dataDoLancamento a data do lançamento (numa parcela, a deste ciclo)
     * @param abertas          as faturas abertas da conta, da que vence primeiro para a última
     * @param hoje             a data de hoje (parcela com data no futuro não é desta fatura)
     */
    public static Escolha escolher(LocalDate dataDoLancamento, List<Fatura> abertas, LocalDate hoje) {
        if (abertas.isEmpty() || dataDoLancamento == null) {
            return new Escolha.Nenhuma();
        }
        if (dataDoLancamento.isAfter(hoje.plusDays(FOLGA_FUTURO_DIAS))) {
            return new Escolha.Nenhuma();
        }
        // Lançamento antigo sem fatura no banco (ex.: histórico de anos atrás) não é
        // deste ciclo: não pode inflar a fatura aberta. Fica sem fatura, como antes.
        Fatura primeira = abertas.get(0);
        if (primeira.getDataFechamento() != null
                && dataDoLancamento.isBefore(primeira.getDataFechamento().minusDays(CICLO_MAXIMO_DIAS))) {
            return new Escolha.Nenhuma();
        }
        Optional<Fatura> fatura = abertas.stream()
                .filter(f -> f.getDataFechamento() == null || !dataDoLancamento.isAfter(f.getDataFechamento()))
                .findFirst();
        return fatura.<Escolha>map(Escolha.Esta::new).orElseGet(Escolha.PrecisaDaSeguinte::new);
    }

    /** A fatura do mês seguinte à última aberta: fecha e vence 1 mês depois. */
    public static Fatura seguinte(Fatura ultima) {
        Fatura seguinte = new Fatura(ultima.getConta(), ultima.getDataVencimento().plusMonths(1));
        seguinte.setDataFechamento(ultima.getDataFechamento() == null ? null : ultima.getDataFechamento().plusMonths(1));
        return seguinte;
    }
}
