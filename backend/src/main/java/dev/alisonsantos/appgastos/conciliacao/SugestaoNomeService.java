package dev.alisonsantos.appgastos.conciliacao;

import dev.alisonsantos.appgastos.comum.RecursoNaoEncontradoException;
import dev.alisonsantos.appgastos.comum.Texto;
import dev.alisonsantos.appgastos.divisao.Rateio;
import dev.alisonsantos.appgastos.edicao.PropagadorParcelas;
import dev.alisonsantos.appgastos.escopo.EscopoPessoa;
import dev.alisonsantos.appgastos.transacao.Transacao;
import dev.alisonsantos.appgastos.transacao.TransacaoRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Collectors;

/**
 * "Já usados antes": os nomes que você já deu à mão a compras com a mesma
 * descrição do banco (a mesma normalização do PropagadorParcelas.descricaoBase).
 */
@Service
public class SugestaoNomeService {

    static final int LIMITE = 5;

    /** O começo da descrição: letras e números (o resto do texto é conferido em Java). */
    private static final Pattern INICIO = Pattern.compile("^[A-Z0-9]{3,}");

    private final TransacaoRepository transacaoRepository;
    private final PropagadorParcelas propagadorParcelas;
    private final EscopoPessoa escopo;

    public SugestaoNomeService(TransacaoRepository transacaoRepository, PropagadorParcelas propagadorParcelas,
                               EscopoPessoa escopo) {
        this.transacaoRepository = transacaoRepository;
        this.propagadorParcelas = propagadorParcelas;
        this.escopo = escopo;
    }

    @Transactional(readOnly = true)
    public List<SugestaoNomeResponse> sugerir(Long transacaoId) {
        Transacao transacao = transacaoRepository.findById(transacaoId)
                .orElseThrow(() -> RecursoNaoEncontradoException.de("Transação", transacaoId));
        escopo.exigirVisivel(transacao);

        String base = PropagadorParcelas.descricaoBase(transacao.getDescricaoBanco());
        if (base.isEmpty()) {
            return List.of();
        }

        // O SQL só estreita a busca pelo começo da descrição; a igualdade de verdade é em Java,
        // porque a normalização (sem acento, sem número de parcela) não existe no banco.
        Matcher inicio = INICIO.matcher(base);
        String padrao = "%" + (inicio.find() ? inicio.group() : base) + "%";

        // As parcelas desta mesma compra não contam: o nome delas é o que já está no editor
        Set<Long> daMesmaCompra = propagadorParcelas.parcelasDaMesmaCompra(transacao).stream()
                .map(Transacao::getId).collect(Collectors.toSet());

        // Agrupa por nome + destino, do mais recente para o mais antigo (o primeiro de cada grupo é o mais novo)
        Map<String, List<Transacao>> grupos = transacaoRepository.findManuaisComDescricaoParecida(padrao).stream()
                .filter(t -> !daMesmaCompra.contains(t.getId()))
                // Quem não vê a família só recebe sugestões vindas das próprias compras
                .filter(escopo::enxerga)
                .filter(t -> t.getDescricao() != null && !t.getDescricao().isBlank())
                .filter(t -> PropagadorParcelas.descricaoBase(t.getDescricaoBanco()).equals(base))
                .sorted(Comparator.comparing(Transacao::getDataTransacao).reversed())
                .collect(Collectors.groupingBy(this::chave, LinkedHashMap::new, Collectors.toList()));

        return grupos.values().stream()
                .map(this::sugestao)
                .sorted(Comparator.comparingInt(SugestaoNomeResponse::usos).reversed()
                        .thenComparing(SugestaoNomeResponse::ultimaVez, Comparator.reverseOrder()))
                .limit(LIMITE)
                .toList();
    }

    private SugestaoNomeResponse sugestao(List<Transacao> grupo) {
        Transacao maisRecente = grupo.get(0);
        // A categoria mais recente que tenha valor (a compra mais nova pode estar sem categoria)
        String categoria = grupo.stream().map(Transacao::getCategoria)
                .filter(c -> c != null && !c.isBlank()).findFirst().orElse(null);
        return new SugestaoNomeResponse(maisRecente.getDescricao().trim(), categoria, grupo.size(),
                maisRecente.getDataTransacao(), destino(maisRecente));
    }

    /**
     * O destino da compra. Divisão sempre em PERCENTUAL: o valor muda de um mês
     * para o outro, a proporção não. O Rateio já guarda o percentual, mesmo que a
     * divisão original tenha sido feita por valor.
     */
    private SugestaoNomeResponse.Destino destino(Transacao t) {
        if (t.isDividida()) {
            List<SugestaoNomeResponse.Parte> partes = t.getRateios().stream()
                    .map(r -> new SugestaoNomeResponse.Parte(r.getPessoa().getId(), r.getPessoa().getNome(),
                            semZerosSobrando(r.getPercentual())))
                    .toList();
            return new SugestaoNomeResponse.Destino("DIVISAO", null, null, partes);
        }
        if (t.getPessoa() != null) {
            return new SugestaoNomeResponse.Destino("DONO", t.getPessoa().getId(), t.getPessoa().getNome(), null);
        }
        return null;
    }

    /** O que torna duas compras "a mesma sugestão": o nome (sem caixa/acento) e o destino. */
    private String chave(Transacao t) {
        String destino;
        if (t.isDividida()) {
            destino = "D:" + t.getRateios().stream()
                    .sorted(Comparator.comparing(r -> r.getPessoa().getId()))
                    .map(r -> r.getPessoa().getId() + "=" + arredondar(r.getPercentual()))
                    .collect(Collectors.joining(","));
        } else if (t.getPessoa() != null) {
            destino = "P:" + t.getPessoa().getId();
        } else {
            destino = "-";
        }
        return Texto.normalizar(t.getDescricao()) + "|" + destino;
    }

    /** 60.0000 vira 60 (e nunca 6E+1, que seria um JSON esquisito). */
    private static BigDecimal semZerosSobrando(BigDecimal percentual) {
        BigDecimal limpo = percentual.stripTrailingZeros();
        return limpo.scale() < 0 ? limpo.setScale(0) : limpo;
    }

    private static String arredondar(BigDecimal percentual) {
        return percentual.setScale(2, RoundingMode.HALF_UP).toPlainString();
    }
}
