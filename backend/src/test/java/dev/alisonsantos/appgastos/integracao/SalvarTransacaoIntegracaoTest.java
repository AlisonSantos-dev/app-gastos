package dev.alisonsantos.appgastos.integracao;

import dev.alisonsantos.appgastos.TesteDeIntegracao;
import dev.alisonsantos.appgastos.cartao.Cartao;
import dev.alisonsantos.appgastos.cartao.CartaoRepository;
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
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * O salvar único do editor: POST /api/transacoes/{id}/salvar.
 *
 * Cenários (dados isolados: out/2027 a dez/2027):
 *   - nome + categoria + divisão + confirmar numa requisição só;
 *   - compra DIVIDIDA não é barrada pela regra de "falta dono" no confirmar;
 *   - rollback: se a divisão é inválida, nem o nome é gravado;
 *   - rollback: confirmar sem dono recusa e desfaz a edição do nome;
 *   - parcelada: dono + confirmar valem para todas as parcelas;
 *   - sem mudança: "Salvar e confirmar" só confirma; "Só salvar" avisa que nada mudou.
 */
@DisplayName("Editor: salvar tudo numa requisição só")
@TestInstance(TestInstance.Lifecycle.PER_CLASS)
class SalvarTransacaoIntegracaoTest extends TesteDeIntegracao {

    @Value("${local.server.port}")
    private int porta;

    @Autowired private PessoaRepository pessoaRepository;
    @Autowired private ContaRepository contaRepository;
    @Autowired private CartaoRepository cartaoRepository;
    @Autowired private TransacaoRepository transacaoRepository;

    private final HttpClient http = HttpClient.newHttpClient();
    private String tokenAdmin;

    private Conta conta;
    private Cartao cartao;
    private Pessoa ana;
    private Pessoa beto;
    private int sequencia;

    @BeforeAll
    void preparar() throws Exception {
        ana = pessoaRepository.save(new Pessoa("Ana Salvar Unico", TipoPessoa.PESSOA));
        beto = pessoaRepository.save(new Pessoa("Beto Salvar Unico", TipoPessoa.PESSOA));
        conta = contaRepository.save(new Conta("Banco S", "Cartão Salvar Único", TipoConta.CARTAO_CREDITO));
        cartao = cartaoRepository.save(new Cartao(conta, "7788"));

        tokenAdmin = extrair(post("/api/auth/login",
                "{\"email\": \"" + ADMIN_EMAIL + "\", \"senha\": \"" + ADMIN_SENHA + "\"}", null).corpo(),
                "\"token\"\\s*:\\s*\"([^\"]+)\"");
    }

    @Test
    @DisplayName("Nome + categoria + divisão + confirmar: tudo numa requisição")
    void nomeDivisaoEConfirmar() throws Exception {
        Long id = nova("LOJA UNICO UM", "100.00", "2027-10-10T12:00:00Z");

        Resposta resposta = post("/api/transacoes/" + id + "/salvar", "{"
                + "\"descricao\": \"Prestacao Casa Unico\", \"categoria\": \"Casa\","
                + "\"destino\": {\"tipo\": \"DIVISAO\", \"modo\": \"PERCENTUAL\", \"partes\": ["
                + "{\"pessoaId\": " + ana.getId() + ", \"percentual\": 60},"
                + "{\"pessoaId\": " + beto.getId() + ", \"percentual\": 40}]},"
                + "\"confirmar\": true}", tokenAdmin);

        assertThat(resposta.status()).isEqualTo(200);
        assertThat(resposta.corpo()).contains("\"confirmada\":true")
                .contains("\"descricao\":\"Prestacao Casa Unico\"")
                .contains("\"categoria\":\"Casa\"")
                .contains("Ana Salvar Unico").contains("Beto Salvar Unico");
        Transacao salva = transacaoRepository.findById(id).orElseThrow();
        assertThat(salva.isRevisada()).isTrue();
        assertThat(salva.getOrigemDescricao()).isEqualTo(OrigemDescricao.MANUAL);
        assertThat(salva.getOrigemPessoa()).isEqualTo(OrigemPessoa.DIVISAO);
    }

    @Test
    @DisplayName("Compra dividida (sem dono único) NÃO é barrada pelo \"falta dono\" ao confirmar")
    void divididaConfirmaSemDono() throws Exception {
        Long id = nova("LOJA UNICO DIVIDIDA", "80.00", "2027-10-11T12:00:00Z");
        assertThat(transacaoRepository.findById(id).orElseThrow().getPessoa()).isNull();

        Resposta resposta = post("/api/transacoes/" + id + "/salvar", "{"
                + "\"destino\": {\"tipo\": \"DIVISAO\", \"modo\": \"IGUAL\", \"partes\": ["
                + "{\"pessoaId\": " + ana.getId() + "}, {\"pessoaId\": " + beto.getId() + "}]},"
                + "\"confirmar\": true}", tokenAdmin);

        assertThat(resposta.status()).isEqualTo(200);
        assertThat(resposta.corpo()).contains("\"confirmada\":true").doesNotContain("escolha o dono");
        assertThat(transacaoRepository.findById(id).orElseThrow().isRevisada()).isTrue();
    }

    @Test
    @DisplayName("Divisão inválida: rollback, nem o nome é gravado")
    void divisaoInvalidaDesfazTudo() throws Exception {
        Long id = nova("LOJA UNICO ROLLBACK", "100.00", "2027-10-12T12:00:00Z");

        // 50% + 30% = 80%: a divisão falha DEPOIS do nome já ter sido alterado na mesma transação
        Resposta resposta = post("/api/transacoes/" + id + "/salvar", "{"
                + "\"descricao\": \"Nome que nao pode ficar\","
                + "\"destino\": {\"tipo\": \"DIVISAO\", \"modo\": \"PERCENTUAL\", \"partes\": ["
                + "{\"pessoaId\": " + ana.getId() + ", \"percentual\": 50},"
                + "{\"pessoaId\": " + beto.getId() + ", \"percentual\": 30}]},"
                + "\"confirmar\": true}", tokenAdmin);

        assertThat(resposta.status()).isEqualTo(422);
        assertThat(resposta.corpo()).contains("precisam somar 100%");
        Transacao depois = transacaoRepository.findById(id).orElseThrow();
        assertThat(depois.getOrigemDescricao()).isEqualTo(OrigemDescricao.BANCO);
        assertThat(depois.getDescricao()).isNull();
        assertThat(depois.isRevisada()).isFalse();
        assertThat(get("/api/transacoes/" + id).corpo()).doesNotContain("Nome que nao pode ficar");
    }

    @Test
    @DisplayName("Confirmar sem dono é recusado e desfaz a edição do nome (o aviso vira erro)")
    void confirmarSemDonoDesfazTudo() throws Exception {
        Long id = nova("LOJA UNICO SEM DONO", "50.00", "2027-10-13T12:00:00Z");

        Resposta resposta = post("/api/transacoes/" + id + "/salvar",
                "{\"descricao\": \"Nome sem dono\", \"confirmar\": true}", tokenAdmin);

        assertThat(resposta.status()).isEqualTo(422);
        assertThat(resposta.corpo()).contains("escolha o dono");
        Transacao depois = transacaoRepository.findById(id).orElseThrow();
        assertThat(depois.getOrigemDescricao()).isEqualTo(OrigemDescricao.BANCO);
        assertThat(depois.isRevisada()).isFalse();
    }

    @Test
    @DisplayName("Parcelada: dono + confirmar valem para todas as parcelas")
    void parceladaComDonoEConfirmar() throws Exception {
        Transacao p1 = parcela("LOJA UNICO PARCELADA", "2027-10-10T12:00:00Z", 1);
        Transacao p2 = parcela("LOJA UNICO PARCELADA", "2027-11-10T12:00:00Z", 2);
        Transacao p3 = parcela("LOJA UNICO PARCELADA", "2027-12-10T12:00:00Z", 3);

        Resposta resposta = post("/api/transacoes/" + p2.getId() + "/salvar", "{"
                + "\"descricao\": \"Sofa Unico\","
                + "\"destino\": {\"tipo\": \"DONO\", \"pessoaId\": " + ana.getId() + "},"
                + "\"confirmar\": true}", tokenAdmin);

        assertThat(resposta.status()).isEqualTo(200);
        assertThat(resposta.corpo()).contains("\"quantidade\":3");
        for (Transacao p : new Transacao[] {p1, p2, p3}) {
            Transacao salva = transacaoRepository.findById(p.getId()).orElseThrow();
            assertThat(salva.isRevisada()).isTrue();
            assertThat(salva.getPessoa().getId()).isEqualTo(ana.getId());
            assertThat(salva.getDescricao()).isEqualTo("Sofa Unico");
        }
    }

    @Test
    @DisplayName("Sem mudança: \"Salvar e confirmar\" só confirma; \"Só salvar\" avisa que nada mudou")
    void semMudanca() throws Exception {
        Long id = nova("LOJA UNICO NADA", "30.00", "2027-10-14T12:00:00Z");
        post("/api/caixa/" + id + "/dono", "{\"pessoaId\": " + beto.getId() + "}", tokenAdmin);
        post("/api/caixa/" + id + "/voltar", "", tokenAdmin);

        Resposta soSalvar = post("/api/transacoes/" + id + "/salvar", "{\"confirmar\": false}", tokenAdmin);
        assertThat(soSalvar.status()).isEqualTo(422);
        assertThat(soSalvar.corpo()).contains("Nada mudou");
        assertThat(transacaoRepository.findById(id).orElseThrow().isRevisada()).isFalse();

        Resposta confirmar = post("/api/transacoes/" + id + "/salvar", "{\"confirmar\": true}", tokenAdmin);
        assertThat(confirmar.status()).isEqualTo(200);
        assertThat(transacaoRepository.findById(id).orElseThrow().isRevisada()).isTrue();
    }

    @Test
    @DisplayName("Transação que não existe: 404")
    void inexistente() throws Exception {
        assertThat(post("/api/transacoes/999999999/salvar", "{\"confirmar\": true}", tokenAdmin).status())
                .isEqualTo(404);
    }

    // ------------------------------------------------------------------

    /** Uma compra do cartão, sem dono e sem nome (como chega do banco). */
    private Long nova(String descricaoBanco, String valor, String data) {
        Transacao t = new Transacao("salvar-unico-" + (++sequencia), conta, Instant.parse(data), new BigDecimal(valor),
                descricaoBanco, TipoMovimento.DEBITO, StatusTransacao.CONFIRMADA);
        t.setCartao(cartao);
        return transacaoRepository.save(t).getId();
    }

    private Transacao parcela(String descricaoBanco, String data, int numero) {
        Transacao t = new Transacao("salvar-unico-" + (++sequencia), conta, Instant.parse(data), new BigDecimal("60.00"),
                descricaoBanco, TipoMovimento.DEBITO, StatusTransacao.CONFIRMADA);
        t.setCartao(cartao);
        t.setParcela((short) numero, (short) 3);
        return transacaoRepository.save(t);
    }

    private record Resposta(int status, String corpo) {
    }

    private static String extrair(String texto, String regex) {
        Matcher m = Pattern.compile(regex).matcher(texto);
        assertThat(m.find()).as("procurando %s em %s", regex, texto).isTrue();
        return m.group(1);
    }

    private Resposta get(String caminho) throws IOException, InterruptedException {
        return enviar(HttpRequest.newBuilder(URI.create("http://localhost:" + porta + caminho))
                .header("Authorization", "Bearer " + tokenAdmin).GET());
    }

    private Resposta post(String caminho, String corpo, String token) throws IOException, InterruptedException {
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
