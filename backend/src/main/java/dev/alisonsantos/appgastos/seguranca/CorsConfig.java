package dev.alisonsantos.appgastos.seguranca;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.web.cors.CorsConfiguration;
import org.springframework.web.cors.CorsConfigurationSource;
import org.springframework.web.cors.UrlBasedCorsConfigurationSource;

import java.time.Duration;
import java.util.List;

/**
 * CORS (Cross-Origin Resource Sharing): quem pode chamar a API pelo navegador.
 *
 * O PROBLEMA: o navegador considera "origens diferentes" qualquer diferença
 * de protocolo, endereço ou PORTA. O frontend roda em http://localhost:4200
 * e a API em http://localhost:8080, então, para o navegador, são sites
 * diferentes. Por segurança, ele BLOQUEIA a resposta, a não ser que a API
 * diga explicitamente "eu aceito chamadas vindas dessa origem".
 *
 * COMO FUNCIONA: antes de um POST com JSON ou de qualquer chamada com o
 * cabeçalho Authorization, o navegador manda uma "pergunta" (uma requisição
 * OPTIONS, chamada de preflight): "a origem X pode usar o método Y com os
 * cabeçalhos Z?". A API responde com os cabeçalhos Access-Control-Allow-*,
 * e só então o navegador faz a chamada de verdade.
 *
 * IMPORTANTE: o CORS protege quem usa o NAVEGADOR. Postman, PowerShell e
 * os testes não são navegadores, por isso nunca deram esse erro. Quem
 * protege a API de verdade continua sendo o token (Spring Security).
 */
@Configuration
public class CorsConfig {

    @Bean
    public CorsConfigurationSource corsConfigurationSource(
            // "a,b,c" no application.yaml vira uma lista com 3 origens
            @Value("${app.cors.origens}") List<String> origens) {

        CorsConfiguration config = new CorsConfiguration();
        // Só as origens listadas (nunca "*": qualquer site poderia chamar a API)
        config.setAllowedOrigins(origens);
        config.setAllowedMethods(List.of("GET", "POST", "PUT", "PATCH", "DELETE", "OPTIONS"));
        // Os cabeçalhos que o frontend envia: o token e o tipo do corpo (JSON)
        config.setAllowedHeaders(List.of("Authorization", "Content-Type"));
        // O token vai no cabeçalho, não em cookie: não precisamos de credenciais
        config.setAllowCredentials(false);
        // O navegador guarda a resposta da "pergunta" por 1 hora (menos OPTIONS)
        config.setMaxAge(Duration.ofHours(1));

        UrlBasedCorsConfigurationSource origem = new UrlBasedCorsConfigurationSource();
        origem.registerCorsConfiguration("/api/**", config);
        return origem;
    }
}
