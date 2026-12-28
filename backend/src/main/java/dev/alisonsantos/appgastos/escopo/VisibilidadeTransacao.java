package dev.alisonsantos.appgastos.escopo;

import dev.alisonsantos.appgastos.cartao.Cartao;
import dev.alisonsantos.appgastos.conta.TipoConta;
import dev.alisonsantos.appgastos.divisao.Rateio;
import dev.alisonsantos.appgastos.pessoa.Pessoa;
import dev.alisonsantos.appgastos.transacao.Transacao;
import jakarta.persistence.criteria.Join;
import jakarta.persistence.criteria.Predicate;
import jakarta.persistence.criteria.Root;
import jakarta.persistence.criteria.Subquery;
import org.springframework.data.jpa.domain.Specification;

import java.util.List;

/**
 * A REGRA de quais compras uma pessoa enxerga quando o perfil dela NÃO tem DADOS_FAMILIA_VER.
 * Está escrita duas vezes, de propósito, e as duas precisam dizer a mesma coisa:
 *   - {@link #daPessoa(Long)}: como filtro do banco (listas, contadores e totais);
 *   - {@link #enxerga(Transacao, Long)}: em Java (conferir uma compra só, antes de mexer nela).
 * O teste de integração confere as duas juntas.
 *
 * A pessoa enxerga a compra do CARTÃO DE CRÉDITO quando:
 *   1. é a dona dela; ou
 *   2. tem uma parte na divisão (rateio); ou
 *   3. a compra ainda não tem dono nem divisão e o cartão é ligado a ela
 *      (dono padrão do cartão, ou uma das pessoas candidatas dele, como no cartão do Uber).
 *
 * O item 3 vale SÓ para compra sem dono: depois que alguém é escolhido (dono ou divisão),
 * quem vê a compra são os envolvidos, e não o cartão. Sem isso, trocar o dono de uma compra
 * do cartão compartilhado nunca a tiraria da vista de quem a trocou.
 *
 * A conta corrente nunca entra: é um extrato da família, fora do fechamento.
 */
public final class VisibilidadeTransacao {

    private VisibilidadeTransacao() {
    }

    public static Specification<Transacao> daPessoa(Long pessoaId) {
        return (root, query, cb) -> {
            // 2. tem uma parte na divisão: "existe algum rateio desta compra que é dessa pessoa?"
            Subquery<Long> parte = query.subquery(Long.class);
            Root<Rateio> rateio = parte.from(Rateio.class);
            parte.select(rateio.<Long>get("id")).where(
                    cb.equal(rateio.get("transacao"), root),
                    cb.equal(rateio.get("pessoa").get("id"), pessoaId));

            // 3a. o cartão da compra tem essa pessoa como dono padrão
            Subquery<Long> cartaoDono = query.subquery(Long.class);
            Root<Cartao> cartaoA = cartaoDono.from(Cartao.class);
            cartaoDono.select(cartaoA.<Long>get("id")).where(
                    cb.equal(cartaoA, root.<Cartao>get("cartao")),
                    cb.equal(cartaoA.get("donoPadrao").get("id"), pessoaId));

            // 3b. ... ou como uma das candidatas
            Subquery<Long> cartaoCandidato = query.subquery(Long.class);
            Root<Cartao> cartaoB = cartaoCandidato.from(Cartao.class);
            Join<Cartao, Pessoa> candidata = cartaoB.join("candidatos");
            cartaoCandidato.select(cartaoB.<Long>get("id")).where(
                    cb.equal(cartaoB, root.<Cartao>get("cartao")),
                    cb.equal(candidata.get("id"), pessoaId));

            Predicate semDonoESemDivisao = cb.and(
                    cb.isNull(root.get("pessoa")),
                    cb.isEmpty(root.<List<Rateio>>get("rateios")));

            Predicate seuPeloCartao = cb.and(semDonoESemDivisao,
                    cb.or(cb.exists(cartaoDono), cb.exists(cartaoCandidato)));

            return cb.and(
                    cb.equal(root.get("conta").get("tipo"), TipoConta.CARTAO_CREDITO),
                    cb.or(
                            cb.equal(root.get("pessoa").get("id"), pessoaId),
                            cb.exists(parte),
                            seuPeloCartao));
        };
    }

    /** A mesma regra, para uma compra já carregada (precisa estar dentro de uma transação). */
    public static boolean enxerga(Transacao transacao, Long pessoaId) {
        if (transacao.getConta() == null || transacao.getConta().getTipo() != TipoConta.CARTAO_CREDITO) {
            return false;
        }
        if (transacao.getPessoa() != null && pessoaId.equals(transacao.getPessoa().getId())) {
            return true;
        }
        if (transacao.getRateios().stream().anyMatch(r -> pessoaId.equals(r.getPessoa().getId()))) {
            return true;
        }
        if (transacao.getPessoa() == null && !transacao.isDividida() && transacao.getCartao() != null) {
            return cartaoLigadoA(transacao.getCartao(), pessoaId);
        }
        return false;
    }

    /** Dono padrão ou candidata do cartão. */
    public static boolean cartaoLigadoA(Cartao cartao, Long pessoaId) {
        if (cartao.getDonoPadrao() != null && pessoaId.equals(cartao.getDonoPadrao().getId())) {
            return true;
        }
        return cartao.getCandidatos().stream().anyMatch(p -> pessoaId.equals(p.getId()));
    }
}
