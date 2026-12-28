package dev.alisonsantos.appgastos.integracao;

import dev.alisonsantos.appgastos.TesteDeIntegracao;
import dev.alisonsantos.appgastos.acesso.PerfilAcesso;
import dev.alisonsantos.appgastos.acesso.PerfilAcessoRepository;
import dev.alisonsantos.appgastos.acesso.Permissao;
import dev.alisonsantos.appgastos.cartao.Cartao;
import dev.alisonsantos.appgastos.cartao.CartaoRepository;
import dev.alisonsantos.appgastos.cartao.ModoDono;
import dev.alisonsantos.appgastos.contestacao.Contestacao;
import dev.alisonsantos.appgastos.contestacao.ContestacaoRepository;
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
import dev.alisonsantos.appgastos.integracao.ApiDeTeste.Resposta;
import dev.alisonsantos.appgastos.pessoa.Pessoa;
import dev.alisonsantos.appgastos.pessoa.PessoaRepository;
import dev.alisonsantos.appgastos.pessoa.TipoPessoa;
import dev.alisonsantos.appgastos.recebimento.Recebimento;
import dev.alisonsantos.appgastos.recebimento.RecebimentoRepository;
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
import org.springframework.transaction.support.TransactionTemplate;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.time.YearMonth;
import java.util.EnumSet;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * O escopo por pessoa de ponta a ponta: um perfil com as telas de compras mas SEM DADOS_FAMILIA_VER
 * vê e altera só o que é da própria pessoa.
 *
 * Tudo em janeiro e fevereiro de 2031 (nenhum outro teste usa). Fevereiro é PUBLICADO.
 *
 * Quem lê (Ana, restrita) e quem escreve (Dora, restrita) são pessoas diferentes, para as escritas dos
 * testes não mudarem o que as leituras esperam.
 *
 *   cartão X (7001): dono padrão = Ana                  cartão Y (7002): sem ligação com ninguém
 *   cartão Z (7003): PERGUNTAR, candidatas Ana e Beto   cartão W (7004): sem ligação, só compras do Beto
 *
 * Janeiro, o que a Ana enxerga:
 *   sim  Y, dona Ana 10,00                  não  Y, dono Beto 20,00
 *   sim  Y, dividida Ana/Beto 30,00         não  Y, dividida Beto/Caio 40,00
 *   não  Y, sem dono 50,00 (nenhuma ligação)
 *   sim  X, sem dono 60,00 (dono padrão do cartão é a Ana)
 *   sim  Z, sem dono 70,00 (candidata do cartão)
 *   não  X, dono Beto 80,00 (já tem dono: o cartão não conta mais)
 *   não  W, dono Beto 90,00         não  um Pix na conta corrente
 */
@DisplayName("Escopo por pessoa (perfil sem DADOS_FAMILIA_VER)")
@TestInstance(TestInstance.Lifecycle.PER_CLASS)
class EscopoPorPessoaIntegracaoTest extends TesteDeIntegracao {

    private static final String SENHA = "SenhaEscopo123";
    private static final YearMonth FEVEREIRO = YearMonth.of(2031, 2);

    @Value("${local.server.port}")
    private int porta;

    @Autowired private PessoaRepository pessoaRepository;
    @Autowired private PerfilAcessoRepository perfilRepository;
    @Autowired private UsuarioRepository usuarioRepository;
    @Autowired private PasswordEncoder passwordEncoder;
    @Autowired private ContaRepository contaRepository;
    @Autowired private CartaoRepository cartaoRepository;
    @Autowired private FaturaRepository faturaRepository;
    @Autowired private TransacaoRepository transacaoRepository;
    @Autowired private FechamentoRepository fechamentoRepository;
    @Autowired private RecebimentoRepository recebimentoRepository;
    @Autowired private ContestacaoRepository contestacaoRepository;
    @Autowired private TransactionTemplate transacao;

    private ApiDeTeste api;
    private String tokenAdmin;
    private String tokenAna;
    private String tokenDora;
    private String tokenBeto;

    private Pessoa ana;
    private Pessoa beto;
    private Pessoa caio;
    private Pessoa dora;
    private Pessoa eva;

    private Conta contaCredito;
    private Conta contaCorrente;
    private Cartao cartaoX;
    private Cartao cartaoY;
    private Cartao cartaoZ;
    private Cartao cartaoW;
    private Fatura janeiro;
    private Fatura fevereiro;

    private Transacao anaDona;
    private Transacao betoDono;
    private Transacao divididaAnaBeto;
    private Transacao divididaBetoCaio;
    private Transacao semDonoSemLigacao;
    private Transacao semDonoCartaoDaAna;
    private Transacao semDonoUber;
    private Transacao betoNoCartaoDaAna;
    private Transacao betoCartaoW;
    private Transacao pixContaCorrente;
    private Transacao anaFevereiro;

    @BeforeAll
    void preparar() throws Exception {
        api = new ApiDeTeste(porta);
        tokenAdmin = api.token(ADMIN_EMAIL, ADMIN_SENHA);

        PerfilAcesso restrito = perfilRepository.save(new PerfilAcesso("TPE Telas por pessoa", EnumSet.of(
                Permissao.CAIXA_VER, Permissao.CAIXA_EDITAR, Permissao.TRANSACOES_VER, Permissao.TRANSACOES_EDITAR,
                Permissao.FECHAMENTO_VER, Permissao.RECEBIMENTOS_VER, Permissao.RECEBIMENTOS_EDITAR,
                Permissao.CONTESTACOES_VER, Permissao.CONTESTACOES_EDITAR)));

        ana = pessoa("Escopo Ana");
        beto = pessoa("Escopo Beto");
        caio = pessoa("Escopo Caio");
        dora = pessoa("Escopo Dora");
        eva = pessoa("Escopo Eva");
        tokenAna = usuario("escopo.ana@teste.com", restrito, ana);
        tokenBeto = usuario("escopo.beto@teste.com", restrito, beto);
        tokenDora = usuario("escopo.dora@teste.com", restrito, dora);

        contaCredito = contaRepository.save(new Conta("Banco Escopo", "Cartão Escopo", TipoConta.CARTAO_CREDITO));
        contaCorrente = contaRepository.save(new Conta("Banco Escopo", "Conta Escopo", TipoConta.CORRENTE));

        cartaoX = new Cartao(contaCredito, "7001");
        cartaoX.setDonoPadrao(ana);
        cartaoX = cartaoRepository.save(cartaoX);
        cartaoY = cartaoRepository.save(new Cartao(contaCredito, "7002"));
        cartaoZ = new Cartao(contaCredito, "7003");
        cartaoZ.setModoDono(ModoDono.PERGUNTAR);
        cartaoZ.definirCandidatos(List.of(ana, beto));
        cartaoZ = cartaoRepository.save(cartaoZ);
        cartaoW = cartaoRepository.save(new Cartao(contaCredito, "7004"));

        janeiro = faturaRepository.save(new Fatura(contaCredito, LocalDate.of(2031, 1, 10)));
        fevereiro = faturaRepository.save(new Fatura(contaCredito, LocalDate.of(2031, 2, 10)));

        anaDona = compra("esc-1", cartaoY, janeiro, "COMPRA DA ANA", "10.00", ana);
        betoDono = compra("esc-2", cartaoY, janeiro, "COMPRA DO BETO", "20.00", beto);
        divididaAnaBeto = dividida("esc-3", cartaoY, janeiro, "DIVIDIDA ANA BETO", "30.00", ana, beto);
        divididaBetoCaio = dividida("esc-4", cartaoY, janeiro, "DIVIDIDA BETO CAIO", "40.00", beto, caio);
        semDonoSemLigacao = compra("esc-5", cartaoY, janeiro, "SEM DONO SEM LIGACAO", "50.00", null);
        semDonoCartaoDaAna = compra("esc-6", cartaoX, janeiro, "SEM DONO CARTAO DA ANA", "60.00", null);
        semDonoUber = compra("esc-7", cartaoZ, janeiro, "UBER SEM DONO", "70.00", null);
        betoNoCartaoDaAna = compra("esc-8", cartaoX, janeiro, "BETO NO CARTAO DA ANA", "80.00", beto);
        betoCartaoW = compra("esc-9", cartaoW, janeiro, "BETO NO CARTAO W", "90.00", beto);
        anaFevereiro = compra("esc-10", cartaoY, fevereiro, "COMPRA FEVEREIRO DA ANA", "15.00", ana);

        pixContaCorrente = transacaoRepository.save(new Transacao("esc-pix", contaCorrente,
                Instant.parse("2031-01-15T12:00:00Z"), new BigDecimal("100.00"), "PIX CONTA CORRENTE ESCOPO",
                TipoMovimento.DEBITO, StatusTransacao.CONFIRMADA));

        // Fevereiro publicado: uma linha da Ana (15) e uma do Beto (25)
        fechamentoRepository.save(new Fechamento(FEVEREIRO, List.of(
                linha(ana, anaFevereiro.getId(), "Compra fevereiro da Ana", "15.00"),
                linha(beto, null, "Compra fevereiro do Beto", "25.00"))));
    }

    // ------------------------------------------------------------------
    // Leitura
    // ------------------------------------------------------------------

    @Test
    @DisplayName("Lista de compras: só dona, parte da divisão ou cartão ligado (compra sem dono); nunca a conta corrente")
    void listaDeCompras() throws Exception {
        Resposta daAna = api.get("/api/transacoes?competencia=2031-01&tamanho=200", tokenAna);

        assertThat(daAna.status()).isEqualTo(200);
        assertThat(daAna.corpo())
                .contains("COMPRA DA ANA", "DIVIDIDA ANA BETO", "SEM DONO CARTAO DA ANA", "UBER SEM DONO")
                .doesNotContain("COMPRA DO BETO", "DIVIDIDA BETO CAIO", "SEM DONO SEM LIGACAO",
                        "BETO NO CARTAO DA ANA", "BETO NO CARTAO W");
        // Fevereiro também é dela (o mês publicado limita a escrita, não a leitura)
        assertThat(api.get("/api/transacoes?competencia=2031-02&tamanho=200", tokenAna).corpo())
                .contains("COMPRA FEVEREIRO DA ANA");

        // Quem vê a família toda enxerga tudo
        Resposta admin = api.get("/api/transacoes?competencia=2031-01&tamanho=200", tokenAdmin);
        assertThat(admin.corpo()).contains("COMPRA DA ANA", "COMPRA DO BETO", "DIVIDIDA BETO CAIO",
                "SEM DONO SEM LIGACAO", "BETO NO CARTAO DA ANA", "BETO NO CARTAO W");
    }

    @Test
    @DisplayName("A conta corrente é da família: o restrito nunca a recebe, mesmo pedindo")
    void contaCorrenteFicaDeFora() throws Exception {
        Resposta r = api.get("/api/transacoes?tipoConta=CORRENTE&tamanho=200", tokenAna);

        assertThat(r.status()).isEqualTo(200);
        assertThat(r.corpo()).doesNotContain("PIX CONTA CORRENTE ESCOPO");
        assertThat(api.get("/api/transacoes/" + pixContaCorrente.getId(), tokenAna).status()).isEqualTo(404);
        assertThat(api.get("/api/transacoes?tipoConta=CORRENTE&tamanho=200", tokenAdmin).corpo())
                .contains("PIX CONTA CORRENTE ESCOPO");
    }

    @Test
    @DisplayName("Uma compra pelo id: a da própria pessoa abre; a alheia dá 404, como se não existisse")
    void compraPorId() throws Exception {
        assertThat(api.get("/api/transacoes/" + anaDona.getId(), tokenAna).status()).isEqualTo(200);
        assertThat(api.get("/api/transacoes/" + divididaAnaBeto.getId(), tokenAna).status()).isEqualTo(200);
        assertThat(api.get("/api/transacoes/" + semDonoCartaoDaAna.getId(), tokenAna).status()).isEqualTo(200);
        assertThat(api.get("/api/transacoes/" + semDonoUber.getId(), tokenAna).status()).isEqualTo(200);

        for (Transacao alheia : List.of(betoDono, divididaBetoCaio, semDonoSemLigacao, betoNoCartaoDaAna)) {
            assertThat(api.get("/api/transacoes/" + alheia.getId(), tokenAna).status())
                    .as(alheia.getDescricaoBanco()).isEqualTo(404);
            assertThat(api.get("/api/transacoes/" + alheia.getId(), tokenAdmin).status()).isEqualTo(200);
        }
    }

    @Test
    @DisplayName("O cartão ligado só vale para compra SEM dono: com dono ou divisão, quem vê são os envolvidos")
    void cartaoLigadoSoParaCompraSemDono() throws Exception {
        // O Uber sem dono aparece para as duas candidatas
        assertThat(api.get("/api/transacoes/" + semDonoUber.getId(), tokenAna).status()).isEqualTo(200);
        assertThat(api.get("/api/transacoes/" + semDonoUber.getId(), tokenBeto).status()).isEqualTo(200);
        // O Beto é dono de uma compra no cartão da Ana: a Ana não vê, o Beto vê
        assertThat(api.get("/api/transacoes/" + betoNoCartaoDaAna.getId(), tokenAna).status()).isEqualTo(404);
        assertThat(api.get("/api/transacoes/" + betoNoCartaoDaAna.getId(), tokenBeto).status()).isEqualTo(200);
        // O Beto também não vê o que é só do cartão da Ana sem dono
        assertThat(api.get("/api/transacoes/" + semDonoCartaoDaAna.getId(), tokenBeto).status()).isEqualTo(404);
    }

    @Test
    @DisplayName("Caixa: a lista e os contadores (total e sem dono) contam só o que a pessoa enxerga")
    void caixaListaEContadores() throws Exception {
        Resposta lista = api.get("/api/caixa?tamanho=200", tokenAna);
        assertThat(lista.status()).isEqualTo(200);
        assertThat(lista.corpo()).contains("COMPRA DA ANA", "UBER SEM DONO")
                .doesNotContain("COMPRA DO BETO", "SEM DONO SEM LIGACAO");

        // Pendentes da Ana: anaDona, divididaAnaBeto, semDonoCartaoDaAna, semDonoUber, anaFevereiro
        Resposta resumo = api.get("/api/caixa/resumo", tokenAna);
        assertThat(numero(resumo.corpo(), "total")).isEqualTo(5);
        assertThat(numero(resumo.corpo(), "semDono")).isEqualTo(2); // o do cartão dela e o Uber

        // O admin conta mais (as de todos, e as de outros testes)
        assertThat(numero(api.get("/api/caixa/resumo", tokenAdmin).corpo(), "total")).isGreaterThan(5);
    }

    @Test
    @DisplayName("Contas e cartões: só os ligados à pessoa ou com compras dela; o cartão sem ligação é 404")
    void contasECartoes() throws Exception {
        Resposta cartoes = api.get("/api/cartoes", tokenAna);
        assertThat(cartoes.status()).isEqualTo(200);
        assertThat(cartoes.corpo()).contains("7001", "7002", "7003").doesNotContain("7004");
        assertThat(api.get("/api/cartoes/" + cartaoW.getId(), tokenAna).status()).isEqualTo(404);
        assertThat(api.get("/api/cartoes/" + cartaoX.getId(), tokenAna).status()).isEqualTo(200);

        Resposta contas = api.get("/api/contas", tokenAna);
        assertThat(contas.corpo()).contains("Cartão Escopo").doesNotContain("Conta Escopo").doesNotContain("7004");
        assertThat(api.get("/api/cartoes", tokenAdmin).corpo()).contains("7004");

        // As sugestões de nome também só valem para compras dela
        assertThat(api.get("/api/transacoes/" + betoDono.getId() + "/sugestoes", tokenAna).status()).isEqualTo(404);
    }

    @Test
    @DisplayName("Fechamento: só a linha dela (sem 'sem dono', conferência nem alertas) e bate com o dashboard")
    void fechamentoDaPessoa() throws Exception {
        Resposta daAna = api.get("/api/fechamentos/2031-01", tokenAna);
        assertThat(daAna.status()).isEqualTo(200);
        assertThat(daAna.corpo()).contains("Escopo Ana").doesNotContain("Escopo Beto").doesNotContain("Escopo Caio")
                .contains("\"semDono\":null").contains("\"alertas\":[]").contains("\"conferencia\":[]");
        // Ana: 10,00 (dona) + 15,00 (metade da divisão com o Beto)
        assertThat(numero(daAna.corpo(), "totalGeral")).isEqualTo(25.0);

        // O fechamento e o dashboard usam as mesmas partes: batem
        Resposta dashboard = api.get("/api/dashboard/2031-01?pessoaId=" + ana.getId(), tokenAdmin);
        assertThat(numero(dashboard.corpo(), "total")).isEqualTo(25.0);

        // O admin vê todos: 10+20+30+40+50+60+70+80+90 = 450
        Resposta admin = api.get("/api/fechamentos/2031-01", tokenAdmin);
        assertThat(admin.corpo()).contains("Escopo Ana", "Escopo Beto", "Escopo Caio");
        // (pelo menos: os testes de escrita da Dora, que rodam em qualquer ordem, também usam janeiro)
        assertThat(numero(admin.corpo(), "totalGeral")).isGreaterThanOrEqualTo(450.0);

        // Os itens: o restrito só recebe os dele, não importa o que peça
        Resposta itens = api.get("/api/fechamentos/2031-01/itens?pessoaId=" + beto.getId(), tokenAna);
        assertThat(itens.corpo()).contains("COMPRA DA ANA").doesNotContain("COMPRA DO BETO");
        Resposta semDono = api.get("/api/fechamentos/2031-01/itens?semDono=true", tokenAna);
        assertThat(semDono.corpo()).doesNotContain("SEM DONO SEM LIGACAO");
    }

    @Test
    @DisplayName("Recebimentos: o painel mostra só a linha dela; registrar e remover só os dela; Pix só com a família")
    void recebimentos() throws Exception {
        Resposta daAna = api.get("/api/recebimentos/competencias/2031-02", tokenAna);
        assertThat(daAna.status()).isEqualTo(200);
        assertThat(daAna.corpo()).contains("Escopo Ana").doesNotContain("Escopo Beto");
        assertThat(numero(daAna.corpo(), "totalDevido")).isEqualTo(15.0);

        Resposta admin = api.get("/api/recebimentos/competencias/2031-02", tokenAdmin);
        assertThat(admin.corpo()).contains("Escopo Ana", "Escopo Beto");
        assertThat(numero(admin.corpo(), "totalDevido")).isEqualTo(40.0);

        // Os Pix recebidos são da conta corrente da família
        assertThat(api.get("/api/recebimentos/sugestoes", tokenAna).status()).isEqualTo(403);

        // Registrar para outra pessoa: 404. Para si: ok.
        String paraBeto = "{\"pessoaId\": " + beto.getId() + ", \"competencia\": \"2031-02\", \"valor\": 5.00}";
        String paraAna = "{\"pessoaId\": " + ana.getId() + ", \"competencia\": \"2031-02\", \"valor\": 5.00}";
        assertThat(api.post("/api/recebimentos", paraBeto, tokenAna).status()).isEqualTo(404);
        Resposta criado = api.post("/api/recebimentos", paraAna, tokenAna);
        assertThat(criado.status()).isEqualTo(201);
        // ... sem ligar a um Pix da conta corrente
        String comPix = "{\"pessoaId\": " + ana.getId() + ", \"competencia\": \"2031-02\", \"valor\": 5.00, \"transacaoId\": "
                + pixContaCorrente.getId() + "}";
        assertThat(api.post("/api/recebimentos", comPix, tokenAna).status()).isEqualTo(404);

        // Remover: o dela pode; o do Beto, 404
        Recebimento doBeto = recebimentoRepository.save(new Recebimento(beto, FEVEREIRO, new BigDecimal("7.00"),
                LocalDate.of(2031, 2, 20), null, null));
        assertThat(api.delete("/api/recebimentos/" + doBeto.getId(), tokenAna).status()).isEqualTo(404);
        assertThat(api.delete("/api/recebimentos/" + criado.id(), tokenAna).status()).isEqualTo(204);
        assertThat(api.delete("/api/recebimentos/" + doBeto.getId(), tokenAdmin).status()).isEqualTo(204);
    }

    @Test
    @DisplayName("Contestações: lista e responde só as da própria pessoa")
    void contestacoes() throws Exception {
        Contestacao daAna = contestacaoRepository.save(new Contestacao(ana, FEVEREIRO, anaFevereiro.getId(),
                "CONTESTACAO DA ANA", new BigDecimal("15.00"), null));
        Contestacao doBeto = contestacaoRepository.save(new Contestacao(beto, FEVEREIRO, betoCartaoW.getId(),
                "CONTESTACAO DO BETO", new BigDecimal("25.00"), null));

        Resposta lista = api.get("/api/contestacoes", tokenAna);
        assertThat(lista.corpo()).contains("CONTESTACAO DA ANA").doesNotContain("CONTESTACAO DO BETO");
        assertThat(api.get("/api/contestacoes", tokenAdmin).corpo()).contains("CONTESTACAO DA ANA", "CONTESTACAO DO BETO");

        String resposta = "{\"aceita\": false, \"resposta\": \"era dela mesmo\"}";
        assertThat(api.post("/api/contestacoes/" + doBeto.getId() + "/resolver", resposta, tokenAna).status()).isEqualTo(404);
        assertThat(api.post("/api/contestacoes/" + daAna.getId() + "/resolver", resposta, tokenAna).status()).isEqualTo(200);
    }

    @Test
    @DisplayName("O que é da família toda segue exigindo DADOS_FAMILIA_VER (403 para o restrito)")
    void aFamiliaContinuaFechada() throws Exception {
        assertThat(api.post("/api/caixa/confirmar-ate", "{\"data\": \"2031-01-31\"}", tokenAna).status()).isEqualTo(403);
        assertThat(api.post("/api/fechamentos/2031-01/publicar", null, tokenAna).status()).isEqualTo(403);
        assertThat(api.get("/api/faturas?contaId=" + contaCredito.getId(), tokenAna).status()).isEqualTo(403);
        assertThat(api.get("/api/regras", tokenAna).status()).isEqualTo(403);
        assertThat(api.get("/api/sync/ultima", tokenAna).status()).isEqualTo(403);
        // Ler a lista de pessoas é preciso para dividir uma compra
        assertThat(api.get("/api/pessoas", tokenAna).status()).isEqualTo(200);
    }

    // ------------------------------------------------------------------
    // Escrita
    // ------------------------------------------------------------------

    @Test
    @DisplayName("Compra de outra pessoa: editar, dividir, definir dono, salvar e confirmar respondem 404 e nada muda")
    void escritaEmCompraAlheia() throws Exception {
        Long id = betoDono.getId();

        assertThat(api.enviar("PATCH", "/api/transacoes/" + id, "{\"descricao\": \"INVADIDA\"}", tokenAna).status()).isEqualTo(404);
        assertThat(api.put("/api/transacoes/" + id + "/divisao", dividirEntre(ana, beto), tokenAna).status()).isEqualTo(404);
        assertThat(api.post("/api/caixa/" + id + "/dono", "{\"pessoaId\": " + ana.getId() + "}", tokenAna).status()).isEqualTo(404);
        assertThat(api.post("/api/caixa/" + id + "/confirmar", null, tokenAna).status()).isEqualTo(404);
        assertThat(api.post("/api/caixa/" + id + "/voltar", null, tokenAna).status()).isEqualTo(404);
        assertThat(api.post("/api/transacoes/" + id + "/salvar",
                "{\"descricao\": \"INVADIDA\", \"confirmar\": true}", tokenAna).status()).isEqualTo(404);

        // Em lote, o que não é dela vira aviso (nada é confirmado) e não derruba o resto
        Resposta lote = api.post("/api/caixa/confirmar", "{\"ids\": [" + id + "]}", tokenAna);
        assertThat(lote.status()).isEqualTo(200);
        assertThat(lote.corpo()).contains("\"confirmadas\":0");

        Transacao depois = transacaoRepository.findById(id).orElseThrow();
        assertThat(depois.getDescricaoBanco()).isEqualTo("COMPRA DO BETO");
        assertThat(depois.getDescricao()).isNull();
        assertThat(depois.isRevisada()).isFalse();
        assertThat(estaDividida(id)).isFalse();
    }

    @Test
    @DisplayName("Mês publicado: o restrito não altera a compra (422); quem vê a família altera")
    void mesPublicado() throws Exception {
        // Uma compra da Dora em fevereiro (publicado); a da Ana fica como está para os testes de leitura
        Long id = compra("esc-fev-dora", cartaoY, fevereiro, "COMPRA FEVEREIRO DA DORA", "12.00", dora).getId();

        assertThat(api.enviar("PATCH", "/api/transacoes/" + id, "{\"descricao\": \"NOME NOVO\"}", tokenDora).status())
                .isEqualTo(422);
        assertThat(api.post("/api/caixa/" + id + "/dono", "{\"pessoaId\": " + dora.getId() + "}", tokenDora).status())
                .isEqualTo(422);
        assertThat(api.put("/api/transacoes/" + id + "/divisao", dividirEntre(dora, eva), tokenDora).status()).isEqualTo(422);
        assertThat(api.post("/api/caixa/" + id + "/confirmar", null, tokenDora).status()).isEqualTo(422);
        assertThat(transacaoRepository.findById(id).orElseThrow().getDescricao()).isNull();

        // A leitura continua livre
        assertThat(api.get("/api/transacoes/" + id, tokenDora).status()).isEqualTo(200);
        // Quem vê a família toda segue podendo (a regra de sempre)
        assertThat(api.enviar("PATCH", "/api/transacoes/" + id, "{\"descricao\": \"NOME DO ADMIN\"}", tokenAdmin).status())
                .isEqualTo(200);
    }

    @Test
    @DisplayName("Editar a própria compra vale; a parcela de um mês publicado não muda junto")
    void parcelasDeMesPublicadoNaoMudam() throws Exception {
        Instant dataCompra = Instant.parse("2030-12-20T12:00:00Z");
        Transacao parcelaJaneiro = parcela("esc-par-1", janeiro, dataCompra, 1, dora);
        Transacao parcelaFevereiro = parcela("esc-par-2", fevereiro, dataCompra, 2, dora);

        Resposta r = api.enviar("PATCH", "/api/transacoes/" + parcelaJaneiro.getId(),
                "{\"descricao\": \"PARCELADO DA DORA\"}", tokenDora);

        assertThat(r.status()).isEqualTo(200);
        assertThat(transacaoRepository.findById(parcelaJaneiro.getId()).orElseThrow().getDescricao())
                .isEqualTo("PARCELADO DA DORA");
        // Fevereiro está publicado: a parcela dele ficou como estava
        assertThat(transacaoRepository.findById(parcelaFevereiro.getId()).orElseThrow().getDescricao()).isNull();
    }

    @Test
    @DisplayName("Passar a compra para outra pessoa tira do escopo e liga o 'revisar de novo' (PATCH do dono)")
    void trocarDonoDevolveParaCaixa() throws Exception {
        Transacao compra = compraConfirmada("esc-w-1", "DORA TROCA DONO", dora);

        Resposta r = api.enviar("PATCH", "/api/transacoes/" + compra.getId(), "{\"pessoaId\": " + eva.getId() + "}", tokenDora);

        assertThat(r.status()).isEqualTo(200);
        assertDevolvida(compra, eva);
    }

    @Test
    @DisplayName("Dividir sem ela mesma tira do escopo; dividir incluindo ela mantém tudo como está")
    void dividirSemElaDevolveParaCaixa() throws Exception {
        Transacao sem = compraConfirmada("esc-w-2", "DORA DIVIDE SEM ELA", dora);
        Transacao com = compraConfirmada("esc-w-3", "DORA DIVIDE COM ELA", dora);

        assertThat(api.put("/api/transacoes/" + sem.getId() + "/divisao", dividirEntre(eva, caio), tokenDora).status())
                .isEqualTo(200);
        assertThat(api.put("/api/transacoes/" + com.getId() + "/divisao", dividirEntre(dora, eva), tokenDora).status())
                .isEqualTo(200);

        Transacao saiu = transacaoRepository.findById(sem.getId()).orElseThrow();
        assertThat(estaDividida(sem.getId())).isTrue();
        assertThat(saiu.isRevisada()).isFalse();
        assertThat(saiu.isRevisarDeNovo()).isTrue();
        assertThat(api.get("/api/transacoes/" + sem.getId(), tokenDora).status()).isEqualTo(404);

        Transacao ficou = transacaoRepository.findById(com.getId()).orElseThrow();
        assertThat(ficou.isRevisada()).isTrue();
        assertThat(ficou.isRevisarDeNovo()).isFalse();
        assertThat(api.get("/api/transacoes/" + com.getId(), tokenDora).status()).isEqualTo(200);
    }

    @Test
    @DisplayName("Definir o dono na Caixa para outra pessoa também devolve a compra (e a Caixa da família a vê)")
    void definirDonoDevolveParaCaixa() throws Exception {
        Transacao compra = compraConfirmada("esc-w-4", "DORA DEFINE DONO", dora);

        Resposta r = api.post("/api/caixa/" + compra.getId() + "/dono", "{\"pessoaId\": " + eva.getId() + "}", tokenDora);

        assertThat(r.status()).isEqualTo(200);
        assertDevolvida(compra, eva);
        // Está na Caixa de quem vê a família, como revisão manual
        assertThat(api.get("/api/caixa?motivo=REVISAO_MANUAL&tamanho=200", tokenAdmin).corpo()).contains("DORA DEFINE DONO");
    }

    @Test
    @DisplayName("Salvar e confirmar passando a compra para outra pessoa: não confirma, volta para a Caixa")
    void salvarEConfirmarSaindoDoEscopo() throws Exception {
        Transacao compra = compraConfirmada("esc-w-5", "DORA SALVA E CONFIRMA", dora);
        String pedido = "{\"descricao\": \"Nome novo da Dora\", \"destino\": {\"tipo\": \"DONO\", \"pessoaId\": "
                + eva.getId() + "}, \"confirmar\": true}";

        Resposta r = api.post("/api/transacoes/" + compra.getId() + "/salvar", pedido, tokenDora);

        assertThat(r.status()).isEqualTo(200);
        assertThat(r.corpo()).contains("\"confirmada\":false");
        assertDevolvida(compra, eva);
        assertThat(transacaoRepository.findById(compra.getId()).orElseThrow().getDescricao()).isEqualTo("Nome novo da Dora");
    }

    @Test
    @DisplayName("Quem vê a família toda muda o dono e a compra NÃO volta para a Caixa")
    void quemVeAFamiliaNaoDevolve() throws Exception {
        Transacao compra = compraConfirmada("esc-w-6", "ADMIN TROCA DONO", dora);

        Resposta r = api.enviar("PATCH", "/api/transacoes/" + compra.getId(), "{\"pessoaId\": " + eva.getId() + "}", tokenAdmin);

        assertThat(r.status()).isEqualTo(200);
        Transacao depois = transacaoRepository.findById(compra.getId()).orElseThrow();
        assertThat(depois.isRevisada()).isTrue();
        assertThat(depois.isRevisarDeNovo()).isFalse();
    }

    // ------------------------------------------------------------------
    // Apoio
    // ------------------------------------------------------------------

    private void assertDevolvida(Transacao compra, Pessoa novoDono) throws Exception {
        Transacao depois = transacaoRepository.findById(compra.getId()).orElseThrow();
        assertThat(depois.getPessoa().getId()).isEqualTo(novoDono.getId());
        assertThat(depois.isRevisada()).as("revisada").isFalse();
        assertThat(depois.isRevisarDeNovo()).as("revisar de novo").isTrue();
        // Saiu do escopo de quem mexeu: para ela, a compra já não existe
        assertThat(api.get("/api/transacoes/" + compra.getId(), tokenDora).status()).isEqualTo(404);
    }

    /** As partes da divisão são carregadas sob demanda: precisam de uma transação aberta. */
    private boolean estaDividida(Long id) {
        return Boolean.TRUE.equals(transacao.execute(status -> transacaoRepository.findById(id).orElseThrow().isDividida()));
    }

    private Pessoa pessoa(String nome) {
        return pessoaRepository.save(new Pessoa(nome, TipoPessoa.PESSOA));
    }

    private String usuario(String email, PerfilAcesso perfil, Pessoa pessoa) throws Exception {
        usuarioRepository.save(new Usuario(email, passwordEncoder.encode(SENHA), perfil, pessoa));
        return api.token(email, SENHA);
    }

    private Transacao compra(String idPluggy, Cartao cartao, Fatura fatura, String descricao, String valor, Pessoa dono) {
        Transacao t = new Transacao(idPluggy, contaCredito, Instant.parse("2031-01-05T12:00:00Z"), new BigDecimal(valor),
                descricao, TipoMovimento.DEBITO, StatusTransacao.CONFIRMADA);
        t.setFatura(fatura);
        t.setCartao(cartao);
        if (dono != null) {
            t.definirPessoa(dono, OrigemPessoa.MANUAL);
        }
        return transacaoRepository.save(t);
    }

    private Transacao dividida(String idPluggy, Cartao cartao, Fatura fatura, String descricao, String valor,
                               Pessoa a, Pessoa b) {
        Transacao t = compra(idPluggy, cartao, fatura, descricao, valor, null);
        BigDecimal metade = new BigDecimal(valor).divide(new BigDecimal("2"));
        t.aplicarDivisao(List.of(new ParteCalculada(a, metade, new BigDecimal("0.5")),
                new ParteCalculada(b, metade, new BigDecimal("0.5"))), OrigemPessoa.MANUAL);
        return transacaoRepository.save(t);
    }

    /** Uma compra da pessoa, no cartão Y de janeiro, já confirmada (revisada). */
    private Transacao compraConfirmada(String idPluggy, String descricao, Pessoa dono) {
        Transacao t = compra(idPluggy, cartaoY, janeiro, descricao, "33.00", dono);
        t.marcarRevisada();
        return transacaoRepository.save(t);
    }

    private Transacao parcela(String idPluggy, Fatura fatura, Instant dataCompra, int numero, Pessoa dono) {
        Transacao t = compra(idPluggy, cartaoY, fatura, "PARCELADO ESCOPO " + numero + "/2", "40.00", dono);
        t.setDataCompra(dataCompra);
        t.setParcela((short) numero, (short) 2);
        return transacaoRepository.save(t);
    }

    private static String dividirEntre(Pessoa a, Pessoa b) {
        return "{\"modo\": \"IGUAL\", \"partes\": [{\"pessoaId\": " + a.getId() + "}, {\"pessoaId\": " + b.getId() + "}]}";
    }

    private static LinhaFechamento linha(Pessoa pessoa, Long transacaoId, String descricao, String valor) {
        BigDecimal v = new BigDecimal(valor);
        return new LinhaFechamento(pessoa, OrigemItem.CARTAO, transacaoId, null, LocalDate.of(2031, 1, 5),
                descricao, null, v, v, false);
    }

    /** O número de um campo do topo da resposta (o primeiro que aparece com esse nome). */
    private static double numero(String json, String campo) {
        Matcher m = Pattern.compile("\"" + campo + "\":(-?[0-9.]+)").matcher(json);
        assertThat(m.find()).as("campo %s em %s", campo, json).isTrue();
        return Double.parseDouble(m.group(1));
    }
}
