package dev.alisonsantos.appgastos.integracao;

import dev.alisonsantos.appgastos.TesteDeIntegracao;
import dev.alisonsantos.appgastos.conta.Conta;
import dev.alisonsantos.appgastos.conta.ContaRepository;
import dev.alisonsantos.appgastos.conta.TipoConta;
import dev.alisonsantos.appgastos.divisao.ParteCalculada;
import dev.alisonsantos.appgastos.pessoa.Pessoa;
import dev.alisonsantos.appgastos.pessoa.PessoaRepository;
import dev.alisonsantos.appgastos.pessoa.TipoPessoa;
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
import org.springframework.transaction.support.TransactionTemplate;

import java.io.IOException;
import java.math.BigDecimal;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Bug: compra dividida (com rateio) aparecia na caixa como "sem dono" e o
 * Confirmar era recusado, o que obrigava a escolher um dono e desfazia a divisão.
 *
 * Cenário: uma compra do cartão, sem dono único, dividida 50/50 entre duas pessoas.
 *   - a caixa traz as partes da divisão no item;
 *   - confirmar funciona e MANTÉM a divisão;
 *   - uma compra sem dono e sem divisão continua sendo recusada.
 */
@DisplayName("Caixa de entrada: compra dividida")
@TestInstance(TestInstance.Lifecycle.PER_CLASS)
class CaixaCompraDivididaIntegracaoTest extends TesteDeIntegracao {

    @Value("${local.server.port}")
    private int porta;

    @Autowired private PessoaRepository pessoaRepository;
    @Autowired private ContaRepository contaRepository;
    @Autowired private TransacaoRepository transacaoRepository;
    @Autowired private TransactionTemplate transacao;

    private final HttpClient http = HttpClient.newHttpClient();
    private String tokenAdmin;
    private Long idDividida;
    private Long idSemDono;

    @BeforeAll
    void preparar() throws Exception {
        Pessoa ana = pessoaRepository.save(new Pessoa("Ana Caixa Dividida", TipoPessoa.PESSOA));
        Pessoa beto = pessoaRepository.save(new Pessoa("Beto Caixa Dividida", TipoPessoa.PESSOA));
        Conta cartao = contaRepository.save(new Conta("Banco Y", "Cartão Caixa Dividida", TipoConta.CARTAO_CREDITO));

        Transacao dividida = new Transacao("caixa-dividida-1", cartao, Instant.parse("2027-06-10T15:00:00Z"),
                new BigDecimal("100.00"), "COMPRA DIVIDIDA NA CAIXA", TipoMovimento.DEBITO, StatusTransacao.PENDENTE);
        dividida.aplicarDivisao(List.of(
                new ParteCalculada(ana, new BigDecimal("50.00"), new BigDecimal("0.5")),
                new ParteCalculada(beto, new BigDecimal("50.00"), new BigDecimal("0.5"))), OrigemPessoa.DIVISAO);
        idDividida = transacaoRepository.save(dividida).getId();

        Transacao semDono = new Transacao("caixa-dividida-2", cartao, Instant.parse("2027-06-11T15:00:00Z"),
                new BigDecimal("30.00"), "COMPRA SEM DONO NEM DIVISAO", TipoMovimento.DEBITO, StatusTransacao.PENDENTE);
        idSemDono = transacaoRepository.save(semDono).getId();

        tokenAdmin = extrair(post("/api/auth/login",
                "{\"email\": \"" + ADMIN_EMAIL + "\", \"senha\": \"" + ADMIN_SENHA + "\"}", null).corpo(),
                "\"token\"\\s*:\\s*\"([^\"]+)\"");
    }

    @Test
    @DisplayName("A caixa mostra as partes da divisão no item")
    void caixaTrazAsPartes() throws Exception {
        Resposta caixa = get("/api/caixa?tamanho=200");

        assertThat(caixa.status()).isEqualTo(200);
        assertThat(caixa.corpo())
                .contains("COMPRA DIVIDIDA NA CAIXA")
                .contains("\"partes\":[{")
                .contains("Ana Caixa Dividida")
                .contains("Beto Caixa Dividida");
    }

    @Test
    @DisplayName("Confirmar uma compra dividida funciona e mantém a divisão")
    void confirmarCompraDividida() throws Exception {
        Resposta resposta = post("/api/caixa/" + idDividida + "/confirmar", "", tokenAdmin);

        assertThat(resposta.status()).isEqualTo(200);
        assertThat(resposta.corpo()).contains("\"confirmadas\":1").contains("\"avisos\":[]");

        transacao.executeWithoutResult(status -> {
            Transacao t = transacaoRepository.findById(idDividida).orElseThrow();
            assertThat(t.isRevisada()).isTrue();
            assertThat(t.isDividida()).isTrue();
            assertThat(t.getRateios()).hasSize(2);
            assertThat(t.getPessoa()).isNull();
        });
    }

    @Test
    @DisplayName("Sem dono e sem divisão continua sendo recusada")
    void semDonoContinuaRecusada() throws Exception {
        Resposta resposta = post("/api/caixa/" + idSemDono + "/confirmar", "", tokenAdmin);

        assertThat(resposta.status()).isEqualTo(200);
        assertThat(resposta.corpo()).contains("\"confirmadas\":0").contains("escolha o dono antes de confirmar");
        assertThat(transacaoRepository.findById(idSemDono).orElseThrow().isRevisada()).isFalse();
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
