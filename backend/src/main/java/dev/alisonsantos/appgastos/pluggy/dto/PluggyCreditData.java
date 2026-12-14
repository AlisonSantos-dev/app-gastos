package dev.alisonsantos.appgastos.pluggy.dto;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;

import java.time.LocalDate;

/**
 * Os dados do cartão na Pluggy (o "creditData" da conta de cartão).
 *
 * O que interessa aqui é a FATURA ABERTA, a que ainda está recebendo compras:
 *   balanceCloseDate  quando ela fecha (ex.: "2026-12-30")
 *   balanceDueDate    quando ela vence (ex.: "2027-01-09")
 *
 * As datas vêm como texto: às vezes só a data ("2026-12-30"), às vezes com
 * hora ("2026-12-30T00:00:00.000Z"). Os métodos abaixo pegam só a data.
 */
@JsonIgnoreProperties(ignoreUnknown = true)
public record PluggyCreditData(
        String balanceCloseDate,
        String balanceDueDate
) {

    public LocalDate fechamento() {
        return data(balanceCloseDate);
    }

    public LocalDate vencimento() {
        return data(balanceDueDate);
    }

    private static LocalDate data(String texto) {
        if (texto == null || texto.length() < 10) {
            return null;
        }
        try {
            return LocalDate.parse(texto.substring(0, 10));
        } catch (RuntimeException e) {
            return null;
        }
    }
}
