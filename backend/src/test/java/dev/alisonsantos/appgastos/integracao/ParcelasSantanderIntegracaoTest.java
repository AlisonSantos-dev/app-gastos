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
 * As parcelas do Santander (sem a data da compra), de ponta a ponta:
 * editar UMA parcela pela API tem que mudar as irmãs dela, e só elas.
 *
 * É o mesmo que você faria no app: abrir uma parcela em Transações,
 * trocar o dono ou o nome e salvar com "aplicar nas parcelas".
 *
 * O cenário imita os dois jeitos de o banco mandar as parcelas:
 *   - COMPRA A: cada parcela no seu mês (out, nov, dez), a 1ª com
 *     4 centavos a mais (arredondamento);
 *   - COMPRA B: mesma loja, mesmo valor e mesmas 10x, mas começou em
 *     janeiro: é OUTRA compra e não pode ser misturada com a A;
 *   - COMPRA C: o banco repete a mesma data em todas as parcelas.
 */
@DisplayName("Parcelas do Santander (sem a data da compra)")
@TestInstance(TestInstance.Lifecycle.PER_CLASS)
class ParcelasSantanderIntegracaoTest extends TesteDeIntegracao {

    private static final String LOJA = "LOJA PARCELADA SANTANDER";
    private static final String LOJA_DATA_REPETIDA = "OUTRA LOJA DATA REPETIDA";

    @Value("${local.server.port}")
    private int porta;

    @Autowired private PessoaRepository pessoaRepository;
    @Autowired private ContaRepository contaRepository;
    @Autowired private CartaoRepository cartaoRepository;
    @Autowired private TransacaoRepository transacaoRepository;

    private final HttpClient http = HttpClient.newHttpClient();
    private String tokenAdmin;
    private Pessoa dona;
    private Cartao cartao;

    private Transacao a1;
    private Transacao a2;
    private Transacao a3;
    private Transacao b1;
    private Transacao c1;
    private Transacao c2;
    private Transacao c3;

    @BeforeAll
    void preparar() throws Exception {
        dona = pessoaRepository.save(new Pessoa("Dona Parcelas", TipoPessoa.PESSOA));
        Conta conta = contaRepository.save(new Conta("Santander", "Cartão Santander Teste", TipoConta.CARTAO_CREDITO));
        cartao = cartaoRepository.save(new Cartao(conta, "9876"));

        // Compra A: uma parcela por mês, a 1ª com arredondamento
        a1 = parcela(conta, "a1", LOJA, 1, "2026-10-09T12:00:00Z", "282.53");
        a2 = parcela(conta, "a2", LOJA, 2, "2026-11-09T12:00:00Z", "282.49");
        a3 = parcela(conta, "a3", LOJA, 3, "2026-12-09T12:00:00Z", "282.49");

        // Compra B: mesma loja, mesmo valor, mas começou em janeiro (outra compra)
        b1 = parcela(conta, "b1", LOJA, 1, "2027-01-09T12:00:00Z", "282.49");

        // Compra C: o banco repete a mesma data em todas as parcelas
        c1 = parcela(conta, "c1", LOJA_DATA_REPETIDA, 1, "2026-10-25T16:12:07Z", "99.90");
        c2 = parcela(conta, "c2", LOJA_DATA_REPETIDA, 2, "2026-10-25T16:12:07Z", "99.90");
        c3 = parcela(conta, "c3", LOJA_DATA_REPETIDA, 3, "2026-10-25T16:12:07Z", "99.90");

        tokenAdmin = extrair(post("/api/auth/login", null,
                "{\"email\": \"" + ADMIN_EMAIL + "\", \"senha\": \"" + ADMIN_SENHA + "\"}").corpo(),
                "\"token\"\\s*:\\s*\"([^\"]+)\"");
    }

    @Test
    @DisplayName("Trocar o dono da parcela 2 muda as 3 parcelas da compra A, e não mexe na compra B")
    void donoPassaParaAsIrmas() throws Exception {
        Resposta resposta = patch(a2, "{\"pessoaId\": " + dona.getId() + "}");

        assertThat(resposta.status()).isEqualTo(200);
        assertThat(quantidade(resposta)).isEqualTo(3);
        assertThat(resposta.corpo())
                .contains(idJson(a1)).contains(idJson(a2)).contains(idJson(a3))
                .doesNotContain(idJson(b1));
    }

    @Test
    @DisplayName("A compra B (mesma loja, outro mês de início) é editada sozinha")
    void compraDiferenteContinuaSeparada() throws Exception {
        Resposta resposta = patch(b1, "{\"descricao\": \"Compra de janeiro\"}");

        assertThat(resposta.status()).isEqualTo(200);
        assertThat(quantidade(resposta)).isEqualTo(1);
    }

    @Test
    @DisplayName("Banco que repete a data: o nome dado na parcela 1 vai para as 3")
    void dataRepetida() throws Exception {
        Resposta resposta = patch(c1, "{\"descricao\": \"Cadeira do escritório\"}");

        assertThat(resposta.status()).isEqualTo(200);
        assertThat(quantidade(resposta)).isEqualTo(3);
        assertThat(resposta.corpo()).contains(idJson(c1)).contains(idJson(c2)).contains(idJson(c3));
    }

    @Test
    @DisplayName("Com \"só esta parcela\", a edição não passa para as irmãs")
    void semPropagar() throws Exception {
        Resposta resposta = patch(a3, "{\"observacao\": \"só esta\", \"propagarParcelas\": false}");

        assertThat(resposta.status()).isEqualTo(200);
        assertThat(quantidade(resposta)).isEqualTo(1);
    }

    // ------------------------------------------------------------------

    private Transacao parcela(Conta conta, String id, String descricao, int numero, String data, String valor) {
        Transacao t = new Transacao("santander-teste-" + id, conta, Instant.parse(data), new BigDecimal(valor),
                descricao, TipoMovimento.DEBITO, StatusTransacao.CONFIRMADA);
        t.setCartao(cartao);
        t.setParcela((short) numero, (short) 10);
        // Sem setDataCompra: é exatamente o caso do Santander
        return transacaoRepository.save(t);
    }

    private record Resposta(int status, String corpo) {
    }

    /** "quantidade": quantas transações a edição mudou */
    private static int quantidade(Resposta resposta) {
        return Integer.parseInt(extrair(resposta.corpo(), "\"quantidade\"\\s*:\\s*(\\d+)"));
    }

    /** "id":123, (com a vírgula, para o 12 não "achar" o 123) */
    private static String idJson(Transacao t) {
        return "\"id\":" + t.getId() + ",";
    }

    private static String extrair(String texto, String regex) {
        Matcher m = Pattern.compile(regex).matcher(texto);
        assertThat(m.find()).as("procurando %s em %s", regex, texto).isTrue();
        return m.group(1);
    }

    private Resposta patch(Transacao t, String corpo) throws IOException, InterruptedException {
        return enviar(requisicao("/api/transacoes/" + t.getId(), tokenAdmin)
                .header("Content-Type", "application/json")
                .method("PATCH", HttpRequest.BodyPublishers.ofString(corpo, StandardCharsets.UTF_8)));
    }

    private Resposta post(String caminho, String token, String corpo) throws IOException, InterruptedException {
        return enviar(requisicao(caminho, token)
                .header("Content-Type", "application/json")
                .POST(HttpRequest.BodyPublishers.ofString(corpo, StandardCharsets.UTF_8)));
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
