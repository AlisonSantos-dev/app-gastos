package dev.alisonsantos.appgastos.usuario;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;
import java.util.Base64;
import java.util.HexFormat;

/**
 * O código aleatório que vai no link do e-mail.
 *
 * GERAR: 32 bytes do SecureRandom (o gerador "de verdade" do Java, próprio
 * para segurança), escritos em Base64 "de URL" (só letras, números, - e _),
 * para caber no link sem precisar codificar nada. São 43 caracteres:
 * impossível de adivinhar.
 *
 * HASH: no banco fica só o SHA-256 do código. Por que não BCrypt, como nas
 * senhas? Porque o BCrypt é lento DE PROPÓSITO, para atrapalhar quem tenta
 * adivinhar senhas curtas. Um código de 43 caracteres aleatórios não dá
 * para adivinhar, então o SHA-256 (rápido) já protege, e permite procurar
 * o link pelo hash direto no banco.
 */
public final class CodigoSeguro {

    private static final SecureRandom ALEATORIO = new SecureRandom();
    private static final int BYTES = 32;

    private CodigoSeguro() {
    }

    public static String gerar() {
        byte[] bytes = new byte[BYTES];
        ALEATORIO.nextBytes(bytes);
        return Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
    }

    /** SHA-256 do código, em hexadecimal (64 caracteres). */
    public static String hash(String codigo) {
        try {
            MessageDigest sha256 = MessageDigest.getInstance("SHA-256");
            byte[] resultado = sha256.digest((codigo == null ? "" : codigo).getBytes(StandardCharsets.UTF_8));
            return HexFormat.of().formatHex(resultado);
        } catch (NoSuchAlgorithmException e) {
            // Todo Java tem SHA-256: isso nunca acontece
            throw new IllegalStateException("SHA-256 indisponível", e);
        }
    }
}
