package dev.alisonsantos.appgastos.usuario;

import java.time.Instant;

/**
 * Resposta do POST /api/usuarios/{id}/convite.
 *
 * @param enviado  se o e-mail saiu (false = não configurado ou o servidor recusou)
 * @param link     o link do convite, para copiar e mandar por outro caminho se precisar
 * @param mensagem o que a tela mostra
 */
public record ConviteResponse(String email, boolean enviado, String link, Instant expiraEm, String mensagem) {
}
