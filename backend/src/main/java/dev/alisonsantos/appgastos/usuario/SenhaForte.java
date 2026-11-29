package dev.alisonsantos.appgastos.usuario;

import dev.alisonsantos.appgastos.comum.RegraNegocioException;

/**
 * As regras mínimas de uma senha.
 *
 * Pelo menos 8 caracteres, com letras e números. Não é o máximo de
 * exigência, mas evita as senhas fáceis demais ("12345678", "senha").
 */
public final class SenhaForte {

    static final int TAMANHO_MINIMO = 8;
    static final int TAMANHO_MAXIMO = 72; // limite do BCrypt

    private SenhaForte() {
    }

    public static void validar(String senha) {
        if (senha == null || senha.length() < TAMANHO_MINIMO) {
            throw new RegraNegocioException("A senha precisa ter pelo menos " + TAMANHO_MINIMO + " caracteres.");
        }
        if (senha.length() > TAMANHO_MAXIMO) {
            throw new RegraNegocioException("A senha pode ter no máximo " + TAMANHO_MAXIMO + " caracteres.");
        }
        if (senha.chars().noneMatch(Character::isLetter) || senha.chars().noneMatch(Character::isDigit)) {
            throw new RegraNegocioException("A senha precisa ter letras e números.");
        }
    }
}
