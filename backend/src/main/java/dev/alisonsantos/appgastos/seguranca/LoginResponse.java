package dev.alisonsantos.appgastos.seguranca;

import dev.alisonsantos.appgastos.usuario.UsuarioResponse;

import java.time.Instant;

/**
 * A resposta do login.
 *
 * @param token    o JWT: vai no cabeçalho de todas as próximas requisições
 *                 (Authorization: Bearer <token>)
 * @param tipo     sempre "Bearer"
 * @param expiraEm quando ele deixa de valer (aí, é só fazer login de novo)
 */
public record LoginResponse(String token, String tipo, Instant expiraEm, UsuarioResponse usuario) {
}
