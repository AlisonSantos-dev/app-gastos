package dev.alisonsantos.appgastos.sync;

import dev.alisonsantos.appgastos.pluggy.dto.PluggyItem;

import java.time.Duration;
import java.time.Instant;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;

/**
 * Olha a conexão com um banco e diz se você precisa fazer alguma coisa.
 *
 * Com o sync automático, ninguém fica olhando a tela. Se a conexão com o
 * Santander cair, o app continuaria "sincronizando" sem trazer nada novo,
 * e você só descobriria no fim do mês. Por isso cada sync confere:
 *
 *   1. se o banco recusou o acesso ou pediu confirmação (precisa conectar de novo);
 *   2. se os dados estão parados há mais de 3 dias;
 *   3. se a autorização do Open Finance vence nos próximos 15 dias (ou já venceu).
 *
 * É uma classe "pura" (sem banco, sem Spring): recebe o item e a data de
 * hoje, e devolve os avisos. Por isso é fácil de testar.
 */
public final class AvaliadorConexao {

    /** Dados parados há mais que isso viram aviso. */
    static final Duration LIMITE_DESATUALIZADA = Duration.ofDays(3);

    /** Autorização vencendo dentro desse prazo vira aviso. */
    static final Duration ANTECEDENCIA_AUTORIZACAO = Duration.ofDays(15);

    private static final DateTimeFormatter DIA_MES = DateTimeFormatter.ofPattern("dd/MM");

    private AvaliadorConexao() {
    }

    public static ConexaoBanco avaliar(PluggyItem item, Instant agora, ZoneId fuso) {
        String banco = item.nomeDoBanco();
        List<String> avisos = new ArrayList<>();

        String status = item.status() == null ? "" : item.status();
        switch (status) {
            case "LOGIN_ERROR" -> avisos.add(banco
                    + ": o banco recusou o acesso. Conecte de novo pelo Meu Pluggy.");
            case "WAITING_USER_INPUT" -> avisos.add(banco
                    + ": o banco está pedindo uma confirmação. Abra o Meu Pluggy.");
            case "OUTDATED" -> avisos.add(banco
                    + ": a última atualização na Pluggy falhou. Se continuar, conecte de novo pelo Meu Pluggy.");
            default -> {
                // UPDATED / UPDATING: tudo certo com o status
            }
        }

        // Só avisa "parado" se o status não explicou o problema
        if (avisos.isEmpty() && item.lastUpdatedAt() != null
                && item.lastUpdatedAt().isBefore(agora.minus(LIMITE_DESATUALIZADA))) {
            avisos.add(banco + ": os dados não são atualizados pela Pluggy desde "
                    + DIA_MES.format(item.lastUpdatedAt().atZone(fuso)) + ".");
        }

        Instant vence = item.consentExpiresAt();
        if (vence != null) {
            String dia = DIA_MES.format(vence.atZone(fuso));
            if (!vence.isAfter(agora)) {
                avisos.add(banco + ": a autorização do Open Finance venceu em " + dia
                        + ". Renove pelo Meu Pluggy.");
            } else if (vence.isBefore(agora.plus(ANTECEDENCIA_AUTORIZACAO))) {
                avisos.add(banco + ": a autorização do Open Finance vence em " + dia
                        + ". Renove pelo Meu Pluggy antes disso.");
            }
        }

        return new ConexaoBanco(banco, item.status(), item.lastUpdatedAt(), vence, List.copyOf(avisos));
    }
}
