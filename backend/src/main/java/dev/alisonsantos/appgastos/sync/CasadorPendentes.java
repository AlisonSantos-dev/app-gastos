package dev.alisonsantos.appgastos.sync;

import dev.alisonsantos.appgastos.comum.Texto;
import dev.alisonsantos.appgastos.transacao.StatusTransacao;
import dev.alisonsantos.appgastos.transacao.Transacao;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Comparator;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.regex.Pattern;

/**
 * Descobre qual compra CONFIRMADA nova é a mesma compra que estava PENDENTE.
 *
 * O PROBLEMA: quando você passa o cartão, a compra chega PENDENTE. Dias
 * depois o banco confirma, e na Pluggy ela muitas vezes ganha um id NOVO.
 * Para o app, eram duas compras: a pendente sumia e a confirmada chegava
 * "crua", sem o dono, o nome e a divisão que você já tinha definido.
 *
 * A SOLUÇÃO: antes de apagar a pendente que sumiu, procura entre as
 * confirmadas que acabaram de chegar a que tem:
 *   - o mesmo cartão;
 *   - a data até 5 dias de diferença;
 *   - o mesmo valor (ou até 10% de diferença, se a descrição for parecida:
 *     gorjeta, posto de gasolina, compra em dólar...).
 *
 * Achou? A confirmada herda as suas edições (ver SincronizacaoPersistencia).
 *
 * É uma classe "pura" (sem banco, sem Spring), fácil de testar.
 */
public final class CasadorPendentes {

    static final Duration DISTANCIA_MAXIMA = Duration.ofDays(5);
    private static final BigDecimal TOLERANCIA_VALOR = new BigDecimal("0.10");
    private static final int TAMANHO_DESCRICAO = 8;
    private static final Pattern NUMERO_DA_PARCELA = Pattern.compile("\\s*\\d{1,2}\\s*/\\s*\\d{1,2}\\s*$");

    /** Uma pendente e a confirmada que é a mesma compra. */
    public record Par(Transacao pendente, Transacao confirmada) {
    }

    private CasadorPendentes() {
    }

    /**
     * @param pendentes   as pendentes que sumiram da Pluggy
     * @param candidatas  as transações novas deste sync (só as confirmadas contam)
     * @return os pares encontrados; cada confirmada é usada no máximo uma vez
     */
    public static List<Par> casar(Collection<Transacao> pendentes, Collection<Transacao> candidatas) {
        List<Transacao> livres = new ArrayList<>(candidatas.stream()
                .filter(t -> t.getStatus() == StatusTransacao.CONFIRMADA)
                .toList());

        // A mais antiga primeiro: na dúvida, ela fica com a confirmada mais próxima
        List<Transacao> ordenadas = pendentes.stream()
                .sorted(Comparator.comparing(CasadorPendentes::dataReferencia,
                        Comparator.nullsLast(Comparator.naturalOrder())))
                .toList();

        Map<Transacao, Boolean> usadas = new IdentityHashMap<>();
        List<Par> pares = new ArrayList<>();
        for (Transacao pendente : ordenadas) {
            Optional<Transacao> melhor = livres.stream()
                    .filter(c -> !usadas.containsKey(c))
                    .filter(c -> pontuacao(pendente, c) >= 0)
                    .min(Comparator.comparingInt((Transacao c) -> pontuacao(pendente, c))
                            .thenComparingLong(c -> distanciaEmHoras(pendente, c)));
            melhor.ifPresent(confirmada -> {
                usadas.put(confirmada, true);
                pares.add(new Par(pendente, confirmada));
            });
        }
        return pares;
    }

    /**
     * Quanto menor, melhor. -1 = não é a mesma compra.
     *   0: mesmo valor e descrição parecida
     *   1: mesmo valor
     *   2: valor até 10% diferente, com descrição parecida
     */
    static int pontuacao(Transacao pendente, Transacao candidata) {
        if (!Objects.equals(idDoCartao(pendente), idDoCartao(candidata))) {
            return -1;
        }
        Instant a = dataReferencia(pendente);
        Instant b = dataReferencia(candidata);
        if (a == null || b == null || Duration.between(a, b).abs().compareTo(DISTANCIA_MAXIMA) > 0) {
            return -1;
        }
        boolean mesmaDescricao = descricaoParecida(pendente, candidata);
        if (pendente.getValor().compareTo(candidata.getValor()) == 0) {
            return mesmaDescricao ? 0 : 1;
        }
        if (mesmaDescricao && valorProximo(pendente.getValor(), candidata.getValor())) {
            return 2;
        }
        return -1;
    }

    private static boolean valorProximo(BigDecimal a, BigDecimal b) {
        BigDecimal maior = a.abs().max(b.abs());
        if (maior.signum() == 0 || a.signum() != b.signum()) {
            return false;
        }
        BigDecimal diferenca = a.subtract(b).abs().divide(maior, 4, RoundingMode.HALF_UP);
        return diferenca.compareTo(TOLERANCIA_VALOR) <= 0;
    }

    private static boolean descricaoParecida(Transacao a, Transacao b) {
        String da = baseDaDescricao(a.getDescricaoBanco());
        return !da.isEmpty() && da.equals(baseDaDescricao(b.getDescricaoBanco()));
    }

    /** "Posto Ipiranga 1/3" e "POSTO IPIRANGA LTDA" viram "POSTOIPI". */
    static String baseDaDescricao(String descricao) {
        String semParcela = NUMERO_DA_PARCELA.matcher(descricao == null ? "" : descricao).replaceAll("");
        String letras = Texto.normalizar(semParcela).replaceAll("[^A-Z0-9]", "");
        return letras.length() > TAMANHO_DESCRICAO ? letras.substring(0, TAMANHO_DESCRICAO) : letras;
    }

    /** A data da compra, quando o banco informa; senão, a data do lançamento. */
    private static Instant dataReferencia(Transacao t) {
        return t.getDataCompra() != null ? t.getDataCompra() : t.getDataTransacao();
    }

    private static long distanciaEmHoras(Transacao a, Transacao b) {
        return Duration.between(dataReferencia(a), dataReferencia(b)).abs().toHours();
    }

    private static Long idDoCartao(Transacao t) {
        return t.getCartao() == null ? null : t.getCartao().getId();
    }
}
