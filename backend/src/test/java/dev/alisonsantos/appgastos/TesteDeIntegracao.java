package dev.alisonsantos.appgastos;

import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.testcontainers.postgresql.PostgreSQLContainer;

/**
 * A base de todos os testes que sobem o app inteiro.
 *
 * TESTCONTAINERS: em vez do seu banco de verdade, os testes usam um
 * Postgres DESCARTÁVEL, criado no Docker só para eles. Ele sobe uma vez
 * (na primeira classe de teste que precisar), recebe todas as migrations
 * do Flyway, e é jogado fora quando os testes terminam. Os seus dados
 * nunca são tocados.
 *
 * "static" + "static { start(); }": o MESMO container serve todas as
 * classes de teste (o padrão "singleton container"). Subir um Postgres
 * leva alguns segundos; fazer isso uma vez só deixa os testes rápidos.
 *
 * @DynamicPropertySource: troca as configurações do app só durante os
 * testes: o banco passa a ser o do container, e os segredos do .env viram
 * valores de teste (assim os testes rodam até onde não existe .env, como
 * no GitHub Actions).
 *
 * RANDOM_PORT: o app sobe de verdade, numa porta livre qualquer, e os
 * testes fazem requisições HTTP reais para ele, como o Postman faz.
 */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
public abstract class TesteDeIntegracao {

    protected static final String ADMIN_EMAIL = "admin@teste.com";
    protected static final String ADMIN_SENHA = "SenhaAdmin123";

    static final PostgreSQLContainer POSTGRES = new PostgreSQLContainer("postgres:17-alpine");

    static {
        POSTGRES.start();
    }

    @DynamicPropertySource
    static void configuracoesDeTeste(DynamicPropertyRegistry registro) {
        // O banco descartável
        registro.add("spring.datasource.url", POSTGRES::getJdbcUrl);
        registro.add("spring.datasource.username", POSTGRES::getUsername);
        registro.add("spring.datasource.password", POSTGRES::getPassword);

        // Segredos de teste (nunca os de verdade)
        registro.add("app.seguranca.jwt-segredo", () -> "segredo-somente-para-testes-com-mais-de-32-caracteres");
        registro.add("app.seguranca.admin-email", () -> ADMIN_EMAIL);
        registro.add("app.seguranca.admin-senha", () -> ADMIN_SENHA);

        // A Pluggy não é chamada nos testes
        registro.add("pluggy.client-id", () -> "teste");
        registro.add("pluggy.client-secret", () -> "teste");
        registro.add("pluggy.item-ids", () -> "");

        // O sync automático fica desligado nos testes
        registro.add("app.sync.automatica", () -> "false");

        // Os testes nunca mandam e-mail de verdade, mesmo com o MAIL_* no .env
        registro.add("spring.mail.host", () -> "");
    }
}
