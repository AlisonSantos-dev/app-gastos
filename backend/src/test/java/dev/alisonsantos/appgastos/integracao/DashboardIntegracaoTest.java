package dev.alisonsantos.appgastos.integracao;

import dev.alisonsantos.appgastos.TesteDeIntegracao;
import dev.alisonsantos.appgastos.acesso.PerfilAcessoRepository;
import dev.alisonsantos.appgastos.cartao.Cartao;
import dev.alisonsantos.appgastos.cartao.CartaoRepository;
import dev.alisonsantos.appgastos.conta.Conta;
import dev.alisonsantos.appgastos.conta.ContaRepository;
import dev.alisonsantos.appgastos.conta.TipoConta;
import dev.alisonsantos.appgastos.divisao.ParteCalculada;
import dev.alisonsantos.appgastos.fatura.Fatura;
import dev.alisonsantos.appgastos.fatura.FaturaRepository;
import dev.alisonsantos.appgastos.fechamento.Fechamento;
import dev.alisonsantos.appgastos.fechamento.FechamentoRepository;
import dev.alisonsantos.appgastos.fechamento.LinhaFechamento;
import dev.alisonsantos.appgastos.fechamento.OrigemItem;
import dev.alisonsantos.appgastos.pessoa.Pessoa;
import dev.alisonsantos.appgastos.pessoa.PessoaRepository;
import dev.alisonsantos.appgastos.pessoa.TipoPessoa;
import dev.alisonsantos.appgastos.transacao.OrigemPessoa;
import dev.alisonsantos.appgastos.transacao.StatusTransacao;
import dev.alisonsantos.appgastos.transacao.TipoMovimento;
import dev.alisonsantos.appgastos.transacao.Transacao;
import dev.alisonsantos.appgastos.transacao.TransacaoRepository;
import dev.alisonsantos.appgastos.usuario.Usuario;
import dev.alisonsantos.appgastos.usuario.UsuarioRepository;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestInstance;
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
import java.time.Instant;
import java.time.LocalDate;
import java.time.YearMonth;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * O dashboard de ponta a ponta, num mês só dele (maio de 2029):
 *
 *   abril: parcela 1/4 da "LOJA PAINEL" (100,00, do Dono) e um mercado da Outra (50,00)
 *   maio:  mercado do Dono (200,00), streaming dividido meio a meio (90,00),
 *          a parcela 2/4 da "LOJA PAINEL" (100,00) e uma compra SEM categoria da Outra (10,00)
 *
 * As faturas foram criadas pelo app (sem o id da Pluggy): são faturas ABERTAS.
 *
 * Maio está PUBLICADO só com as linhas do Dono (o membro só vê o publicado).
 */
@DisplayName("Dashboard de ponta a ponta")
@TestInstance(TestInstance.Lifecycle.PER_CLASS)
class DashboardIntegracaoTest extends TesteDeIntegracao {

    private static final YearMonth MAIO = YearMonth.of(2029, 5);
    private static final String DONO_EMAIL = "dono.painel@teste.com";
    private static final String DONO_SENHA = "SenhaPainel123";

    @Value("${local.server.port}")
    private int porta;

    @Autowired private PessoaRepository pessoaRepository;
    @Autowired private PerfilAcessoRepository perfilRepository;
    @Autowired private ContaRepository contaRepository;
    @Autowired private CartaoRepository cartaoRepository;
    @Autowired private FaturaRepository faturaRepository;
    @Autowired private TransacaoRepository transacaoRepository;
    @Autowired private FechamentoRepository fechamentoRepository;
    @Autowired private UsuarioRepository usuarioRepository;
    @Autowired private PasswordEncoder passwordEncoder;

    private final HttpClient http = HttpClient.newHttpClient();

    private Pessoa outra;
    private Long idMercado;
    private String tokenAdmin;
    private String tokenDono;

    @BeforeAll
    void preparar() throws Exception {
        Pessoa dono = pessoaRepository.save(new Pessoa("Dono Painel", TipoPessoa.PESSOA));
        outra = pessoaRepository.save(new Pessoa("Outra Painel", TipoPessoa.PESSOA));
        usuarioRepository.save(new Usuario(DONO_EMAIL, passwordEncoder.encode(DONO_SENHA), perfilMembro(), dono));

        Conta conta = contaRepository.save(new Conta("Banco P", "Cartão Painel", TipoConta.CARTAO_CREDITO));
        Cartao cartao = cartaoRepository.save(new Cartao(conta, "5555"));
        Fatura abril = faturaRepository.save(new Fatura(conta, LocalDate.of(2029, 4, 10)));
        Fatura maio = faturaRepository.save(new Fatura(conta, LocalDate.of(2029, 5, 10)));

        compra("painel-1", conta, cartao, abril, "LOJA PAINEL 1/4", "100.00", "Casa", dono, (short) 1);
        compra("painel-2", conta, cartao, abril, "MERCADO DA OUTRA", "50.00", "Mercado", outra, null);
        Transacao mercado = compra("painel-3", conta, cartao, maio, "MERCADO DO DONO", "200.00", "Mercado", dono, null);
        idMercado = mercado.getId();
        Transacao parcela = compra("painel-4", conta, cartao, maio, "LOJA PAINEL 2/4", "100.00", "Casa", dono, (short) 2);
        compra("painel-6", conta, cartao, maio, "PADARIA SEM CATEGORIA", "10.00", null, outra, null);

        Transacao streaming = new Transacao("painel-5", conta, Instant.parse("2029-04-20T12:00:00Z"),
                new BigDecimal("90.00"), "STREAMING PAINEL", TipoMovimento.DEBITO, StatusTransacao.CONFIRMADA);
        streaming.setFatura(maio);
        streaming.setCartao(cartao);
        streaming.setCategoria("Streaming");
        streaming.aplicarDivisao(List.of(
                new ParteCalculada(dono, new BigDecimal("45.00"), new BigDecimal("0.5")),
                new ParteCalculada(outra, new BigDecimal("45.00"), new BigDecimal("0.5"))), OrigemPessoa.MANUAL);
        streaming = transacaoRepository.save(streaming);

        // Maio publicado: as linhas do Dono (o que o membro vai ver)
        fechamentoRepository.save(new Fechamento(MAIO, List.of(
                linha(dono, mercado.getId(), "Mercado do Dono", "200.00"),
                linha(dono, streaming.getId(), "Streaming", "45.00"),
                linha(dono, parcela.getId(), "Loja Painel 2/4", "100.00"))));

        tokenAdmin = login(ADMIN_EMAIL, ADMIN_SENHA);
        tokenDono = login(DONO_EMAIL, DONO_SENHA);
    }

    @Test
    @DisplayName("Admin: total do mês, comparação, categorias e as parcelas que faltam")
    void admin() throws Exception {
        Resposta r = get("/api/dashboard/2029-05", tokenAdmin);

        assertThat(r.status()).isEqualTo(200);
        assertThat(numero(r.corpo(), "total")).isEqualByComparingTo("400.00");
        assertThat(numero(r.corpo(), "totalMesAnterior")).isEqualByComparingTo("150.00");
        assertThat(numero(r.corpo(), "totalComprometido")).isEqualByComparingTo("200.00");
        assertThat(r.corpo())
                .contains("\"categoria\":\"Mercado\"")
                .contains("\"categoria\":\"Streaming\"")
                .contains("\"categoria\":\"Sem categoria\"")
                .contains("\"faturaAberta\":true")
                .contains("\"nome\":\"Outra Painel\"")
                .contains("\"cartao\":\"5555\"")
                .contains("\"parcelaAtual\":2")
                .contains("\"termina\":\"2029-07\"");
    }

    @Test
    @DisplayName("Admin com filtro: só a parte da pessoa (metade do streaming)")
    void adminFiltrado() throws Exception {
        Resposta r = get("/api/dashboard/2029-05?pessoaId=" + outra.getId(), tokenAdmin);

        assertThat(r.status()).isEqualTo(200);
        assertThat(numero(r.corpo(), "total")).isEqualByComparingTo("55.00");
        assertThat(numero(r.corpo(), "totalMesAnterior")).isEqualByComparingTo("50.00");
        assertThat(r.corpo()).doesNotContain("Dono Painel");
    }

    @Test
    @DisplayName("Membro: só a parte dele e só dos meses publicados")
    void membro() throws Exception {
        Resposta r = get("/api/eu/dashboard/2029-05", tokenDono);

        assertThat(r.status()).isEqualTo(200);
        assertThat(numero(r.corpo(), "total")).isEqualByComparingTo("345.00");
        // Abril não foi publicado: para o membro, ele não existe
        assertThat(numero(r.corpo(), "totalMesAnterior")).isEqualByComparingTo("0");
        assertThat(numero(r.corpo(), "totalComprometido")).isEqualByComparingTo("200.00");
        assertThat(r.corpo()).doesNotContain("Outra Painel").contains("\"categoria\":\"Streaming\"")
                // Mês publicado nunca está "aberto" para o membro
                .contains("\"faturaAberta\":false");
    }

    @Test
    @DisplayName("O clique na categoria: as compras daquela categoria (ou sem categoria) no mês da fatura")
    void transacoesPorCategoria() throws Exception {
        Resposta mercado = get("/api/transacoes?tipoConta=CARTAO_CREDITO&competencia=2029-05&categoria=mercado", tokenAdmin);
        Resposta semCategoria = get("/api/transacoes?tipoConta=CARTAO_CREDITO&competencia=2029-05&semCategoria=true", tokenAdmin);

        assertThat(mercado.status()).isEqualTo(200);
        assertThat(mercado.corpo()).contains("MERCADO DO DONO")
                .doesNotContain("MERCADO DA OUTRA")   // é de abril
                .doesNotContain("STREAMING PAINEL");
        assertThat(semCategoria.corpo()).contains("PADARIA SEM CATEGORIA").doesNotContain("MERCADO DO DONO");
    }

    @Test
    @DisplayName("Uma transação pelo id (o editor da Caixa); id que não existe dá 404")
    void transacaoPorId() throws Exception {
        Resposta r = get("/api/transacoes/" + idMercado, tokenAdmin);

        assertThat(r.status()).isEqualTo(200);
        assertThat(r.corpo()).contains("MERCADO DO DONO").contains("\"categoria\":\"Mercado\"");
        assertThat(get("/api/transacoes/999999999", tokenAdmin).status()).isEqualTo(404);
        assertThat(get("/api/transacoes/" + idMercado, tokenDono).status()).isEqualTo(403);
    }

    @Test
    @DisplayName("Membro não acessa o dashboard do admin (403)")
    void membroNoDashboardDoAdmin() throws Exception {
        assertThat(get("/api/dashboard/2029-05", tokenDono).status()).isEqualTo(403);
    }

    // ------------------------------------------------------------------
    // Apoio
    // ------------------------------------------------------------------

    private Transacao compra(String id, Conta conta, Cartao cartao, Fatura fatura, String descricao, String valor,
                             String categoria, Pessoa pessoa, Short parcela) {
        Transacao t = new Transacao(id, conta, Instant.parse("2029-04-01T12:00:00Z"), new BigDecimal(valor),
                descricao, TipoMovimento.DEBITO, StatusTransacao.CONFIRMADA);
        t.setFatura(fatura);
        t.setCartao(cartao);
        t.setCategoria(categoria);
        t.definirPessoa(pessoa, OrigemPessoa.MANUAL);
        if (parcela != null) {
            t.setParcela(parcela, (short) 4);
        }
        return transacaoRepository.save(t);
    }

    private static LinhaFechamento linha(Pessoa pessoa, Long transacaoId, String descricao, String valor) {
        BigDecimal v = new BigDecimal(valor);
        return new LinhaFechamento(pessoa, OrigemItem.CARTAO, transacaoId, null, LocalDate.of(2029, 4, 20),
                descricao, null, v, v, false);
    }

    /** O número de um campo do topo da resposta (o primeiro que aparece com esse nome). */
    private static BigDecimal numero(String json, String campo) {
        Matcher m = Pattern.compile("\"" + campo + "\":(-?[0-9.]+)").matcher(json);
        assertThat(m.find()).as("campo %s em %s", campo, json).isTrue();
        return new BigDecimal(m.group(1));
    }

    private record Resposta(int status, String corpo) {
    }

    private String login(String email, String senha) throws Exception {
        Resposta r = enviar(HttpRequest.newBuilder(URI.create("http://localhost:" + porta + "/api/auth/login"))
                .header("Content-Type", "application/json")
                .POST(HttpRequest.BodyPublishers.ofString(
                        "{\"email\": \"" + email + "\", \"senha\": \"" + senha + "\"}", StandardCharsets.UTF_8)));
        assertThat(r.status()).as("login de %s", email).isEqualTo(200);
        Matcher token = Pattern.compile("\"token\"\\s*:\\s*\"([^\"]+)\"").matcher(r.corpo());
        assertThat(token.find()).isTrue();
        return token.group(1);
    }

    private Resposta get(String caminho, String token) throws IOException, InterruptedException {
        return enviar(HttpRequest.newBuilder(URI.create("http://localhost:" + porta + caminho))
                .header("Authorization", "Bearer " + token).GET());
    }

    private Resposta enviar(HttpRequest.Builder builder) throws IOException, InterruptedException {
        HttpResponse<String> resposta = http.send(builder.build(), HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8));
        return new Resposta(resposta.statusCode(), resposta.body());
    }

    /** O perfil "Membro" semeado pela migration V19. */
    private dev.alisonsantos.appgastos.acesso.PerfilAcesso perfilMembro() {
        return perfilRepository.findByNomeIgnoreCase("Membro").orElseThrow();
    }
}
