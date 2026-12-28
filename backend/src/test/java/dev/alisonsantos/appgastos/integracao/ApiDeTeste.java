package dev.alisonsantos.appgastos.integracao;

import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Um cliente HTTP pequeno para os testes de integração: faz as chamadas reais à API
 * (o app sobe de verdade, numa porta livre) e devolve o status e o corpo.
 */
final class ApiDeTeste {

    record Resposta(int status, String corpo) {

        /** O primeiro número "id" da resposta (para pegar o id do que acabou de ser criado). */
        long id() {
            return Long.parseLong(extrair(corpo, "\"id\"\\s*:\\s*(\\d+)"));
        }
    }

    private final HttpClient http = HttpClient.newHttpClient();
    private final int porta;

    ApiDeTeste(int porta) {
        this.porta = porta;
    }

    /** Faz o login e devolve só o token. */
    String token(String email, String senha) throws Exception {
        Resposta r = enviar("POST", "/api/auth/login",
                "{\"email\": \"" + email + "\", \"senha\": \"" + senha + "\"}", null);
        if (r.status() != 200) {
            throw new IllegalStateException("Login de " + email + " falhou: " + r.status() + " " + r.corpo());
        }
        return extrair(r.corpo(), "\"token\"\\s*:\\s*\"([^\"]+)\"");
    }

    Resposta get(String caminho, String token) throws Exception {
        return enviar("GET", caminho, null, token);
    }

    Resposta post(String caminho, String corpo, String token) throws Exception {
        return enviar("POST", caminho, corpo, token);
    }

    Resposta put(String caminho, String corpo, String token) throws Exception {
        return enviar("PUT", caminho, corpo, token);
    }

    Resposta delete(String caminho, String token) throws Exception {
        return enviar("DELETE", caminho, null, token);
    }

    Resposta enviar(String metodo, String caminho, String corpo, String token) throws IOException, InterruptedException {
        HttpRequest.Builder builder = HttpRequest.newBuilder(URI.create("http://localhost:" + porta + caminho))
                .header("Content-Type", "application/json")
                .method(metodo, corpo == null
                        ? HttpRequest.BodyPublishers.noBody()
                        : HttpRequest.BodyPublishers.ofString(corpo, StandardCharsets.UTF_8));
        if (token != null) {
            builder.header("Authorization", "Bearer " + token);
        }
        HttpResponse<String> resposta = http.send(builder.build(), HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8));
        return new Resposta(resposta.statusCode(), resposta.body());
    }

    static String extrair(String texto, String regex) {
        Matcher m = Pattern.compile(regex).matcher(texto);
        if (!m.find()) {
            throw new IllegalStateException("Não achei " + regex + " em: " + texto);
        }
        return m.group(1);
    }
}
