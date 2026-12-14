package dev.alisonsantos.appgastos.sync;

import java.time.Instant;
import java.util.List;

/**
 * GET /api/sync/ultima : o que o início do app mostra sobre a sincronização.
 *
 * @param ultima              a sincronização mais recente (null se nunca rodou)
 * @param automaticaLigada    se o agendamento está ligado
 * @param proximaAgendada     quando roda a próxima automática (null se desligada)
 */
public record UltimaSincronizacaoResponse(
        Execucao ultima,
        boolean automaticaLigada,
        Instant proximaAgendada
) {

    public record Execucao(
            OrigemSincronizacao origem,
            Instant inicio,
            Instant fim,
            int transacoesNovas,
            int faturasNovas,
            int pendentesSubstituidas,
            int pendentesRemovidas,
            List<String> erros,
            List<String> avisos
    ) {
        static Execucao de(ExecucaoSincronizacao e) {
            return new Execucao(e.getOrigem(), e.getInicio(), e.getFim(), e.getTransacoesNovas(),
                    e.getFaturasNovas(), e.getPendentesSubstituidas(), e.getPendentesRemovidas(),
                    e.getErros(), e.getAvisos());
        }
    }
}
