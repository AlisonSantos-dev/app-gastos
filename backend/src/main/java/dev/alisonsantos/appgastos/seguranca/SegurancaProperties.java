package dev.alisonsantos.appgastos.seguranca;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.validation.annotation.Validated;

import java.time.Duration;

/**
 * As configurações de segurança (application.yaml → app.seguranca).
 *
 * @param jwtSegredo     a chave que assina os tokens (JWT_SECRET no .env)
 * @param tokenValidade  quanto tempo o login vale
 * @param adminEmail     o primeiro administrador (só usado se não houver nenhum usuário)
 * @param adminSenha     a senha dele (idem)
 */
@Validated
@ConfigurationProperties(prefix = "app.seguranca")
public record SegurancaProperties(

        @NotBlank(message = "JWT_SECRET não foi definido no .env")
        String jwtSegredo,

        @NotNull
        Duration tokenValidade,

        String adminEmail,

        String adminSenha
) {

    /** Esconde os segredos caso o objeto apareça num log. */
    @Override
    public String toString() {
        return "SegurancaProperties[jwtSegredo=***, tokenValidade=" + tokenValidade
                + ", adminEmail=" + adminEmail + ", adminSenha=***]";
    }
}
