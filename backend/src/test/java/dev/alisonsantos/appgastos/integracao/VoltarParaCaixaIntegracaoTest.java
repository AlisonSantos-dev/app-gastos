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
import dev.alisonsantos.appgastos.transacao.OrigemClassificacao;
import dev.alisonsantos.appgastos.transacao.OrigemDescricao;
import dev.alisonsantos.appgastos.transacao.OrigemPessoa;
import dev.alisonsantos.appgastos.transacao.StatusTransacao;
import dev.alisonsantos.appgastos.transacao.TipoLancamento;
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
 * "Voltar para a caixa": desfaz o Confirmar.
 *
 * Voltar liga a marca "revisar de novo": a compra reaparece na caixa MESMO que já
 * tenha dono e nome (sem nenhuma pendência). Confirmar de novo desliga a marca.
 *
 * Cenários (dados isolados: julho a setembro de 2027):
 *   - compra com dono e nome à mão (sem pendência): confirmar → sai → voltar → aparece de novo;
 *   - confirmar de novo tira da caixa outra vez;
 *   - compra parcelada: confirmar e voltar valem para todas as parcelas;
 *   - o que não é gasto, ou não existe, é recusado.
 */
@DisplayName("Caixa de entrada: voltar para a caixa")
@TestInstance(TestInstance.Lifecycle.PER_CLASS)
class VoltarParaCaixaIntegracaoTest extends TesteDeIntegracao {

    private static final String DESCRICAO_SIMPLES = "COMPRA PARA VOLTAR AO CAIXA";

    @Value("${local.server.port}")
    private int porta;

    @Autowired private PessoaRepository pessoaRepository;
    @Autowired private ContaRepository contaRepository;
    @Autowired private CartaoRepository cartaoRepository;
    @Autowired private TransacaoRepository transacaoRepository;

    private final HttpClient http = HttpClient.newHttpClient();
    private String tokenAdmin;

    private Long idSimples;
    private Long idNaoGasto;
    private Transacao parcela1;
    private Transacao parcela2;
    private Transacao parcela3;

    @BeforeAll
    void preparar() throws Exception {
        Pessoa dona = pessoaRepository.save(new Pessoa("Dona Voltar Caixa", TipoPessoa.PESSOA));
        Conta conta = contaRepository.save(new Conta("Banco Z", "Cartão Voltar Caixa", TipoConta.CARTAO_CREDITO));
        Cartao cartao = cartaoRepository.save(new Cartao(conta, "5544"));

        // Com dono e com nome dado à mão: NÃO tem pendência nenhuma (nem sem dono, nem sem nome)
        Transacao simples = transacao(conta, cartao, dona, "voltar-simples", "DESCRICAO DO BANCO SIMPLES",
                "2027-09-20T12:00:00Z", "80.00", null);
        simples.definirDescricao(DESCRICAO_SIMPLES, OrigemDescricao.MANUAL);
        idSimples = transacaoRepository.save(simples).getId();

        // Uma compra de 3 parcelas: a mesma descrição, o mesmo valor, uma por mês (sem data da compra)
        parcela1 = transacao(conta, cartao, dona, "voltar-p1", "LOJA PARCELADA VOLTAR", "2027-07-10T12:00:00Z", "60.00", 1);
        parcela2 = transacao(conta, cartao, dona, "voltar-p2", "LOJA PARCELADA VOLTAR", "2027-08-10T12:00:00Z", "60.00", 2);
        parcela3 = transacao(conta, cartao, dona, "voltar-p3", "LOJA PARCELADA VOLTAR", "2027-09-10T12:00:00Z", "60.00", 3);
        parcela1 = transacaoRepository.save(parcela1);
        parcela2 = transacaoRepository.save(parcela2);
        parcela3 = transacaoRepository.save(parcela3);

        // Não é gasto (ex.: pagamento de fatura): não passa pela caixa
        Transacao naoGasto = transacao(conta, cartao, dona, "voltar-nao-gasto", "PAGAMENTO DE FATURA VOLTAR",
                "2027-09-21T12:00:00Z", "500.00", null);
        naoGasto.definirClassificacao(TipoLancamento.PAGAMENTO_FATURA, false, OrigemClassificacao.MANUAL);
        idNaoGasto = transacaoRepository.save(naoGasto).getId();

        tokenAdmin = extrair(post("/api/auth/login",
                "{\"email\": \"" + ADMIN_EMAIL + "\", \"senha\": \"" + ADMIN_SENHA + "\"}", null).corpo(),
                "\"token\"\\s*:\\s*\"([^\"]+)\"");
    }

    @Test
    @DisplayName("Compra com dono e nome (sem pendência) volta para a caixa; confirmar de novo tira")
    void confirmarVoltarEConfirmarDeNovo() throws Exception {
        // Com dono e nome à mão ela não tem pendência nenhuma: não está na caixa
        assertThat(get("/api/caixa?tamanho=200").corpo()).doesNotContain(DESCRICAO_SIMPLES);

        Resposta confirmou = post("/api/caixa/" + idSimples + "/confirmar", "", tokenAdmin);
        assertThat(confirmou.corpo()).contains("\"confirmadas\":1");
        assertThat(transacaoRepository.findById(idSimples).orElseThrow().isRevisada()).isTrue();

        // Voltar: reaparece na caixa, com o motivo REVISAO_MANUAL, mesmo com dono e nome
        Resposta voltou = post("/api/caixa/" + idSimples + "/voltar", "", tokenAdmin);
        assertThat(voltou.status()).isEqualTo(200);
        assertThat(voltou.corpo()).contains("\"quantidade\":1").contains("\"revisada\":false");

        Resposta caixa = get("/api/caixa?tamanho=200");
        assertThat(caixa.corpo()).contains(DESCRICAO_SIMPLES).contains("REVISAO_MANUAL");
        assertThat(get("/api/caixa?motivo=REVISAO_MANUAL&tamanho=200").corpo()).contains(DESCRICAO_SIMPLES);
        assertThat(get("/api/caixa/resumo").corpo()).doesNotContain("\"revisaoManual\":0");

        Transacao depois = transacaoRepository.findById(idSimples).orElseThrow();
        assertThat(depois.isRevisada()).isFalse();
        assertThat(depois.getRevisadaEm()).isNull();
        assertThat(depois.isRevisarDeNovo()).isTrue();

        // Confirmar de novo: sai da caixa e a marca desliga
        post("/api/caixa/" + idSimples + "/confirmar", "", tokenAdmin);
        assertThat(get("/api/caixa?tamanho=200").corpo()).doesNotContain(DESCRICAO_SIMPLES);
        assertThat(transacaoRepository.findById(idSimples).orElseThrow().isRevisarDeNovo()).isFalse();
    }

    @Test
    @DisplayName("Compra parcelada: confirmar e voltar valem para todas as parcelas")
    void parceladaVaiEVoltaJunta() throws Exception {
        post("/api/caixa/" + parcela1.getId() + "/confirmar", "", tokenAdmin);
        assertThat(revisada(parcela1)).isTrue();
        assertThat(revisada(parcela2)).isTrue();
        assertThat(revisada(parcela3)).isTrue();

        // Volta pela parcela 2: as 3 voltam
        Resposta voltou = post("/api/caixa/" + parcela2.getId() + "/voltar", "", tokenAdmin);

        assertThat(voltou.status()).isEqualTo(200);
        assertThat(voltou.corpo()).contains("\"quantidade\":3");
        assertThat(revisada(parcela1)).isFalse();
        assertThat(revisada(parcela2)).isFalse();
        assertThat(revisada(parcela3)).isFalse();
        assertThat(get("/api/caixa?tamanho=200").corpo()).contains("LOJA PARCELADA VOLTAR");
    }

    @Test
    @DisplayName("O que não é gasto não passa pela caixa: voltar é recusado")
    void naoGastoERecusado() throws Exception {
        Resposta resposta = post("/api/caixa/" + idNaoGasto + "/voltar", "", tokenAdmin);

        assertThat(resposta.status()).isEqualTo(422);
        assertThat(resposta.corpo()).contains("Só gastos passam pela caixa");
    }

    @Test
    @DisplayName("Transação que não existe: 404")
    void inexistente() throws Exception {
        assertThat(post("/api/caixa/999999999/voltar", "", tokenAdmin).status()).isEqualTo(404);
    }

    // ------------------------------------------------------------------

    private Long salvar(Conta conta, Cartao cartao, Pessoa dona, String id, String descricao, String data,
                        String valor, Integer parcela) {
        return transacaoRepository.save(transacao(conta, cartao, dona, id, descricao, data, valor, parcela)).getId();
    }

    /** Uma compra do cartão com dono (à mão) e sem regra: está na caixa por SEM_LEGENDA. */
    private Transacao transacao(Conta conta, Cartao cartao, Pessoa dona, String id, String descricao, String data,
                                String valor, Integer parcela) {
        Transacao t = new Transacao(id, conta, Instant.parse(data), new BigDecimal(valor), descricao,
                TipoMovimento.DEBITO, StatusTransacao.CONFIRMADA);
        t.setCartao(cartao);
        t.definirPessoa(dona, OrigemPessoa.MANUAL);
        if (parcela != null) {
            t.setParcela(parcela.shortValue(), (short) 3);
        }
        return t;
    }

    private boolean revisada(Transacao t) {
        return transacaoRepository.findById(t.getId()).orElseThrow().isRevisada();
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
