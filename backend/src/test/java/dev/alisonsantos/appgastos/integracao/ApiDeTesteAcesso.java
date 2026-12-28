package dev.alisonsantos.appgastos.integracao;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;

/**
 * Faz uma chamada SEM token e devolve só o status. Existe para o teste de arquitetura
 * de segurança (que fica em outro pacote, por isso esta classe é pública).
 */
public final class ApiDeTesteAcesso {

    private final HttpClient http = HttpClient.newHttpClient();
    private final int porta;

    public ApiDeTesteAcesso(int porta) {
        this.porta = porta;
    }

    public int enviar(String metodo, String caminho) throws Exception {
        HttpRequest requisicao = HttpRequest.newBuilder(URI.create("http://localhost:" + porta + caminho))
                .header("Content-Type", "application/json")
                .method(metodo, HttpRequest.BodyPublishers.noBody())
                .build();
        return http.send(requisicao, HttpResponse.BodyHandlers.discarding()).statusCode();
    }
}
