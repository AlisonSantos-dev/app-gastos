package dev.alisonsantos.appgastos.seguranca;

import dev.alisonsantos.appgastos.TesteDeIntegracao;
import dev.alisonsantos.appgastos.integracao.ApiDeTesteAcesso;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.annotation.AnnotatedElementUtils;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.method.HandlerMethod;
import org.springframework.web.servlet.mvc.method.RequestMappingInfo;
import org.springframework.web.servlet.mvc.method.annotation.RequestMappingHandlerMapping;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * O "fail-closed" da segurança: nenhum endpoint novo nasce aberto ou sem dono.
 *
 * Duas listas EXPLÍCITAS (as únicas exceções que existem hoje):
 *   PUBLICAS       rotas abertas a qualquer um (login, "esqueci a senha", link do e-mail, health)
 *   SO_LOGADO      rotas para qualquer usuário logado, sem permissão específica (ver a si mesmo, trocar a senha)
 *
 * Todo o resto de /api/** precisa de @PreAuthorize. O teste confere isso de duas formas:
 *   1. por reflexão: cada método mapeado tem @PreAuthorize (ou está numa das listas);
 *   2. de fora, por HTTP: chamar cada rota SEM token dá 401, menos as PUBLICAS.
 * Se alguém abrir uma rota nova (permitAll) ou esquecer a permissão num endpoint, o teste falha.
 */
@DisplayName("Segurança: nenhum endpoint fica aberto ou sem permissão")
class ArquiteturaDeSegurancaIntegracaoTest extends TesteDeIntegracao {

    /** As ÚNICAS rotas públicas do app. Mexer aqui é uma decisão de segurança, que precisa de revisão. */
    private static final Set<String> PUBLICAS = Set.of(
            "POST /api/auth/login",
            "POST /api/auth/esqueci-senha",
            "POST /api/auth/definir-senha",
            "GET /api/auth/link-senha");

    /** Fora do Spring MVC (o Actuator tem o próprio mapeamento): conferidas à parte, abaixo. */
    private static final Set<String> PUBLICAS_FORA_DO_MVC = Set.of("GET /actuator/health");

    /** Qualquer usuário logado, sem permissão específica. */
    private static final Set<String> SO_LOGADO = Set.of(
            "GET /api/auth/eu",
            "POST /api/auth/senha");

    @Value("${local.server.port}")
    private int porta;

    /** O mapeamento dos controllers do app (o Actuator tem outro, com as rotas dele). */
    @Autowired
    @org.springframework.beans.factory.annotation.Qualifier("requestMappingHandlerMapping")
    private RequestMappingHandlerMapping mapeamento;

    @Test
    @DisplayName("Todo método de /api/** tem @PreAuthorize, menos os das listas explícitas")
    void todoEndpointTemPermissao() {
        List<String> semPermissao = new ArrayList<>();
        Set<String> abertosEncontrados = new TreeSet<>();

        for (Map.Entry<RequestMappingInfo, HandlerMethod> entrada : mapeamento.getHandlerMethods().entrySet()) {
            HandlerMethod metodo = entrada.getValue();
            boolean temPermissao = AnnotatedElementUtils.hasAnnotation(metodo.getMethod(), PreAuthorize.class)
                    || AnnotatedElementUtils.hasAnnotation(metodo.getBeanType(), PreAuthorize.class);
            for (String rota : rotas(entrada.getKey())) {
                if (!rota.contains(" /api/")) {
                    continue;
                }
                if (PUBLICAS.contains(rota) || SO_LOGADO.contains(rota)) {
                    abertosEncontrados.add(rota);
                    assertThat(temPermissao).as("%s está nas listas de exceção e também tem @PreAuthorize", rota).isFalse();
                } else if (!temPermissao) {
                    semPermissao.add(rota + "  (" + metodo.getBeanType().getSimpleName() + "." + metodo.getMethod().getName() + ")");
                }
            }
        }

        assertThat(semPermissao).as("endpoints de /api/** sem @PreAuthorize").isEmpty();
        // E as listas não têm rota "fantasma" (que já foi removida do código)
        Set<String> esperadas = new TreeSet<>(PUBLICAS);
        esperadas.addAll(SO_LOGADO);
        assertThat(abertosEncontrados).isEqualTo(esperadas);
    }

    @Test
    @DisplayName("De fora: sem token, toda rota de /api/** dá 401, menos as públicas da lista")
    void semTokenDa401() throws Exception {
        ApiDeTesteAcesso api = new ApiDeTesteAcesso(porta);
        List<String> abertasPorEngano = new ArrayList<>();
        int conferidas = 0;

        for (RequestMappingInfo info : mapeamento.getHandlerMethods().keySet()) {
            for (String rota : rotas(info)) {
                if (!rota.contains(" /api/")) {
                    continue;
                }
                String metodo = rota.substring(0, rota.indexOf(' '));
                String caminho = rota.substring(rota.indexOf(' ') + 1).replaceAll("\\{[^}]+}", "1");
                int status = api.enviar(metodo, caminho);
                conferidas++;
                boolean publica = PUBLICAS.contains(rota);
                if (publica && (status == 401 || status == 403)) {
                    abertasPorEngano.add(rota + " deveria ser pública, mas deu " + status);
                } else if (!publica && status != 401) {
                    abertasPorEngano.add(rota + " respondeu " + status + " sem token (esperado 401)");
                }
            }
        }

        assertThat(conferidas).as("rotas conferidas").isGreaterThan(80);
        assertThat(abertasPorEngano).isEmpty();
    }

    @Test
    @DisplayName("Fora do /api: só o health é público; o resto do Actuator e qualquer outro caminho é negado")
    void foraDoApi() throws Exception {
        ApiDeTesteAcesso api = new ApiDeTesteAcesso(porta);
        for (String rota : PUBLICAS_FORA_DO_MVC) {
            assertThat(api.enviar("GET", rota.substring(rota.indexOf(' ') + 1))).as(rota).isEqualTo(200);
        }
        assertThat(api.enviar("GET", "/actuator/env")).isIn(401, 403, 404);
        assertThat(api.enviar("GET", "/qualquer-outra-coisa")).isIn(401, 403);
    }

    /** "GET /api/x" para cada método HTTP e cada caminho do mapeamento. */
    private static List<String> rotas(RequestMappingInfo info) {
        Set<String> caminhos = info.getPathPatternsCondition() == null ? Set.of()
                : info.getPathPatternsCondition().getPatternValues();
        Set<org.springframework.web.bind.annotation.RequestMethod> metodos = info.getMethodsCondition().getMethods();
        List<String> rotas = new ArrayList<>();
        for (String caminho : caminhos) {
            for (var metodo : metodos) {
                rotas.add(metodo.name() + " " + caminho);
            }
        }
        return rotas;
    }
}
