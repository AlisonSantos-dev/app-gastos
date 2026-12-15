package dev.alisonsantos.appgastos.dashboard;

import dev.alisonsantos.appgastos.dashboard.DashboardRepository.ItemPublicado;
import dev.alisonsantos.appgastos.divisao.Rateio;
import dev.alisonsantos.appgastos.edicao.PropagadorParcelas;
import dev.alisonsantos.appgastos.pessoa.Pessoa;
import dev.alisonsantos.appgastos.transacao.Transacao;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.time.YearMonth;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.function.Function;
import java.util.stream.Collectors;

/**
 * Transforma o que vem do banco em partes (ParteGasto):
 *   - do ADMIN: as compras de agora (ao vivo), com as divisões repartidas;
 *   - do MEMBRO: as linhas publicadas do fechamento, só dele.
 */
@Component
public class FontePartes {

    /** Ao vivo: cada compra vira uma parte (ou uma por pessoa, se dividida). */
    public List<ParteGasto> dasTransacoes(List<Transacao> transacoes) {
        List<ParteGasto> partes = new ArrayList<>();
        for (Transacao t : transacoes) {
            YearMonth competencia = YearMonth.from(t.getFatura().getDataVencimento());
            if (t.isDividida()) {
                for (Rateio rateio : t.getRateios()) {
                    partes.add(parte(t, competencia, rateio.getPessoa(), rateio.getValor(), t.getDescricaoExibicao()));
                }
            } else {
                partes.add(parte(t, competencia, t.getPessoa(), t.getValor(), t.getDescricaoExibicao()));
            }
        }
        return partes;
    }

    /** Publicado: cada linha do fechamento da pessoa, com os dados da compra por trás. */
    public List<ParteGasto> dosItensPublicados(List<ItemPublicado> itens, List<Transacao> transacoes, Pessoa pessoa) {
        Map<Long, Transacao> porId = transacoes.stream()
                .collect(Collectors.toMap(Transacao::getId, Function.identity()));
        return itens.stream()
                .map(item -> {
                    YearMonth competencia = YearMonth.from(item.getCompetencia());
                    Transacao t = item.getTransacaoId() == null ? null : porId.get(item.getTransacaoId());
                    if (t == null) {
                        // A compra não existe mais: entra só com o que a foto guardou
                        return new ParteGasto(competencia, pessoa.getId(), pessoa.getNome(), pessoa.getCor(),
                                null, null, null, null, item.getDescricao(), item.getValor(), null, null, null);
                    }
                    return parte(t, competencia, pessoa, item.getValor(), item.getDescricao());
                })
                .toList();
    }

    private ParteGasto parte(Transacao t, YearMonth competencia, Pessoa pessoa, BigDecimal valor, String descricao) {
        Integer numero = t.getParcelaNumero() == null ? null : t.getParcelaNumero().intValue();
        Integer total = t.getParcelaTotal() == null ? null : t.getParcelaTotal().intValue();
        return new ParteGasto(
                competencia,
                pessoa == null ? null : pessoa.getId(),
                pessoa == null ? null : pessoa.getNome(),
                pessoa == null ? null : pessoa.getCor(),
                t.getCategoria(),
                t.getConta().getId(),
                t.getConta().getNome(),
                t.getCartao() == null ? null : t.getCartao().getUltimosDigitos(),
                descricao,
                valor,
                numero,
                total,
                chaveCompra(t));
    }

    /**
     * O que junta as parcelas da mesma compra: a conta, o número de
     * parcelas e a descrição do banco sem o " 3/10" do fim (a mesma
     * normalização da edição entre parcelas).
     */
    static String chaveCompra(Transacao t) {
        if (t.getParcelaTotal() == null || t.getParcelaTotal() <= 1) {
            return null;
        }
        return Objects.toString(t.getConta().getId()) + "|" + t.getParcelaTotal() + "|"
                + PropagadorParcelas.descricaoBase(t.getDescricaoBanco());
    }
}
