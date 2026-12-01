package dev.alisonsantos.appgastos;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/**
 * O teste mais básico: o app inteiro sobe sem erro (todas as configurações,
 * todas as migrations, todos os componentes).
 *
 * Agora ele usa o banco descartável do TesteDeIntegracao, e não mais o seu
 * banco de verdade.
 */
@DisplayName("O app sobe")
class AppGastosApiApplicationTests extends TesteDeIntegracao {

    @Test
    @DisplayName("O contexto inteiro carrega, com todas as migrations")
    void contextLoads() {
    }
}
