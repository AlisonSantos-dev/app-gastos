package dev.alisonsantos.appgastos.dashboard;

import dev.alisonsantos.appgastos.dashboard.DashboardResponse.CompraParcelada;
import dev.alisonsantos.appgastos.dashboard.DashboardResponse.ValorCartao;
import dev.alisonsantos.appgastos.dashboard.DashboardResponse.ValorCategoria;
import dev.alisonsantos.appgastos.dashboard.DashboardResponse.ValorMes;
import dev.alisonsantos.appgastos.dashboard.DashboardResponse.ValorPessoa;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.time.YearMonth;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.TreeMap;
import java.util.function.Function;
import java.util.stream.Collectors;

/**
 * Faz as contas do dashboard a partir das partes (ParteGasto).
 *
 * Não acessa banco: recebe as partes prontas (do admin, ao vivo; do
 * membro, dos meses publicados) e devolve os números. Por isso é fácil
 * de testar, como a CalculadoraFechamento.
 */
@Component
public class CalculadoraDashboard {

    static final String SEM_CATEGORIA = "Sem categoria";
    static final String SEM_DONO = "Sem dono";
    static final int MESES = 12;

    /**
     * @param partes      todas as partes disponíveis (de vários meses)
     * @param referencia  o mês escolhido na tela
     * @param pessoaId    só a parte desta pessoa (null = todo mundo)
     */
    public DashboardResponse calcular(List<ParteGasto> partes, YearMonth referencia, Long pessoaId) {
        return calcular(partes, referencia, pessoaId, false);
    }

    /** @param faturaAberta alguma fatura do mês ainda está recebendo compras */
    public DashboardResponse calcular(List<ParteGasto> partes, YearMonth referencia, Long pessoaId,
                                      boolean faturaAberta) {
        List<ParteGasto> consideradas = pessoaId == null ? partes
                : partes.stream().filter(p -> pessoaId.equals(p.pessoaId())).toList();

        List<ParteGasto> doMes = doMes(consideradas, referencia);
        List<ParteGasto> doAnterior = doMes(consideradas, referencia.minusMonths(1));

        Map<YearMonth, BigDecimal> comprometido = comprometido(consideradas, referencia);
        BigDecimal totalComprometido = somar(comprometido.values());

        return new DashboardResponse(
                referencia,
                pessoaId,
                faturaAberta,
                somarPartes(doMes),
                somarPartes(doAnterior),
                categorias(doMes, doAnterior),
                evolucao(consideradas, referencia),
                porPessoa(doMes),
                porCartao(doMes),
                comprometido.entrySet().stream().map(e -> new ValorMes(e.getKey(), e.getValue())).toList(),
                totalComprometido,
                parceladas(consideradas, referencia));
    }

    // ------------------------------------------------------------------
    // O mês: categorias, pessoas e cartões
    // ------------------------------------------------------------------

    List<ValorCategoria> categorias(List<ParteGasto> doMes, List<ParteGasto> doAnterior) {
        Map<String, List<ParteGasto>> porCategoria = agrupar(doMes, CalculadoraDashboard::categoria);
        Map<String, BigDecimal> anterior = doAnterior.stream()
                .collect(Collectors.groupingBy(CalculadoraDashboard::categoria,
                        Collectors.reducing(BigDecimal.ZERO, ParteGasto::valor, BigDecimal::add)));

        return porCategoria.entrySet().stream()
                .map(e -> new ValorCategoria(e.getKey(), somarPartes(e.getValue()),
                        anterior.getOrDefault(e.getKey(), BigDecimal.ZERO), e.getValue().size()))
                .sorted(Comparator.comparing(ValorCategoria::total).reversed())
                .toList();
    }

    List<ValorPessoa> porPessoa(List<ParteGasto> doMes) {
        Map<Long, List<ParteGasto>> grupos = new LinkedHashMap<>();
        for (ParteGasto parte : doMes) {
            grupos.computeIfAbsent(parte.pessoaId() == null ? -1L : parte.pessoaId(), k -> new ArrayList<>()).add(parte);
        }
        return grupos.values().stream()
                .map(lista -> {
                    ParteGasto primeira = lista.getFirst();
                    return new ValorPessoa(primeira.pessoaId(),
                            primeira.pessoaId() == null ? SEM_DONO : primeira.pessoaNome(),
                            primeira.pessoaCor(), somarPartes(lista));
                })
                .sorted(Comparator.comparing(ValorPessoa::total).reversed())
                .toList();
    }

    List<ValorCartao> porCartao(List<ParteGasto> doMes) {
        Map<String, List<ParteGasto>> grupos = agrupar(doMes, p -> p.contaId() + "|" + p.cartao());
        return grupos.values().stream()
                .map(lista -> {
                    ParteGasto primeira = lista.getFirst();
                    return new ValorCartao(primeira.contaId(), primeira.conta(), primeira.cartao(), somarPartes(lista));
                })
                .sorted(Comparator.comparing(ValorCartao::total).reversed())
                .toList();
    }

    // ------------------------------------------------------------------
    // A linha do tempo
    // ------------------------------------------------------------------

    /** Os 12 meses até a referência, com zero nos meses sem compra. */
    List<ValorMes> evolucao(List<ParteGasto> partes, YearMonth referencia) {
        Map<YearMonth, BigDecimal> porMes = somaPorMes(partes);
        List<ValorMes> meses = new ArrayList<>();
        for (int i = MESES - 1; i >= 0; i--) {
            YearMonth mes = referencia.minusMonths(i);
            meses.add(new ValorMes(mes, porMes.getOrDefault(mes, BigDecimal.ZERO)));
        }
        return meses;
    }

    /**
     * Os 12 meses depois da referência: o que já está nas faturas futuras
     * (compras da fatura aberta, parcelas que o banco já mandou) + as
     * parcelas que ainda vão cair (projetadas a partir da última conhecida).
     */
    Map<YearMonth, BigDecimal> comprometido(List<ParteGasto> partes, YearMonth referencia) {
        Map<YearMonth, BigDecimal> meses = new TreeMap<>();
        for (int i = 1; i <= MESES; i++) {
            meses.put(referencia.plusMonths(i), BigDecimal.ZERO);
        }
        // O que já está lançado
        partes.stream()
                .filter(p -> meses.containsKey(p.competencia()))
                .forEach(p -> meses.merge(p.competencia(), p.valor(), BigDecimal::add));
        // O que ainda vai cair
        for (Compra compra : compras(partes)) {
            compra.projetadas().forEach((mes, valor) -> {
                if (meses.containsKey(mes)) {
                    meses.merge(mes, valor, BigDecimal::add);
                }
            });
        }
        return meses;
    }

    /** As compras parceladas que ainda têm parcelas depois da referência. */
    List<CompraParcelada> parceladas(List<ParteGasto> partes, YearMonth referencia) {
        return compras(partes).stream()
                .filter(c -> c.termina().isAfter(referencia))
                .map(c -> c.resumo(referencia))
                .sorted(Comparator.comparing(CompraParcelada::termina)
                        .thenComparing(CompraParcelada::restante, Comparator.reverseOrder()))
                .toList();
    }

    // ------------------------------------------------------------------
    // As compras parceladas
    // ------------------------------------------------------------------

    /**
     * Junta as parcelas da mesma compra.
     *
     * A ÂNCORA é a parcela conhecida mais recente (a do mês mais adiante;
     * empatando, a de maior número). Dela para frente, cada mês recebe uma
     * parcela de mesmo valor, até a última. Ancorar no mês mais recente (e
     * não no maior número) evita contar duas vezes quando o banco lança
     * duas parcelas na mesma fatura.
     */
    List<Compra> compras(List<ParteGasto> partes) {
        Map<String, List<ParteGasto>> grupos = agrupar(
                partes.stream().filter(ParteGasto::parcelada).toList(), ParteGasto::chaveCompra);
        return grupos.values().stream().map(Compra::new).toList();
    }

    static final class Compra {

        private final List<ParteGasto> partes;
        private final YearMonth mesAncora;
        private final int numeroAncora;
        private final int total;
        private final List<ParteGasto> ancora;

        Compra(List<ParteGasto> partes) {
            this.partes = partes;
            ParteGasto maisRecente = partes.stream()
                    .max(Comparator.comparing(ParteGasto::competencia).thenComparing(ParteGasto::parcelaNumero))
                    .orElseThrow();
            this.mesAncora = maisRecente.competencia();
            this.numeroAncora = maisRecente.parcelaNumero();
            this.total = maisRecente.parcelaTotal();
            this.ancora = partes.stream()
                    .filter(p -> p.competencia().equals(mesAncora) && p.parcelaNumero() == numeroAncora)
                    .toList();
        }

        /** O valor de uma parcela (somando as partes de quem estiver no filtro). */
        BigDecimal valorParcela() {
            return somarPartes(ancora);
        }

        /** O mês da fatura da última parcela. */
        YearMonth termina() {
            return mesAncora.plusMonths(total - numeroAncora);
        }

        /** As parcelas que ainda não chegaram: mês a mês, depois da âncora. */
        Map<YearMonth, BigDecimal> projetadas() {
            Map<YearMonth, BigDecimal> meses = new TreeMap<>();
            for (int numero = numeroAncora + 1; numero <= total; numero++) {
                meses.put(mesAncora.plusMonths(numero - numeroAncora), valorParcela());
            }
            return meses;
        }

        CompraParcelada resumo(YearMonth referencia) {
            // Quanto ainda vai cair depois da referência: o já lançado + o projetado
            BigDecimal lancado = somarPartes(partes.stream().filter(p -> p.competencia().isAfter(referencia)).toList());
            Map<YearMonth, BigDecimal> futuras = projetadas();
            BigDecimal projetado = somar(futuras.entrySet().stream()
                    .filter(e -> e.getKey().isAfter(referencia)).map(Map.Entry::getValue).toList());

            int mesesAteReferencia = (int) ChronoUnit.MONTHS.between(mesAncora, referencia);
            int atual = Math.max(0, Math.min(total, numeroAncora + mesesAteReferencia));
            int restantes = total - atual;

            Set<String> pessoas = new LinkedHashSet<>();
            ancora.forEach(p -> pessoas.add(p.pessoaId() == null ? SEM_DONO : p.pessoaNome()));
            ParteGasto exemplo = ancora.getFirst();

            return new CompraParcelada(exemplo.descricao(), String.join(", ", pessoas), exemplo.conta(),
                    exemplo.cartao(), atual, total, valorParcela(), restantes, lancado.add(projetado), termina());
        }
    }

    // ------------------------------------------------------------------
    // Apoio
    // ------------------------------------------------------------------

    private static List<ParteGasto> doMes(List<ParteGasto> partes, YearMonth mes) {
        return partes.stream().filter(p -> mes.equals(p.competencia())).toList();
    }

    private static Map<YearMonth, BigDecimal> somaPorMes(List<ParteGasto> partes) {
        return partes.stream().collect(Collectors.groupingBy(ParteGasto::competencia,
                Collectors.reducing(BigDecimal.ZERO, ParteGasto::valor, BigDecimal::add)));
    }

    private static String categoria(ParteGasto parte) {
        return parte.categoria() == null || parte.categoria().isBlank() ? SEM_CATEGORIA : parte.categoria();
    }

    private static <K> Map<K, List<ParteGasto>> agrupar(List<ParteGasto> partes, Function<ParteGasto, K> chave) {
        Map<K, List<ParteGasto>> grupos = new LinkedHashMap<>();
        partes.forEach(p -> grupos.computeIfAbsent(chave.apply(p), k -> new ArrayList<>()).add(p));
        return grupos;
    }

    static BigDecimal somarPartes(List<ParteGasto> partes) {
        return somar(partes.stream().map(ParteGasto::valor).filter(Objects::nonNull).toList());
    }

    static BigDecimal somar(java.util.Collection<BigDecimal> valores) {
        return valores.stream().reduce(BigDecimal.ZERO, BigDecimal::add);
    }
}
