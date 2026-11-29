package dev.alisonsantos.appgastos.seguranca;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.core.AuthenticationException;
import org.springframework.security.web.AuthenticationEntryPoint;
import org.springframework.security.web.access.AccessDeniedHandler;
import org.springframework.stereotype.Component;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.time.Instant;

/**
 * As respostas de erro do Spring Security, no MESMO formato dos outros
 * erros da API (o do ErroResponse).
 *
 * Esses erros acontecem ANTES de chegar no controller (no filtro de
 * segurança), por isso o ApiExceptionHandler não pega: eles precisam
 * deste tratamento à parte.
 *
 * 401: sem token, token inválido ou vencido ("quem é você?")
 * 403: token válido, mas sem permissão ("sei quem é, mas não pode")
 */
@Component
public class RespostasDeSeguranca implements AuthenticationEntryPoint, AccessDeniedHandler {

    @Override
    public void commence(HttpServletRequest request, HttpServletResponse response,
                         AuthenticationException e) throws IOException {
        escrever(response, 401, "Não autorizado",
                "Faça login para acessar (o token está ausente, inválido ou vencido).");
    }

    @Override
    public void handle(HttpServletRequest request, HttpServletResponse response,
                       AccessDeniedException e) throws IOException {
        escrever(response, 403, "Acesso negado", "O seu perfil não tem permissão para isso.");
    }

    private void escrever(HttpServletResponse response, int status, String erro, String mensagem) throws IOException {
        response.setStatus(status);
        response.setContentType("application/json");
        response.setCharacterEncoding(StandardCharsets.UTF_8.name());
        response.getWriter().write("{\"status\":" + status
                + ",\"erro\":\"" + erro + "\""
                + ",\"mensagem\":\"" + mensagem + "\""
                + ",\"instante\":\"" + Instant.now() + "\"}");
    }
}
