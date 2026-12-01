package dev.alisonsantos.appgastos.membro;

import dev.alisonsantos.appgastos.fechamento.ItemFechamentoResponse;
import dev.alisonsantos.appgastos.recebimento.RecebimentoResponse;

import java.math.BigDecimal;
import java.util.List;

/**
 * O detalhe de um mês para o membro: o resumo, o total por origem,
 * cada linha (a parte dele em cada compra e conta) e os pagamentos que ele fez.
 */
public record DetalheMesMembroResponse(
        MesDoMembroResponse resumo,
        BigDecimal cartoes,
        BigDecimal contaCorrente,
        BigDecimal contasFixas,
        List<ItemFechamentoResponse> itens,
        List<RecebimentoResponse> recebimentos
) {
}
