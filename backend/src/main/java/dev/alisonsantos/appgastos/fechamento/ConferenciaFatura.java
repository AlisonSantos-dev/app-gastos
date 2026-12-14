package dev.alisonsantos.appgastos.fechamento;

import java.math.BigDecimal;
import java.time.LocalDate;

/**
 * Uma fatura do mês: o total do banco contra a soma das compras no app.
 *
 * @param aberta     a fatura ainda não fechou: não tem total oficial (ainda não
 *                   dá para conferir), e as compras continuam chegando
 * @param fechamento quando ela fecha (ou fechou)
 */
public record ConferenciaFatura(
        Long faturaId,
        String cartao,
        LocalDate vencimento,
        BigDecimal totalOficial,
        BigDecimal somaApp,
        BigDecimal diferenca,
        boolean bate,
        boolean aberta,
        LocalDate fechamento
) {
}
