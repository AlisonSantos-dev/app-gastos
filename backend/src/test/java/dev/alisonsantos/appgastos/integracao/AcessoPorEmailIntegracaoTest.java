package dev.alisonsantos.appgastos.integracao;

import dev.alisonsantos.appgastos.TesteDeIntegracao;
import dev.alisonsantos.appgastos.acesso.PerfilAcessoRepository;
import dev.alisonsantos.appgastos.pessoa.Pessoa;
import dev.alisonsantos.appgastos.pessoa.PessoaRepository;
import dev.alisonsantos.appgastos.pessoa.TipoPessoa;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestInstance;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;

import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Convite e "esqueci minha senha", de ponta a ponta.
 *
 * Nos testes o e-mail NÃO está configurado (sem MAIL_HOST): o app só
 * escreve o e-mail no log. O link volta na resposta do convite, e é
 * com ele que o teste cria a senha, como a pessoa faria pelo e-mail.
 */
@DisplayName("Convite e esqueci minha senha")
@TestInstance(TestInstance.Lifecycle.PER_CLASS)
class AcessoPorEmailIntegracaoTest extends TesteDeIntegracao {

    private static final String EMAIL = "marlene.convite@teste.com";

    @Value("${local.server.port}")
    private int porta;

    @Autowired private PessoaRepository pessoaRepository;
    @Autowired private PerfilAcessoRepository perfilRepository;

    private final HttpClient http = HttpClient.newHttpClient();
    private String tokenAdmin;
    private String idUsuario;

    @BeforeAll
    void preparar() throws Exception {
        Pessoa marlene = pessoaRepository.save(new Pessoa("Marlene Convite", TipoPessoa.PESSOA));
        tokenAdmin = login(ADMIN_EMAIL, ADMIN_SENHA).corpo().replaceAll("(?s).*\"token\"\\s*:\\s*\"([^\"]+)\".*", "$1");

        // Login criado SEM senha: só o convite libera
        Resposta criado = post("/api/usuarios", tokenAdmin, """
                {"email": "%s", "perfilId": %d, "pessoaId": %d}""".formatted(EMAIL,
                perfilRepository.findByNomeIgnoreCase("Membro").orElseThrow().getId(), marlene.getId()));
        assertThat(criado.status()).isEqualTo(201);
        idUsuario = extrair(criado.corpo(), "\"id\"\\s*:\\s*(\\d+)");
    }

    @Test
    @DisplayName("Convite: o link cria a senha, vale uma vez só, e a pessoa entra com a senha nova")
    void conviteCriaASenha() throws Exception {
        Resposta convite = post("/api/usuarios/" + idUsuario + "/convite", tokenAdmin, "");
        assertThat(convite.status()).isEqualTo(200);
        assertThat(convite.corpo()).contains("\"enviado\":false"); // e-mail não configurado nos testes
        String codigo = extrair(convite.corpo(), "codigo=([A-Za-z0-9_-]+)");

        // A tela confere o link antes (sem login)
        Resposta info = get("/api/auth/link-senha?codigo=" + codigo);
        assertThat(info.status()).isEqualTo(200);
        assertThat(info.corpo()).contains("Marlene Convite").contains("CONVITE");

        // Senha fraca: recusada, e o link continua valendo
        assertThat(definirSenha(codigo, "123").status()).isEqualTo(422);

        assertThat(definirSenha(codigo, "SenhaNova123").status()).isEqualTo(204);
        assertThat(login(EMAIL, "SenhaNova123").status()).isEqualTo(200);

        // Usado uma vez, não vale mais
        assertThat(definirSenha(codigo, "OutraSenha456").status()).isEqualTo(422);
        assertThat(get("/api/auth/link-senha?codigo=" + codigo).status()).isEqualTo(422);
    }

    @Test
    @DisplayName("Um convite novo cancela o anterior")
    void conviteNovoCancelaOAnterior() throws Exception {
        String primeiro = extrair(post("/api/usuarios/" + idUsuario + "/convite", tokenAdmin, "").corpo(),
                "codigo=([A-Za-z0-9_-]+)");
        String segundo = extrair(post("/api/usuarios/" + idUsuario + "/convite", tokenAdmin, "").corpo(),
                "codigo=([A-Za-z0-9_-]+)");

        assertThat(get("/api/auth/link-senha?codigo=" + primeiro).status()).isEqualTo(422);
        assertThat(get("/api/auth/link-senha?codigo=" + segundo).status()).isEqualTo(200);
    }

    @Test
    @DisplayName("Esqueci minha senha: a resposta é a mesma para e-mail que existe e que não existe")
    void esqueciSenhaNaoEntregaQuemExiste() throws Exception {
        assertThat(post("/api/auth/esqueci-senha", null, "{\"email\": \"" + EMAIL + "\"}").status()).isEqualTo(204);
        assertThat(post("/api/auth/esqueci-senha", null, "{\"email\": \"ninguem@teste.com\"}").status()).isEqualTo(204);
    }

    @Test
    @DisplayName("Link inventado é recusado")
    void linkInventado() throws Exception {
        assertThat(get("/api/auth/link-senha?codigo=nao-existe").status()).isEqualTo(422);
        assertThat(definirSenha("nao-existe", "SenhaNova123").status()).isEqualTo(422);
    }

    @Test
    @DisplayName("Só o administrador manda convites")
    void conviteSoAdmin() throws Exception {
        assertThat(post("/api/usuarios/" + idUsuario + "/convite", null, "").status()).isEqualTo(401);
    }

    // ------------------------------------------------------------------

    private record Resposta(int status, String corpo) {
    }

    private Resposta login(String email, String senha) throws IOException, InterruptedException {
        return post("/api/auth/login", null, "{\"email\": \"" + email + "\", \"senha\": \"" + senha + "\"}");
    }

    private Resposta definirSenha(String codigo, String senha) throws IOException, InterruptedException {
        return post("/api/auth/definir-senha", null,
                "{\"codigo\": \"" + codigo + "\", \"novaSenha\": \"" + senha + "\"}");
    }

    private static String extrair(String texto, String regex) {
        Matcher m = Pattern.compile(regex).matcher(texto);
        assertThat(m.find()).as("procurando %s em %s", regex, texto).isTrue();
        return m.group(1);
    }

    private Resposta get(String caminho) throws IOException, InterruptedException {
        return enviar(HttpRequest.newBuilder(URI.create("http://localhost:" + porta + caminho)).GET());
    }

    private Resposta post(String caminho, String token, String corpo) throws IOException, InterruptedException {
        HttpRequest.Builder builder = HttpRequest.newBuilder(URI.create("http://localhost:" + porta + caminho))
                .header("Content-Type", "application/json")
                .POST(HttpRequest.BodyPublishers.ofString(corpo, StandardCharsets.UTF_8));
        if (token != null) {
            builder.header("Authorization", "Bearer " + token);
        }
        return enviar(builder);
    }

    private Resposta enviar(HttpRequest.Builder builder) throws IOException, InterruptedException {
        HttpResponse<String> resposta = http.send(builder.build(), HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8));
        return new Resposta(resposta.statusCode(), resposta.body());
    }
}
