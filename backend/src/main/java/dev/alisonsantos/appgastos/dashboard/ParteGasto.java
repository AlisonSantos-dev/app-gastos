package dev.alisonsantos.appgastos.dashboard;

import java.math.BigDecimal;
import java.time.YearMonth;

/**
 * A matéria-prima do dashboard: a parte de UMA pessoa em UMA compra do
 * cartão, já no mês da fatura (a competência).
 *
 * Uma compra dividida entre 3 pessoas vira 3 partes, como no fechamento.
 * Assim, filtrar por pessoa é só pegar as partes dela, e o total de todo
 * mundo é a soma de todas as partes (que é o valor das compras).
 *
 * @param pessoaId     null = sem dono
 * @param cartao       os 4 últimos dígitos (null se a compra não tem cartão)
 * @param chaveCompra  o que junta as parcelas da MESMA compra (null se não for parcelada)
 */
public record ParteGasto(
        YearMonth competencia,
        Long pessoaId,
        String pessoaNome,
        String pessoaCor,
        String categoria,
        Long contaId,
        String conta,
        String cartao,
        String descricao,
        BigDecimal valor,
        Integer parcelaNumero,
        Integer parcelaTotal,
        String chaveCompra
) {

    /** É uma parcela (de uma compra em 2x ou mais)? */
    public boolean parcelada() {
        return chaveCompra != null && parcelaNumero != null && parcelaTotal != null && parcelaTotal > 1;
    }
}
