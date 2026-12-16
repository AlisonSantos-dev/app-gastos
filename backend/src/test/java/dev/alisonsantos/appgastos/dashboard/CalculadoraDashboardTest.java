package dev.alisonsantos.appgastos.dashboard;

import dev.alisonsantos.appgastos.dashboard.DashboardResponse.CompraParcelada;
import dev.alisonsantos.appgastos.dashboard.DashboardResponse.ValorMes;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.YearMonth;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * As contas do dashboard, com um janeiro parecido com o real: o Alison, a
 * Gabriella, compras à vista, uma divisão e compras parceladas.
 */
@DisplayName("Dashboard: as contas")
class CalculadoraDashboardTest {

    private static final YearMonth DEZEMBRO = YearMonth.of(2026, 12);
    private static final YearMonth JANEIRO = YearMonth.of(2027, 1);

    private static final long ALISON = 1L;
    private static final long GABI = 2L;

    private final CalculadoraDashboard calculadora = new CalculadoraDashboard();

    // ------------------------------------------------------------------
    // O mês
    // ------------------------------------------------------------------

    @Test
    @DisplayName("Total do mês e do mês anterior, só com as compras daquele mês da fatura")
    void totais() {
        List<ParteGasto> partes = List.of(
                avista(JANEIRO, ALISON, "Mercado", "200.00"),
                avista(JANEIRO, GABI, "Restaurante", "50.00"),
                avista(DEZEMBRO, ALISON, "Mercado", "120.00"));

        DashboardResponse r = calculadora.calcular(partes, JANEIRO, null);

        assertThat(r.total()).isEqualByComparingTo("250.00");
        assertThat(r.totalMesAnterior()).isEqualByComparingTo("120.00");
    }

    @Test
    @DisplayName("Fatura aberta: o aviso vai na resposta (o total é \"até agora\")")
    void faturaAberta() {
        List<ParteGasto> partes = List.of(avista(JANEIRO, ALISON, "Mercado", "200.00"));

        assertThat(calculadora.calcular(partes, JANEIRO, null, true).faturaAberta()).isTrue();
        assertThat(calculadora.calcular(partes, JANEIRO, null).faturaAberta()).isFalse();
    }

    @Test
    @DisplayName("Categorias do maior para o menor, comparando com o mês anterior; sem categoria vira \"Sem categoria\"")
    void categorias() {
        List<ParteGasto> partes = List.of(
                avista(JANEIRO, ALISON, "Mercado", "200.00"),
                avista(JANEIRO, ALISON, "Mercado", "100.00"),
                avista(JANEIRO, GABI, "Restaurante", "80.00"),
                avista(JANEIRO, GABI, null, "10.00"),
                avista(DEZEMBRO, ALISON, "Mercado", "250.00"));

        DashboardResponse r = calculadora.calcular(partes, JANEIRO, null);

        assertThat(r.categorias()).extracting(DashboardResponse.ValorCategoria::categoria)
                .containsExactly("Mercado", "Restaurante", "Sem categoria");
        assertThat(r.categorias().getFirst()).satisfies(c -> {
            assertThat(c.total()).isEqualByComparingTo("300.00");
            assertThat(c.totalMesAnterior()).isEqualByComparingTo("250.00");
            assertThat(c.quantidade()).isEqualTo(2);
        });
    }

    @Test
    @DisplayName("Por pessoa: a compra dividida soma a parte de cada um; sem dono aparece como \"Sem dono\"")
    void porPessoa() {
        List<ParteGasto> partes = List.of(
                avista(JANEIRO, ALISON, "Mercado", "200.00"),
                // Uma compra de 90,00 dividida em 3 partes
                avista(JANEIRO, ALISON, "Streaming", "30.00"),
                avista(JANEIRO, GABI, "Streaming", "30.00"),
                avista(JANEIRO, 3L, "Streaming", "30.00"),
                avista(JANEIRO, null, "Outros", "15.00"));

        DashboardResponse r = calculadora.calcular(partes, JANEIRO, null);

        assertThat(r.porPessoa()).extracting(DashboardResponse.ValorPessoa::nome)
                .containsExactly("Pessoa 1", "Pessoa 2", "Pessoa 3", "Sem dono");
        assertThat(r.porPessoa().getFirst().total()).isEqualByComparingTo("230.00");
        assertThat(r.total()).isEqualByComparingTo("305.00");
    }

    @Test
    @DisplayName("Por cartão: agrupa pela conta e pelo final do cartão")
    void porCartao() {
        List<ParteGasto> partes = List.of(
                parte(JANEIRO, ALISON, "Mercado", "100.00", 10L, "1603", null, null, null),
                parte(JANEIRO, GABI, "Mercado", "40.00", 10L, "9096", null, null, null),
                parte(JANEIRO, ALISON, "Mercado", "60.00", 10L, "1603", null, null, null),
                parte(JANEIRO, ALISON, "Uber", "25.00", 20L, "7777", null, null, null));

        DashboardResponse r = calculadora.calcular(partes, JANEIRO, null);

        assertThat(r.porCartao()).extracting(DashboardResponse.ValorCartao::cartao)
                .containsExactly("1603", "9096", "7777");
        assertThat(r.porCartao().getFirst().total()).isEqualByComparingTo("160.00");
    }

    @Test
    @DisplayName("Filtro por pessoa: só a parte dela, em todos os números")
    void filtroPorPessoa() {
        List<ParteGasto> partes = List.of(
                avista(JANEIRO, ALISON, "Mercado", "200.00"),
                avista(JANEIRO, GABI, "Streaming", "30.00"),
                avista(DEZEMBRO, GABI, "Streaming", "30.00"),
                parcela(JANEIRO, GABI, "Notebook", "100.00", 2, 3));

        DashboardResponse r = calculadora.calcular(partes, JANEIRO, GABI);

        assertThat(r.pessoaId()).isEqualTo(GABI);
        assertThat(r.total()).isEqualByComparingTo("130.00");
        assertThat(r.totalMesAnterior()).isEqualByComparingTo("30.00");
        assertThat(r.porPessoa()).singleElement().satisfies(p -> assertThat(p.pessoaId()).isEqualTo(GABI));
        assertThat(r.totalComprometido()).isEqualByComparingTo("100.00");
    }

    // ------------------------------------------------------------------
    // A linha do tempo
    // ------------------------------------------------------------------

    @Test
    @DisplayName("Evolução: os 12 meses até o escolhido, com zero nos meses sem compra")
    void evolucao() {
        List<ParteGasto> partes = List.of(
                avista(JANEIRO, ALISON, "Mercado", "200.00"),
                avista(DEZEMBRO, ALISON, "Mercado", "120.00"),
                avista(JANEIRO.minusMonths(12), ALISON, "Mercado", "999.00")); // fora da janela

        List<ValorMes> evolucao = calculadora.calcular(partes, JANEIRO, null).evolucao();

        assertThat(evolucao).hasSize(12);
        assertThat(evolucao.getFirst().competencia()).isEqualTo(YearMonth.of(2026, 2));
        assertThat(evolucao.getLast().competencia()).isEqualTo(JANEIRO);
        assertThat(evolucao.getLast().total()).isEqualByComparingTo("200.00");
        assertThat(evolucao.get(10).total()).isEqualByComparingTo("120.00");
        assertThat(evolucao.getFirst().total()).isEqualByComparingTo("0");
    }

    // ------------------------------------------------------------------
    // As parcelas
    // ------------------------------------------------------------------

    @Test
    @DisplayName("Parcela 3/10 em janeiro: as 7 que faltam caem de fevereiro a agosto")
    void projetaAsParcelas() {
        List<ParteGasto> partes = List.of(
                parcela(DEZEMBRO, ALISON, "Geladeira", "250.00", 2, 10),
                parcela(JANEIRO, ALISON, "Geladeira", "250.00", 3, 10));

        DashboardResponse r = calculadora.calcular(partes, JANEIRO, null);

        assertThat(r.comprometido()).hasSize(12);
        assertThat(r.comprometido().getFirst()).isEqualTo(new ValorMes(YearMonth.of(2027, 2), new BigDecimal("250.00")));
        assertThat(valorEm(r, YearMonth.of(2027, 8))).isEqualByComparingTo("250.00");
        assertThat(valorEm(r, YearMonth.of(2027, 9))).isEqualByComparingTo("0");
        assertThat(r.totalComprometido()).isEqualByComparingTo("1750.00");

        assertThat(r.parceladas()).singleElement().satisfies(c -> {
            assertThat(c.descricao()).isEqualTo("Geladeira");
            assertThat(c.parcelaAtual()).isEqualTo(3);
            assertThat(c.parcelaTotal()).isEqualTo(10);
            assertThat(c.parcelasRestantes()).isEqualTo(7);
            assertThat(c.valorParcela()).isEqualByComparingTo("250.00");
            assertThat(c.restante()).isEqualByComparingTo("1750.00");
            assertThat(c.termina()).isEqualTo(YearMonth.of(2027, 8));
        });
    }

    @Test
    @DisplayName("Parcela que o banco já mandou na fatura seguinte não é contada duas vezes")
    void parcelaJaLancadaNaoDuplica() {
        List<ParteGasto> partes = List.of(
                parcela(JANEIRO, ALISON, "Celular", "100.00", 3, 5),
                parcela(JANEIRO.plusMonths(1), ALISON, "Celular", "100.00", 4, 5), // já na fatura aberta
                avista(JANEIRO.plusMonths(1), ALISON, "Mercado", "80.00"));        // compra à vista já lançada

        DashboardResponse r = calculadora.calcular(partes, JANEIRO, null);

        assertThat(valorEm(r, YearMonth.of(2027, 2))).isEqualByComparingTo("180.00");
        assertThat(valorEm(r, YearMonth.of(2027, 3))).isEqualByComparingTo("100.00");
        assertThat(valorEm(r, YearMonth.of(2027, 4))).isEqualByComparingTo("0");
        assertThat(r.parceladas()).singleElement().satisfies(c -> {
            assertThat(c.parcelaAtual()).isEqualTo(3);
            assertThat(c.restante()).isEqualByComparingTo("200.00");
            assertThat(c.termina()).isEqualTo(YearMonth.of(2027, 3));
        });
    }

    @Test
    @DisplayName("Duas parcelas na mesma fatura (o banco atrasou uma): a conta segue da maior")
    void duasParcelasNaMesmaFatura() {
        List<ParteGasto> partes = List.of(
                parcela(JANEIRO, ALISON, "Sofá", "300.00", 3, 6),
                parcela(JANEIRO, ALISON, "Sofá", "300.00", 4, 6));

        DashboardResponse r = calculadora.calcular(partes, JANEIRO, null);

        assertThat(r.totalComprometido()).isEqualByComparingTo("600.00");
        assertThat(r.parceladas()).singleElement().satisfies(c -> {
            assertThat(c.parcelaAtual()).isEqualTo(4);
            assertThat(c.termina()).isEqualTo(YearMonth.of(2027, 3));
        });
    }

    @Test
    @DisplayName("Compra dividida e parcelada: cada um vê a própria parte das parcelas que faltam")
    void parceladaDividida() {
        List<ParteGasto> partes = List.of(
                parcela(JANEIRO, ALISON, "TV", "150.00", 1, 4),
                parcela(JANEIRO, GABI, "TV", "150.00", 1, 4));

        DashboardResponse todos = calculadora.calcular(partes, JANEIRO, null);
        DashboardResponse gabi = calculadora.calcular(partes, JANEIRO, GABI);

        assertThat(todos.totalComprometido()).isEqualByComparingTo("900.00");
        assertThat(todos.parceladas()).singleElement().satisfies(c -> {
            assertThat(c.valorParcela()).isEqualByComparingTo("300.00");
            assertThat(c.pessoas()).isEqualTo("Pessoa 1, Pessoa 2");
        });
        assertThat(gabi.totalComprometido()).isEqualByComparingTo("450.00");
        assertThat(gabi.parceladas().getFirst().valorParcela()).isEqualByComparingTo("150.00");
    }

    @Test
    @DisplayName("Parcelada que já terminou não aparece; à vista nunca é parcelada")
    void terminadaNaoAparece() {
        List<ParteGasto> partes = List.of(
                parcela(DEZEMBRO, ALISON, "Fone", "50.00", 3, 3),
                parcela(JANEIRO, ALISON, "Tênis", "100.00", 1, 1),
                avista(JANEIRO, ALISON, "Mercado", "80.00"));

        DashboardResponse r = calculadora.calcular(partes, JANEIRO, null);

        assertThat(r.parceladas()).isEmpty();
        assertThat(r.totalComprometido()).isEqualByComparingTo("0");
    }

    @Test
    @DisplayName("Olhando um mês do passado: a parcela atual é a daquele mês")
    void mesDoPassado() {
        List<ParteGasto> partes = List.of(parcela(JANEIRO, ALISON, "Bicicleta", "120.00", 5, 6));

        DashboardResponse r = calculadora.calcular(partes, YearMonth.of(2026, 11), null);

        assertThat(r.parceladas()).singleElement().satisfies(c -> {
            assertThat(c.parcelaAtual()).isEqualTo(3);
            assertThat(c.parcelasRestantes()).isEqualTo(3);
            // Dezembro (já passou, mas não está nos dados) não entra; janeiro (lançada) e fevereiro (projetada) sim
            assertThat(c.restante()).isEqualByComparingTo("240.00");
        });
    }

    // ------------------------------------------------------------------
    // Apoio
    // ------------------------------------------------------------------

    private static BigDecimal valorEm(DashboardResponse r, YearMonth mes) {
        return r.comprometido().stream().filter(v -> v.competencia().equals(mes))
                .map(ValorMes::total).findFirst().orElseThrow();
    }

    private static ParteGasto avista(YearMonth mes, Long pessoaId, String categoria, String valor) {
        return parte(mes, pessoaId, categoria, valor, 10L, "1603", null, null, null);
    }

    private static ParteGasto parcela(YearMonth mes, Long pessoaId, String descricao, String valor, int numero, int total) {
        ParteGasto base = parte(mes, pessoaId, "Casa", valor, 10L, "1603", numero, total, "10|" + total + "|" + descricao);
        return new ParteGasto(base.competencia(), base.pessoaId(), base.pessoaNome(), base.pessoaCor(), base.categoria(),
                base.contaId(), base.conta(), base.cartao(), descricao, base.valor(), numero, total, base.chaveCompra());
    }

    private static ParteGasto parte(YearMonth mes, Long pessoaId, String categoria, String valor, Long contaId,
                                    String cartao, Integer numero, Integer total, String chave) {
        return new ParteGasto(mes, pessoaId, pessoaId == null ? null : "Pessoa " + pessoaId, null, categoria,
                contaId, "Conta " + contaId, cartao, categoria, new BigDecimal(valor), numero, total, chave);
    }
}
