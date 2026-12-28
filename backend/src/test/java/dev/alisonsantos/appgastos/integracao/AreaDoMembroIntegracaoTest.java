package dev.alisonsantos.appgastos.integracao;

import dev.alisonsantos.appgastos.TesteDeIntegracao;
import dev.alisonsantos.appgastos.acesso.PerfilAcessoRepository;
import dev.alisonsantos.appgastos.contafixa.ContaFixa;
import dev.alisonsantos.appgastos.contafixa.ContaFixaMes;
import dev.alisonsantos.appgastos.contafixa.ContaFixaMesRepository;
import dev.alisonsantos.appgastos.contafixa.ContaFixaRepository;
import dev.alisonsantos.appgastos.contafixa.GrupoVisivel;
import dev.alisonsantos.appgastos.contafixa.GrupoVisivelRepository;
import dev.alisonsantos.appgastos.fechamento.Fechamento;
import dev.alisonsantos.appgastos.fechamento.FechamentoRepository;
import dev.alisonsantos.appgastos.fechamento.LinhaFechamento;
import dev.alisonsantos.appgastos.fechamento.OrigemItem;
import dev.alisonsantos.appgastos.pessoa.Pessoa;
import dev.alisonsantos.appgastos.pessoa.PessoaRepository;
import dev.alisonsantos.appgastos.pessoa.TipoPessoa;
import dev.alisonsantos.appgastos.usuario.Usuario;
import dev.alisonsantos.appgastos.usuario.UsuarioRepository;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestInstance;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.security.crypto.password.PasswordEncoder;

import java.io.IOException;
import java.math.BigDecimal;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.time.YearMonth;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Os testes de segurança de ponta a ponta: os mesmos que você fez no
 * Postman nas Etapas 19 e 20, agora automáticos.
 *
 * O app sobe de verdade (com o banco descartável), e os testes fazem
 * requisições HTTP reais, com e sem token, como o Postman.
 *
 * @TestInstance(PER_CLASS): a classe é criada uma vez só, então o
 * @BeforeAll pode preparar os dados (pessoas, usuários, um mês publicado)
 * uma vez, para todos os testes.
 */
@DisplayName("Segurança de ponta a ponta")
@TestInstance(TestInstance.Lifecycle.PER_CLASS)
class AreaDoMembroIntegracaoTest extends TesteDeIntegracao {

    private static final YearMonth NOVEMBRO = YearMonth.of(2026, 11);
    private static final String GABI_EMAIL = "gabriella@teste.com";
    private static final String GABI_SENHA = "SenhaGabi123";
    private static final String NELSON_EMAIL = "nelson@teste.com";
    private static final String NELSON_SENHA = "SenhaNelson123";

    @Value("${local.server.port}")
    private int porta;

    @Autowired private PessoaRepository pessoaRepository;
    @Autowired private PerfilAcessoRepository perfilRepository;
    @Autowired private UsuarioRepository usuarioRepository;
    @Autowired private FechamentoRepository fechamentoRepository;
    @Autowired private ContaFixaRepository contaFixaRepository;
    @Autowired private ContaFixaMesRepository contaFixaMesRepository;
    @Autowired private GrupoVisivelRepository grupoVisivelRepository;
    @Autowired private PasswordEncoder passwordEncoder;

    private final HttpClient http = HttpClient.newHttpClient();

    private Pessoa marlene;
    private Long idUsuarioNelson;
    private String tokenAdmin;
    private String tokenGabi;

    /**
     * Um mundo pequeno, parecido com o seu: a Gabriella, a Marlene e o
     * Nelson, novembro publicado com uma compra de cada, e as contas
     * fixas da "Nossa casa" (liberada para a Gabriella) e da "Casa dos pais".
     */
    @BeforeAll
    void prepararDados() throws Exception {
        Pessoa alison = pessoaRepository.save(new Pessoa("Alison", TipoPessoa.PESSOA));
        Pessoa gabriella = pessoaRepository.save(new Pessoa("Gabriella", TipoPessoa.PESSOA));
        marlene = pessoaRepository.save(new Pessoa("Marlene", TipoPessoa.PESSOA));
        Pessoa nelson = pessoaRepository.save(new Pessoa("Nelson", TipoPessoa.PESSOA));

        usuarioRepository.save(new Usuario(GABI_EMAIL, passwordEncoder.encode(GABI_SENHA), perfilMembro(), gabriella));
        idUsuarioNelson = usuarioRepository.save(
                new Usuario(NELSON_EMAIL, passwordEncoder.encode(NELSON_SENHA), perfilMembro(), nelson)).getId();

        fechamentoRepository.save(new Fechamento(NOVEMBRO, List.of(
                linha(gabriella, OrigemItem.CARTAO, 1001L, "Compra da Gabriella", "100.00"),
                linha(marlene, OrigemItem.CARTAO, 1002L, "Compra da Marlene", "50.00"),
                linha(nelson, OrigemItem.CONTA_FIXA, null, "Financiamento Caixa", "279.15"))));

        ContaFixa copel = new ContaFixa("Copel", 10, YearMonth.of(2026, 1));
        copel.setGrupo("Nossa casa");
        copel.definirDestino(alison, null);
        ContaFixa sanepar = new ContaFixa("Sanepar", 17, YearMonth.of(2026, 1));
        sanepar.setGrupo("Casa dos pais");
        sanepar.definirDestino(marlene, null);
        contaFixaRepository.saveAll(List.of(copel, sanepar));
        contaFixaMesRepository.save(new ContaFixaMes(copel, NOVEMBRO, new BigDecimal("181.73")));
        contaFixaMesRepository.save(new ContaFixaMes(sanepar, NOVEMBRO, new BigDecimal("89.43")));
        grupoVisivelRepository.save(new GrupoVisivel("Nossa casa", gabriella));

        tokenAdmin = login(ADMIN_EMAIL, ADMIN_SENHA);
        tokenGabi = login(GABI_EMAIL, GABI_SENHA);
    }

    // ------------------------------------------------------------------
    // Sem login
    // ------------------------------------------------------------------

    @Test
    @DisplayName("Sem token, a API responde 401")
    void semToken() throws Exception {
        Resposta resposta = get("/api/pessoas", null);

        assertThat(resposta.status()).isEqualTo(401);
        assertThat(resposta.corpo()).contains("Não autorizado");
    }

    @Test
    @DisplayName("O /actuator/health continua aberto")
    void healthAberto() throws Exception {
        assertThat(get("/actuator/health", null).status()).isEqualTo(200);
    }

    @Test
    @DisplayName("Um token alterado (falsificado) é recusado")
    void tokenFalsificado() throws Exception {
        assertThat(get("/api/eu/meses", tokenGabi + "x").status()).isEqualTo(401);
    }

    // ------------------------------------------------------------------
    // Login
    // ------------------------------------------------------------------

    @Test
    @DisplayName("Senha errada e e-mail inexistente dão a MESMA resposta")
    void loginErrado() throws Exception {
        Resposta senhaErrada = post("/api/auth/login", null, corpoLogin(GABI_EMAIL, "SenhaErrada999"));
        Resposta emailInexistente = post("/api/auth/login", null, corpoLogin("naoexiste@teste.com", "Qualquer123"));

        assertThat(senhaErrada.status()).isEqualTo(401);
        assertThat(emailInexistente.status()).isEqualTo(401);
        assertThat(senhaErrada.corpo()).contains("E-mail ou senha inválidos.");
        assertThat(emailInexistente.corpo()).contains("E-mail ou senha inválidos.");
    }

    @Test
    @DisplayName("Depois de 5 senhas erradas, o login fica bloqueado (429)")
    void forcaBruta() throws Exception {
        for (int i = 0; i < 5; i++) {
            assertThat(post("/api/auth/login", null, corpoLogin("robo@teste.com", "Tentativa" + i)).status())
                    .isEqualTo(401);
        }
        assertThat(post("/api/auth/login", null, corpoLogin("robo@teste.com", "Tentativa6")).status())
                .isEqualTo(429);
    }

    // ------------------------------------------------------------------
    // Perfis
    // ------------------------------------------------------------------

    @Test
    @DisplayName("O admin acessa as rotas de administração")
    void adminAcessa() throws Exception {
        Resposta resposta = get("/api/pessoas", tokenAdmin);

        assertThat(resposta.status()).isEqualTo(200);
        assertThat(resposta.corpo()).contains("Gabriella");
    }

    @ParameterizedTest(name = "O membro leva 403 em {0}")
    @ValueSource(strings = {"/api/pessoas", "/api/transacoes", "/api/fechamentos/2026-11",
            "/api/usuarios", "/api/contestacoes", "/api/caixa"})
    void membroBarradoNasRotasDeAdmin(String rota) throws Exception {
        assertThat(get(rota, tokenGabi).status()).isEqualTo(403);
    }

    // ------------------------------------------------------------------
    // A área do membro
    // ------------------------------------------------------------------

    @Test
    @DisplayName("A Gabriella vê o mês publicado dela, pendente de pagamento")
    void membroVeOsMeses() throws Exception {
        Resposta resposta = get("/api/eu/meses", tokenGabi);

        assertThat(resposta.status()).isEqualTo(200);
        assertThat(resposta.corpo()).contains("2026-11").contains("PENDENTE");
    }

    @Test
    @DisplayName("No detalhe do mês, só aparecem as linhas DELA")
    void soAsLinhasDela() throws Exception {
        Resposta resposta = get("/api/eu/meses/2026-11", tokenGabi);

        assertThat(resposta.status()).isEqualTo(200);
        assertThat(resposta.corpo())
                .contains("Compra da Gabriella")
                .doesNotContain("Compra da Marlene")
                .doesNotContain("Financiamento Caixa");
    }

    @Test
    @DisplayName("Mandar o id de outra pessoa na URL não adianta (proteção contra IDOR)")
    void idorNaoFunciona() throws Exception {
        Resposta resposta = get("/api/eu/meses/2026-11?pessoaId=" + marlene.getId(), tokenGabi);

        assertThat(resposta.corpo()).doesNotContain("Compra da Marlene");
    }

    @Test
    @DisplayName("Um mês não publicado dá 404")
    void mesNaoPublicado() throws Exception {
        assertThat(get("/api/eu/meses/2026-12", tokenGabi).status()).isEqualTo(404);
    }

    @Test
    @DisplayName("Ela vê as contas da \"Nossa casa\", e não as da \"Casa dos pais\"")
    void contasFixasVisiveis() throws Exception {
        Resposta resposta = get("/api/eu/contas-fixas/2026-11", tokenGabi);

        assertThat(resposta.status()).isEqualTo(200);
        assertThat(resposta.corpo()).contains("Copel").doesNotContain("Sanepar");
    }

    @Test
    @DisplayName("Usuário desativado perde o acesso na hora, mesmo com o token ainda válido")
    void desativadoPerdeOAcesso() throws Exception {
        String tokenNelson = login(NELSON_EMAIL, NELSON_SENHA);
        assertThat(get("/api/eu/meses", tokenNelson).status()).isEqualTo(200);

        assertThat(delete("/api/usuarios/" + idUsuarioNelson, tokenAdmin).status()).isEqualTo(204);
        assertThat(get("/api/eu/meses", tokenNelson).status()).isEqualTo(401);

        assertThat(post("/api/usuarios/" + idUsuarioNelson + "/reativar", tokenAdmin, "").status()).isEqualTo(204);
        assertThat(get("/api/eu/meses", tokenNelson).status()).isEqualTo(200);
    }

    // ------------------------------------------------------------------
    // "Não é minha"
    // ------------------------------------------------------------------

    @Test
    @DisplayName("\"Não é minha\": contestar, responder e ver a resposta")
    void fluxoDaContestacao() throws Exception {
        // Não dá para contestar a compra de outra pessoa (nem saber se ela existe)
        Resposta daMarlene = post("/api/eu/contestacoes", tokenGabi,
                "{\"transacaoId\": 1002, \"motivo\": \"Teste\"}");
        assertThat(daMarlene.status()).isEqualTo(404);

        // A própria compra, sim
        Resposta contestou = post("/api/eu/contestacoes", tokenGabi,
                "{\"transacaoId\": 1001, \"motivo\": \"Não reconheço essa compra\"}");
        assertThat(contestou.status()).isEqualTo(201);
        assertThat(contestou.corpo()).contains("ABERTA").contains("Compra da Gabriella");

        // Duas vezes a mesma, enquanto a primeira está aberta, não
        assertThat(post("/api/eu/contestacoes", tokenGabi, "{\"transacaoId\": 1001}").status()).isEqualTo(422);

        // O admin vê e responde
        Resposta abertas = get("/api/contestacoes", tokenAdmin);
        assertThat(abertas.corpo()).contains("Não reconheço essa compra");
        String id = primeiroId(contestou.corpo());

        Resposta respondida = post("/api/contestacoes/" + id + "/resolver", tokenAdmin,
                "{\"aceita\": false, \"resposta\": \"É sua sim, foi no shopping\"}");
        assertThat(respondida.status()).isEqualTo(200);
        assertThat(respondida.corpo()).contains("RECUSADA");

        // Ela vê a resposta
        assertThat(get("/api/eu/contestacoes", tokenGabi).corpo())
                .contains("RECUSADA")
                .contains("É sua sim, foi no shopping");

        // E não dá para responder de novo
        assertThat(post("/api/contestacoes/" + id + "/resolver", tokenAdmin, "{\"aceita\": true}").status())
                .isEqualTo(422);
    }

    // ------------------------------------------------------------------
    // Apoio: as requisições HTTP (o "Postman" dos testes)
    // ------------------------------------------------------------------

    private record Resposta(int status, String corpo) {
    }

    private String login(String email, String senha) throws Exception {
        Resposta resposta = post("/api/auth/login", null, corpoLogin(email, senha));
        assertThat(resposta.status()).as("login de %s", email).isEqualTo(200);
        Matcher token = Pattern.compile("\"token\"\\s*:\\s*\"([^\"]+)\"").matcher(resposta.corpo());
        assertThat(token.find()).isTrue();
        return token.group(1);
    }

    private static String corpoLogin(String email, String senha) {
        return "{\"email\": \"" + email + "\", \"senha\": \"" + senha + "\"}";
    }

    private static String primeiroId(String json) {
        Matcher id = Pattern.compile("\"id\"\\s*:\\s*(\\d+)").matcher(json);
        assertThat(id.find()).isTrue();
        return id.group(1);
    }

    private Resposta get(String caminho, String token) throws IOException, InterruptedException {
        return enviar(requisicao(caminho, token).GET());
    }

    private Resposta post(String caminho, String token, String corpo) throws IOException, InterruptedException {
        return enviar(requisicao(caminho, token)
                .header("Content-Type", "application/json")
                .POST(HttpRequest.BodyPublishers.ofString(corpo, StandardCharsets.UTF_8)));
    }

    private Resposta delete(String caminho, String token) throws IOException, InterruptedException {
        return enviar(requisicao(caminho, token).DELETE());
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

    private static LinhaFechamento linha(Pessoa pessoa, OrigemItem origem, Long transacaoId, String descricao,
                                         String valor) {
        BigDecimal v = new BigDecimal(valor);
        return new LinhaFechamento(pessoa, origem, transacaoId, null, LocalDate.of(2026, 10, 20),
                descricao, null, v, v, false);
    }

    /** O perfil "Membro" semeado pela migration V19. */
    private dev.alisonsantos.appgastos.acesso.PerfilAcesso perfilMembro() {
        return perfilRepository.findByNomeIgnoreCase("Membro").orElseThrow();
    }
}
