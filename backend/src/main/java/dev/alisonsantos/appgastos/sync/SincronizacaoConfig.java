package dev.alisonsantos.appgastos.sync;

import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Configuration;

/** Liga a leitura do bloco "app.sync" do application.yaml (AgendamentoProperties). */
@Configuration
@EnableConfigurationProperties(AgendamentoProperties.class)
public class SincronizacaoConfig {
}
