package dev.alisonsantos.appgastos.integracao;

import dev.alisonsantos.appgastos.TesteDeIntegracao;
import dev.alisonsantos.appgastos.conta.Conta;
import dev.alisonsantos.appgastos.conta.ContaRepository;
import dev.alisonsantos.appgastos.conta.TipoConta;
import dev.alisonsantos.appgastos.fatura.Fatura;
import dev.alisonsantos.appgastos.fatura.FaturaRepository;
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

import java.io.IOException;
import java.math.BigDecimal;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.time.LocalDate;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * O crédito separado da conta corrente, de ponta a ponta.
 *
 * Cenário (hoje = dezembro): uma compra no cartão em 14/12, na FATURA
 * ABERTA que vence em 09/03/2027 (um mês sem nenhum outro dado nos
 * testes), e um Pix na conta corrente no mesmo mês.
 *   - o fechamento de março já mostra a compra (sem esperar a fatura fechar);
 *   - a fatura aparece como "aberta" e avisa antes de publicar;
 *   - o Pix da conta corrente não entra no fechamento nem na caixa;
 *   - a tela de transações separa: crédito pelo mês da fatura, conta corrente à parte.
 */
@DisplayName("Crédito separado da conta corrente")
@TestInstance(TestInstance.Lifecycle.PER_CLASS)
class CreditoSeparadoIntegracaoTest extends TesteDeIntegracao {

    @Value("${local.server.port}")
    private int porta;

    @Autowired private PessoaRepository pessoaRepository;
    @Autowired private ContaRepository contaRepository;
    @Autowired private FaturaRepository faturaRepository;
    @Autowired private TransacaoRepository transacaoRepository;

    private final HttpClient http = HttpClient.newHttpClient();
    private String tokenAdmin;

    @BeforeAll
    void preparar() throws Exception {
        Pessoa dona = pessoaRepository.save(new Pessoa("Dona Credito", TipoPessoa.PESSOA));
        Conta cartao = contaRepository.save(new Conta("Banco X", "Cartão Separado", TipoConta.CARTAO_CREDITO));
        Conta corrente = contaRepository.save(new Conta("Banco X", "Corrente Separada", TipoConta.CORRENTE));

        // A fatura ABERTA (prevista): fecha 28/02, vence 09/03/2027
        Fatura aberta = new Fatura(cartao, LocalDate.of(2027, 3, 9));
        aberta.setDataFechamento(LocalDate.of(2027, 2, 28));
        aberta = faturaRepository.save(aberta);

        Transacao compra = new Transacao("separado-compra", cartao, Instant.parse("2027-02-14T15:00:00Z"),
                new BigDecimal("150.00"), "COMPRA NO CREDITO ABERTA", TipoMovimento.DEBITO, StatusTransacao.PENDENTE);
        compra.setFatura(aberta);
        compra.definirPessoa(dona, OrigemPessoa.MANUAL);
        transacaoRepository.save(compra);

        // Sem dono e não revisada: iria para a caixa, se a caixa aceitasse conta corrente
        transacaoRepository.save(new Transacao("separado-pix", corrente, Instant.parse("2027-02-14T16:00:00Z"),
                new BigDecimal("-80.00"), "PIX ENVIADO CORRENTE", TipoMovimento.DEBITO, StatusTransacao.CONFIRMADA));

        tokenAdmin = extrair(post("/api/auth/login",
                "{\"email\": \"" + ADMIN_EMAIL + "\", \"senha\": \"" + ADMIN_SENHA + "\"}", null).corpo(),
                "\"token\"\\s*:\\s*\"([^\"]+)\"");
    }

    @Test
    @DisplayName("O fechamento do mês da fatura já mostra a compra, com a fatura marcada como aberta")
    void fechamentoComFaturaAberta() throws Exception {
        Resposta resposta = get("/api/fechamentos/2027-03");

        assertThat(resposta.status()).isEqualTo(200);
        assertThat(resposta.corpo())
                .contains("Dona Credito")
                .contains("\"aberta\":true")
                .contains("FATURA_ABERTA")
                .doesNotContain("PIX ENVIADO CORRENTE");
    }

    @Test
    @DisplayName("Transações do crédito pelo mês da fatura: a compra de fevereiro está em março")
    void transacoesPeloMesDaFatura() throws Exception {
        Resposta marco = get("/api/transacoes?tipoConta=CARTAO_CREDITO&competencia=2027-03");
        Resposta fevereiro = get("/api/transacoes?tipoConta=CARTAO_CREDITO&competencia=2027-02");

        assertThat(marco.corpo()).contains("COMPRA NO CREDITO ABERTA").contains("\"faturaAberta\":true")
                .doesNotContain("PIX ENVIADO CORRENTE");
        assertThat(fevereiro.corpo()).doesNotContain("COMPRA NO CREDITO ABERTA");
    }

    @Test
    @DisplayName("A conta corrente aparece à parte, e nunca no meio do crédito")
    void contaCorrenteAParte() throws Exception {
        Resposta corrente = get("/api/transacoes?tipoConta=CORRENTE");

        assertThat(corrente.corpo()).contains("PIX ENVIADO CORRENTE").contains("\"movimento\":\"DEBITO\"")
                .doesNotContain("COMPRA NO CREDITO ABERTA");
    }

    @Test
    @DisplayName("A caixa de entrada só pede dono para compras do cartão")
    void caixaSoCartao() throws Exception {
        Resposta caixa = get("/api/caixa?tamanho=200");

        assertThat(caixa.status()).isEqualTo(200);
        assertThat(caixa.corpo()).doesNotContain("PIX ENVIADO CORRENTE");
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
