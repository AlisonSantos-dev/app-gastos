package dev.alisonsantos.appgastos.conciliacao;

import dev.alisonsantos.appgastos.transacao.TransacaoResponse;

import java.util.List;

/**
 * Como ficaram as transações depois do salvar: a editada e, se for parcelada,
 * as outras parcelas. "confirmada" diz se a compra também foi marcada como revisada.
 */
public record SalvarTransacaoResponse(
        int quantidade,
        List<TransacaoResponse> transacoes,
        boolean confirmada
) {
}
