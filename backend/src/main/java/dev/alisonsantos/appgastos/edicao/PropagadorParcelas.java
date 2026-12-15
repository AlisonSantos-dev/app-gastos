package dev.alisonsantos.appgastos.edicao;

import dev.alisonsantos.appgastos.comum.Texto;
import dev.alisonsantos.appgastos.divisao.CalculadoraDivisao;
import dev.alisonsantos.appgastos.transacao.OrigemClassificacao;
import dev.alisonsantos.appgastos.transacao.OrigemDescricao;
import dev.alisonsantos.appgastos.transacao.OrigemPessoa;
import dev.alisonsantos.appgastos.transacao.Transacao;
import dev.alisonsantos.appgastos.transacao.TransacaoRepository;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Optional;
import java.util.regex.Pattern;

/**
 * Cuida das parcelas da mesma compra.
 *
 * Uma compra em 12x vira 12 transações, uma por mês. Se você corrigir a
 * parcela 1 ("essa é da Marlene"), as outras 11 têm que acompanhar,
 * inclusive as que ainda nem chegaram: quando a parcela 2 vier no sync
 * do mês que vem, ela herda a edição da irmã.
 *
 * DOIS JEITOS DE ACHAR AS IRMÃS:
 *   - Com a data da compra (Nubank): mesmo cartão, mesma data da compra,
 *     mesmo número de parcelas e mesma descrição.
 *   - Sem a data da compra (Santander, que não manda esse dado): mesmo
 *     cartão, mesmo número de parcelas, mesma descrição, MESMO VALOR (até
 *     10 centavos de diferença) e a mesma compra "de origem": ou as datas
 *     são iguais, ou a data da parcela menos (número - 1) meses cai no
 *     mesmo mês (a parcela 3/10 de março veio de uma compra de janeiro).
 */
@Component
public class PropagadorParcelas {

    private final TransacaoRepository transacaoRepository;

    public PropagadorParcelas(TransacaoRepository transacaoRepository) {
        this.transacaoRepository = transacaoRepository;
    }

    /**
     * Todas as parcelas da mesma compra, incluindo a própria transação.
     * Se não for parcelada (ou faltar algum dado para agrupar), devolve só ela.
     */
    public List<Transacao> parcelasDaMesmaCompra(Transacao transacao) {
        if (!podeAgrupar(transacao)) {
            return List.of(transacao);
        }
        List<Transacao> parcelas = irmas(transacao);
        if (parcelas.contains(transacao)) {
            return parcelas;
        }
        List<Transacao> comAPropria = new ArrayList<>(parcelas);
        comAPropria.add(transacao);
        return comAPropria;
    }

    /**
     * Usado pelo sync quando chega uma parcela nova: se alguma irmã já foi
     * editada à mão (ou revisada), a nova copia as edições dela.
     */
    public void herdarEdicoes(Transacao nova) {
        if (!podeAgrupar(nova)) {
            return;
        }
        Optional<Transacao> irmaEditada = irmas(nova).stream()
                .filter(irma -> irma != nova && (irma.temEdicaoManual() || irma.isRevisada()))
                // A edição mais recente é a que vale
                .max(Comparator.comparing(Transacao::getAtualizadoEm,
                        Comparator.nullsFirst(Comparator.naturalOrder())));

        irmaEditada.ifPresent(irma -> copiarEdicoes(irma, nova));
    }

    /**
     * Copia para o destino tudo o que foi editado à mão na origem.
     * O que não foi editado à mão continua sendo decidido pelas regras.
     */
    public static void copiarEdicoes(Transacao origem, Transacao destino) {
        if (origem.getOrigemDescricao() == OrigemDescricao.MANUAL) {
            destino.definirDescricao(origem.getDescricao(), OrigemDescricao.MANUAL);
        }
        if (origem.isCategoriaManual()) {
            destino.setCategoria(origem.getCategoria());
            destino.setCategoriaManual(true);
        }
        if (origem.isClassificacaoManual()) {
            destino.definirClassificacao(origem.getTipoLancamento(), origem.isContaNosGastos(),
                    OrigemClassificacao.MANUAL);
        }
        if (origem.getOrigemPessoa() == OrigemPessoa.MANUAL) {
            destino.definirPessoa(origem.getPessoa(), OrigemPessoa.MANUAL);
        }
        if (origem.getOrigemPessoa() == OrigemPessoa.DIVISAO && origem.isDividida()) {
            // Mesma divisão, nas mesmas proporções, sobre o valor desta parcela.
            // (Divisões feitas por regra não são copiadas: a regra se aplica sozinha.)
            destino.aplicarDivisao(CalculadoraDivisao.mesmasProporcoes(origem.getRateios(), destino.getValor()),
                    OrigemPessoa.DIVISAO);
        }
        if (destino.getObservacao() == null && origem.getObservacao() != null) {
            destino.setObservacao(origem.getObservacao());
        }
        // Compra já revisada: a parcela nova também não precisa de revisão
        if (origem.isRevisada()) {
            destino.marcarRevisada();
        }
    }

    /** As parcelas da mesma compra: as candidatas do banco com a mesma descrição base. */
    private List<Transacao> irmas(Transacao transacao) {
        String base = descricaoBase(transacao.getDescricaoBanco());
        boolean temDataCompra = transacao.getDataCompra() != null;

        List<Transacao> candidatas = temDataCompra
                ? transacaoRepository.findCandidatasMesmaCompra(
                        transacao.getCartao().getId(), transacao.getDataCompra(), transacao.getParcelaTotal())
                : transacaoRepository.findCandidatasMesmaCompraSemData(
                        transacao.getCartao().getId(), transacao.getParcelaTotal());

        return candidatas.stream()
                .filter(candidata -> descricaoBase(candidata.getDescricaoBanco()).equals(base))
                .filter(candidata -> temDataCompra || mesmaCompraSemData(transacao, candidata))
                .toList();
    }

    /** Diferença de valor aceita entre parcelas (a 1ª às vezes leva o arredondamento). */
    private static final BigDecimal TOLERANCIA_VALOR = new BigDecimal("0.10");

    /**
     * Sem a data da compra: as duas parcelas são da mesma compra?
     * (o cartão, o número de parcelas e a descrição já foram conferidos antes)
     */
    static boolean mesmaCompraSemData(Transacao uma, Transacao outra) {
        if (uma == outra) {
            return true;
        }
        if (uma.getValor().subtract(outra.getValor()).abs().compareTo(TOLERANCIA_VALOR) > 0) {
            return false;
        }
        // Alguns bancos repetem a data da compra em todas as parcelas...
        if (Duration.between(uma.getDataTransacao(), outra.getDataTransacao()).abs().toDays() <= 3) {
            return true;
        }
        // ...outros lançam cada parcela no seu mês: aí a "compra de origem" tem que bater
        return Duration.between(inicioEstimado(uma), inicioEstimado(outra)).abs().toDays() <= 10;
    }

    /** A data da parcela menos (número - 1) meses: quando a compra começou. */
    static Instant inicioEstimado(Transacao parcela) {
        int mesesDepois = parcela.getParcelaNumero() == null ? 0 : parcela.getParcelaNumero() - 1;
        return parcela.getDataTransacao().atZone(ZoneOffset.UTC).minusMonths(mesesDepois).toInstant();
    }

    /** O " 1/12", " 2/12"... no fim da descrição (com ou sem espaços em volta da barra). */
    private static final Pattern NUMERO_DA_PARCELA = Pattern.compile("\\s*\\d{1,2}\\s*/\\s*\\d{1,2}\\s*$");

    /**
     * A descrição sem o número da parcela, normalizada.
     * "Dl *Hostingercombr 2/12" e "DL *HOSTINGERCOMBR 11/12" viram "DL *HOSTINGERCOMBR".
     */
    public static String descricaoBase(String descricao) {
        String semNumero = NUMERO_DA_PARCELA.matcher(descricao == null ? "" : descricao).replaceFirst("");
        return Texto.normalizar(semNumero);
    }

    /** Para agrupar parcelas, precisa ser parcelada e ter cartão (a data da compra é opcional). */
    private boolean podeAgrupar(Transacao transacao) {
        return transacao.isParcelada()
                && transacao.getCartao() != null
                && transacao.getCartao().getId() != null;
    }
}
