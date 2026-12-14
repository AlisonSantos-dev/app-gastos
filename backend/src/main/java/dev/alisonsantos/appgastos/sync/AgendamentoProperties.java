package dev.alisonsantos.appgastos.sync;

import org.springframework.boot.context.properties.ConfigurationProperties;

import java.time.ZoneId;

/**
 * Configuração do sync automático (bloco "app.sync" do application.yaml).
 *
 * @param automatica  liga/desliga o agendamento (nos testes fica desligado)
 * @param cron        quando rodar. Formato do Spring: segundo minuto hora dia mês dia-da-semana.
 *                    Ex.: "0 30 6,18 * * *" = todo dia às 06:30 e às 18:30.
 * @param fuso        o fuso do cron. O servidor (VPS) costuma estar em UTC;
 *                    com o fuso, "06:30" é 06:30 de Brasília, não do servidor.
 */
@ConfigurationProperties(prefix = "app.sync")
public record AgendamentoProperties(
        boolean automatica,
        String cron,
        ZoneId fuso
) {

    public AgendamentoProperties {
        if (cron == null || cron.isBlank()) {
            cron = "0 30 6,18 * * *";
        }
        if (fuso == null) {
            fuso = ZoneId.of("America/Sao_Paulo");
        }
    }
}
