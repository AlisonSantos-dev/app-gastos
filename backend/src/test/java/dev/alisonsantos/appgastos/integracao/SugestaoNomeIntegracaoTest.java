package dev.alisonsantos.appgastos.integracao;

import dev.alisonsantos.appgastos.divisao.CalculadoraDivisao;
import dev.alisonsantos.appgastos.divisao.ModoDivisao;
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
 * "Já usados antes": GET /api/transacoes/{id}/sugestoes.
 *
 * Cenários (dados isolados, datas de 2028):
 *   - ordena pelos mais usados e, no empate, pelo mais recente;
 *   - divisão feita por VALOR volta em PERCENTUAL;
 *   - ignora o que não foi editado à mão e as descrições diferentes;
 *   - a descrição é comparada sem o número da parcela;
 *   - devolve no máximo 5.
 */
@DisplayName("Editor: sugestões \"já usados antes\"")
@TestInstance(TestInstance.Lifecycle.PER_CLASS)
class SugestaoNomeIntegracaoTest extends TesteDeIntegracao {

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
    private Pessoa marlene;
    private Pessoa nelson;
    private int sequencia;

    @BeforeAll
    void preparar() throws Exception {
        marlene = pessoaRepository.save(new Pessoa("Marlene Sugestao", TipoPessoa.PESSOA));
        nelson = pessoaRepository.save(new Pessoa("Nelson Sugestao", TipoPessoa.PESSOA));
        conta = contaRepository.save(new Conta("Banco G", "Cartão Sugestão", TipoConta.CARTAO_CREDITO));
        cartao = cartaoRepository.save(new Cartao(conta, "9911"));

        tokenAdmin = extrair(post("/api/auth/login",
                "{\"email\": \"" + ADMIN_EMAIL + "\", \"senha\": \"" + ADMIN_SENHA + "\"}", null).corpo(),
                "\"token\"\\s*:\\s*\"([^\"]+)\"");
    }

    @Test
    @DisplayName("Mais usados primeiro, empate pelo mais recente; divisão por valor vira percentual")
    void ordemEPercentual() throws Exception {
        // Nome A: usado 2 vezes, dividido por VALOR (60 + 40 de 100,00) -> 60% / 40%
        dividida("COMPANHIA ORDEM TESTE 1/12", "Prestacao Casa", "2028-01-10T12:00:00Z");
        dividida("Companhia Ordem Teste 2/12", "Prestacao Casa", "2028-02-10T12:00:00Z");
        // Nomes B e C: 1 uso cada; B é mais recente que C
        manual("COMPANHIA ORDEM TESTE", "Conta Agua", marlene, "2028-04-10T12:00:00Z");
        manual("COMPANHIA ORDEM TESTE", "Internet", nelson, "2028-03-10T12:00:00Z");
        // Ruídos: não foi editada à mão; outra descrição
        Transacao doBanco = nova("COMPANHIA ORDEM TESTE", "2028-05-10T12:00:00Z");
        doBanco.definirDescricao("Nome de regra", OrigemDescricao.REGRA);
        transacaoRepository.save(doBanco);
        manual("OUTRA LOJA ORDEM", "Nome de outra loja", marlene, "2028-05-11T12:00:00Z");

        Transacao alvo = transacaoRepository.save(nova("COMPANHIA ORDEM TESTE 3/12", "2028-06-10T12:00:00Z"));

        Resposta resposta = get("/api/transacoes/" + alvo.getId() + "/sugestoes");

        assertThat(resposta.status()).isEqualTo(200);
        String corpo = resposta.corpo();
        assertThat(corpo).doesNotContain("Nome de regra").doesNotContain("Nome de outra loja");
        int casa = corpo.indexOf("Prestacao Casa");
        int agua = corpo.indexOf("Conta Agua");
        int internet = corpo.indexOf("Internet");
        assertThat(casa).isGreaterThanOrEqualTo(0);
        assertThat(casa).isLessThan(agua);
        assertThat(agua).isLessThan(internet);
        assertThat(corpo).contains("\"usos\":2").contains("\"tipo\":\"DIVISAO\"")
                .contains("\"percentual\":60").contains("\"percentual\":40")
                .contains("\"tipo\":\"DONO\"").contains("Marlene Sugestao");
        assertThat(corpo).doesNotContain("\"valor\"");
    }

    @Test
    @DisplayName("No máximo 5 sugestões")
    void limiteDeCinco() throws Exception {
        for (int i = 1; i <= 6; i++) {
            manual("LOJA LIMITE TESTE", "Nome limite " + i, marlene, "2028-0" + i + "-15T12:00:00Z");
        }
        Transacao alvo = transacaoRepository.save(nova("LOJA LIMITE TESTE", "2028-09-15T12:00:00Z"));

        String corpo = get("/api/transacoes/" + alvo.getId() + "/sugestoes").corpo();

        assertThat(Pattern.compile("\"nome\"").matcher(corpo).results().count()).isEqualTo(5);
        // Os 5 mais recentes (mesmo uso, desempata pela data): some o mais antigo
        assertThat(corpo).contains("Nome limite 6").doesNotContain("Nome limite 1\"");
    }

    @Test
    @DisplayName("Sem histórico: lista vazia; transação inexistente: 404")
    void semHistoricoEInexistente() throws Exception {
        Transacao alvo = transacaoRepository.save(nova("LOJA SEM HISTORICO UNICA", "2028-09-20T12:00:00Z"));

        assertThat(get("/api/transacoes/" + alvo.getId() + "/sugestoes").corpo()).isEqualTo("[]");
        assertThat(get("/api/transacoes/999999999/sugestoes").status()).isEqualTo(404);
    }

    // ------------------------------------------------------------------

    private Transacao nova(String descricaoBanco, String data) {
        Transacao t = new Transacao("sugestao-" + (++sequencia), conta, Instant.parse(data), new BigDecimal("100.00"),
                descricaoBanco, TipoMovimento.DEBITO, StatusTransacao.CONFIRMADA);
        t.setCartao(cartao);
        return t;
    }

    /** Uma compra com nome dado à mão e um dono. */
    private void manual(String descricaoBanco, String nome, Pessoa dono, String data) {
        Transacao t = nova(descricaoBanco, data);
        t.definirDescricao(nome, OrigemDescricao.MANUAL);
        t.definirPessoa(dono, OrigemPessoa.MANUAL);
        transacaoRepository.save(t);
    }

    /** Uma compra de 100,00 com nome à mão, dividida por VALOR: 60,00 e 40,00. */
    private void dividida(String descricaoBanco, String nome, String data) {
        Transacao t = nova(descricaoBanco, data);
        t.definirDescricao(nome, OrigemDescricao.MANUAL);
        t.aplicarDivisao(CalculadoraDivisao.calcular(ModoDivisao.VALOR, java.util.List.of(
                new CalculadoraDivisao.Entrada(marlene, new BigDecimal("60.00"), null),
                new CalculadoraDivisao.Entrada(nelson, new BigDecimal("40.00"), null)), t.getValor()),
                OrigemPessoa.DIVISAO);
        transacaoRepository.save(t);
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
