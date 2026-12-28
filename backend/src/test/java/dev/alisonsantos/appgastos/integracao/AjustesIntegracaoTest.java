package dev.alisonsantos.appgastos.integracao;

import dev.alisonsantos.appgastos.TesteDeIntegracao;
import dev.alisonsantos.appgastos.acesso.PerfilAcessoRepository;
import dev.alisonsantos.appgastos.conta.Conta;
import dev.alisonsantos.appgastos.conta.ContaRepository;
import dev.alisonsantos.appgastos.conta.TipoConta;
import dev.alisonsantos.appgastos.pessoa.Pessoa;
import dev.alisonsantos.appgastos.pessoa.PessoaRepository;
import dev.alisonsantos.appgastos.pessoa.TipoPessoa;
import dev.alisonsantos.appgastos.transacao.OrigemDescricao;
import dev.alisonsantos.appgastos.transacao.OrigemPessoa;
import dev.alisonsantos.appgastos.transacao.StatusTransacao;
import dev.alisonsantos.appgastos.transacao.TipoMovimento;
import dev.alisonsantos.appgastos.transacao.Transacao;
import dev.alisonsantos.appgastos.transacao.TransacaoRepository;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestInstance;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;

import java.io.IOException;
import java.math.BigDecimal;
import java.net.URI;
import java.net.URLEncoder;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Os ajustes da Etapa 30, de ponta a ponta: o filtro de texto e por pessoa
 * das transações, o pessoaId na resposta, reativar regra e trocar o e-mail
 * de um login.
 */
@DisplayName("Ajustes: filtros, regras e e-mail do login")
@TestInstance(TestInstance.Lifecycle.PER_CLASS)
class AjustesIntegracaoTest extends TesteDeIntegracao {

    @Value("${local.server.port}")
    private int porta;

    @Autowired private PessoaRepository pessoaRepository;
    @Autowired private PerfilAcessoRepository perfilRepository;
    @Autowired private ContaRepository contaRepository;
    @Autowired private TransacaoRepository transacaoRepository;

    private final HttpClient http = HttpClient.newHttpClient();
    private String tokenAdmin;
    private Pessoa dona;

    @BeforeAll
    void preparar() throws Exception {
        dona = pessoaRepository.save(new Pessoa("Dona Ajustes", TipoPessoa.PESSOA));
        Conta conta = contaRepository.save(new Conta("Banco Ajustes", "Cartão Ajustes", TipoConta.CARTAO_CREDITO));

        Transacao sofa = new Transacao("ajustes-sofa", conta, Instant.parse("2026-11-20T15:00:00Z"),
                new BigDecimal("1200.00"), "MAGAZINE XYZ 1/10", TipoMovimento.DEBITO, StatusTransacao.CONFIRMADA);
        sofa.definirDescricao("Sofá novo da sala", OrigemDescricao.MANUAL);
        sofa.definirPessoa(dona, OrigemPessoa.MANUAL);
        transacaoRepository.save(sofa);

        tokenAdmin = extrair(post("/api/auth/login", null,
                "{\"email\": \"" + ADMIN_EMAIL + "\", \"senha\": \"" + ADMIN_SENHA + "\"}").corpo(),
                "\"token\"\\s*:\\s*\"([^\"]+)\"");
    }

    @Test
    @DisplayName("O filtro de texto acha pelo nome que você deu, e não só pela descrição do banco")
    void filtroPeloNomeDado() throws Exception {
        Resposta resposta = get("/api/transacoes?texto=" + URLEncoder.encode("sofá novo", StandardCharsets.UTF_8));

        assertThat(resposta.status()).isEqualTo(200);
        assertThat(resposta.corpo()).contains("Sofá novo da sala").contains("MAGAZINE XYZ");
    }

    @Test
    @DisplayName("Filtro por pessoa, e o pessoaId vem na resposta")
    void filtroPorPessoa() throws Exception {
        Resposta resposta = get("/api/transacoes?pessoaId=" + dona.getId());

        assertThat(resposta.status()).isEqualTo(200);
        assertThat(resposta.corpo()).contains("Sofá novo da sala").contains("\"pessoaId\":" + dona.getId());
    }

    @Test
    @DisplayName("Regra desativada pode ser reativada")
    void reativarRegra() throws Exception {
        Resposta criada = post("/api/regras", tokenAdmin, """
                {"tipoChave": "DESCRICAO_CONTEM", "valorChave": "REGRA REATIVAR", "categoria": "Teste"}""");
        assertThat(criada.status()).isEqualTo(201);
        String id = extrair(criada.corpo(), "\"id\"\\s*:\\s*(\\d+)");

        assertThat(delete("/api/regras/" + id).status()).isEqualTo(204);

        Resposta reativada = post("/api/regras/" + id + "/reativar", tokenAdmin, "");
        assertThat(reativada.status()).isEqualTo(200);
        assertThat(reativada.corpo()).contains("\"ativa\":true");
    }

    @Test
    @DisplayName("Trocar o e-mail de um login: e-mail repetido é recusado; o novo passa a valer no login")
    void trocarEmail() throws Exception {
        Resposta criado = post("/api/usuarios", tokenAdmin, """
                {"email": "errado@teste.com", "senha": "SenhaTroca123", "perfilId": %d}""".formatted(
                perfilRepository.findByNomeIgnoreCase("Administrador").orElseThrow().getId()));
        assertThat(criado.status()).isEqualTo(201);
        String id = extrair(criado.corpo(), "\"id\"\\s*:\\s*(\\d+)");

        // O e-mail do administrador já existe
        assertThat(put("/api/usuarios/" + id + "/email", "{\"email\": \"" + ADMIN_EMAIL + "\"}").status())
                .isEqualTo(422);

        Resposta trocado = put("/api/usuarios/" + id + "/email", "{\"email\": \"Certo@Teste.com\"}");
        assertThat(trocado.status()).isEqualTo(200);
        assertThat(trocado.corpo()).contains("certo@teste.com");

        assertThat(post("/api/auth/login", null,
                "{\"email\": \"certo@teste.com\", \"senha\": \"SenhaTroca123\"}").status()).isEqualTo(200);
    }

    // ------------------------------------------------------------------

    private record Resposta(int status, String corpo) {
    }

    private static String extrair(String texto, String regex) {
        Matcher m = Pattern.compile(regex).matcher(texto);
        assertThat(m.find()).as("procurando %s em %s", regex, texto).isTrue();
        return m.group(1);
    }

    private Resposta get(String caminho) throws IOException, InterruptedException {
        return enviar(requisicao(caminho, tokenAdmin).GET());
    }

    private Resposta delete(String caminho) throws IOException, InterruptedException {
        return enviar(requisicao(caminho, tokenAdmin).DELETE());
    }

    private Resposta post(String caminho, String token, String corpo) throws IOException, InterruptedException {
        return enviar(requisicao(caminho, token)
                .header("Content-Type", "application/json")
                .POST(HttpRequest.BodyPublishers.ofString(corpo, StandardCharsets.UTF_8)));
    }

    private Resposta put(String caminho, String corpo) throws IOException, InterruptedException {
        return enviar(requisicao(caminho, tokenAdmin)
                .header("Content-Type", "application/json")
                .PUT(HttpRequest.BodyPublishers.ofString(corpo, StandardCharsets.UTF_8)));
    }

    private HttpRequest.Builder requisicao(String caminho, String token) {
        HttpRequest.Builder builder = HttpRequest.newBuilder(URI.create("http://localhost:" + porta + caminho));
        if (token != null) {
            builder.header("Authorization", "Bearer " + token);
        }
        return builder;
    }

    private Resposta enviar(HttpRequest.Builder builder) throws IOException, InterruptedException {
        HttpResponse<String> resposta = http.send(builder.build(), HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8));
        return new Resposta(resposta.statusCode(), resposta.body());
    }
}
