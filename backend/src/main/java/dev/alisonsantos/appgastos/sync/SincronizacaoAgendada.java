package dev.alisonsantos.appgastos.sync;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.autoconfigure.condition.ConditionalOnBooleanProperty;
import org.springframework.context.annotation.Configuration;
import org.springframework.scheduling.annotation.EnableScheduling;
import org.springframework.scheduling.annotation.Scheduled;

/**
 * O sync automático: roda sozinho nos horários do app.sync.cron
 * (padrão: todo dia às 06:30 e às 18:30, horário de Brasília).
 *
 * @EnableScheduling: liga o "relógio" do Spring, que chama os métodos
 * com @Scheduled na hora marcada. É parecido com o cron do Linux, mas
 * dentro do próprio app: nada para instalar no servidor.
 *
 * @ConditionalOnBooleanProperty: esta classe só existe se
 * app.sync.automatica = true. Nos testes ela fica desligada, para não
 * tentar falar com a Pluggy de verdade.
 *
 * Por que duas vezes por dia? A Pluggy atualiza os dados do banco
 * aproximadamente uma vez por dia, em horários que variam. Rodando de
 * manhã e no fim da tarde, o app pega a atualização do dia sem demorar.
 */
@Configuration
@EnableScheduling
@ConditionalOnBooleanProperty(name = "app.sync.automatica", matchIfMissing = true)
public class SincronizacaoAgendada {

    private static final Logger log = LoggerFactory.getLogger(SincronizacaoAgendada.class);

    private final SincronizacaoService sincronizacaoService;

    public SincronizacaoAgendada(SincronizacaoService sincronizacaoService) {
        this.sincronizacaoService = sincronizacaoService;
    }

    @Scheduled(cron = "${app.sync.cron:0 30 6,18 * * *}", zone = "${app.sync.fuso:America/Sao_Paulo}")
    public void sincronizarNoHorario() {
        log.info("Sync automático: começando");
        try {
            sincronizacaoService.sincronizar(OrigemSincronizacao.AGENDADA);
        } catch (IllegalStateException e) {
            // Alguém apertou "Sincronizar agora" no mesmo minuto: não precisa rodar de novo
            log.info("Sync automático: pulado, já tinha uma sincronização rodando");
        } catch (RuntimeException e) {
            // Nunca deixa um erro escapar: o agendador seguiria, mas o log ficaria confuso
            log.error("Sync automático: falhou", e);
        }
    }
}
