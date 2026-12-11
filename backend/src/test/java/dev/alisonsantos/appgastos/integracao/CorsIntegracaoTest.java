package dev.alisonsantos.appgastos.integracao;

import dev.alisonsantos.appgastos.TesteDeIntegracao;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Value;

import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Testa o CORS fazendo o que o navegador faz: mandar o cabeçalho Origin
 * e a "pergunta" OPTIONS (preflight) antes da chamada de verdade.
 */
@DisplayName("CORS: quem pode chamar a API pelo navegador")
class CorsIntegracaoTest extends TesteDeIntegracao {

    private static final String FRONTEND = "http://localhost:4200";
    private static final String OUTRO_SITE = "https://site-qualquer.com";

    @Value("${local.server.port}")
    private int porta;

    private final HttpClient http = HttpClient.newHttpClient();

    @Test
    @DisplayName("O frontend pode perguntar se pode chamar a API com token")
    void frontendPodePerguntar() throws Exception {
        HttpResponse<String> resposta = perguntar(FRONTEND);

        assertThat(resposta.statusCode()).isEqualTo(200);
        assertThat(resposta.headers().firstValue("Access-Control-Allow-Origin")).hasValue(FRONTEND);
        assertThat(resposta.headers().firstValue("Access-Control-Allow-Methods").orElse(""))
                .contains("GET");
    }

    @Test
    @DisplayName("Outro site não pode chamar a API")
    void outroSiteEhRecusado() throws Exception {
        HttpResponse<String> resposta = perguntar(OUTRO_SITE);

        assertThat(resposta.statusCode()).isEqualTo(403);
        assertThat(resposta.headers().firstValue("Access-Control-Allow-Origin")).isEmpty();
    }

    @Test
    @DisplayName("O login vindo do frontend recebe a liberação do CORS na resposta")
    void loginDoFrontend() throws Exception {
        String corpo = """
                {"email":"%s","senha":"%s"}""".formatted(ADMIN_EMAIL, ADMIN_SENHA);
        HttpRequest requisicao = HttpRequest.newBuilder(uri("/api/auth/login"))
                .header("Origin", FRONTEND)
                .header("Content-Type", "application/json")
                .POST(HttpRequest.BodyPublishers.ofString(corpo))
                .build();

        HttpResponse<String> resposta = http.send(requisicao, HttpResponse.BodyHandlers.ofString());

        assertThat(resposta.statusCode()).isEqualTo(200);
        assertThat(resposta.headers().firstValue("Access-Control-Allow-Origin")).hasValue(FRONTEND);
    }

    /** A "pergunta" do navegador: posso fazer GET /api/transacoes com o cabeçalho Authorization? */
    private HttpResponse<String> perguntar(String origem) throws IOException, InterruptedException {
        HttpRequest requisicao = HttpRequest.newBuilder(uri("/api/transacoes"))
                .header("Origin", origem)
                .header("Access-Control-Request-Method", "GET")
                .header("Access-Control-Request-Headers", "authorization")
                .method("OPTIONS", HttpRequest.BodyPublishers.noBody())
                .build();
        return http.send(requisicao, HttpResponse.BodyHandlers.ofString());
    }

    private URI uri(String caminho) {
        return URI.create("http://localhost:" + porta + caminho);
    }
}
