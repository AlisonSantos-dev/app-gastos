package dev.alisonsantos.appgastos.integracao;

import dev.alisonsantos.appgastos.TesteDeIntegracao;
import dev.alisonsantos.appgastos.acesso.GuardaAcessoAdministrativo;
import dev.alisonsantos.appgastos.acesso.PerfilAcesso;
import dev.alisonsantos.appgastos.acesso.PerfilAcessoRepository;
import dev.alisonsantos.appgastos.acesso.Permissao;
import dev.alisonsantos.appgastos.comum.RegraNegocioException;
import dev.alisonsantos.appgastos.integracao.ApiDeTeste.Resposta;
import dev.alisonsantos.appgastos.pessoa.Pessoa;
import dev.alisonsantos.appgastos.pessoa.PessoaRepository;
import dev.alisonsantos.appgastos.pessoa.TipoPessoa;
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

import java.util.EnumSet;
import java.util.List;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * Perfis de acesso de ponta a ponta: o que cada permissão libera, que a mudança vale
 * sem novo login e as proteções (último administrador, próprio acesso, exclusão).
 *
 * Os perfis criados aqui têm o prefixo "TPA " (o banco é compartilhado entre as classes de
 * teste) e os dois perfis semeados ("Administrador" e "Membro") nunca são alterados.
 */
@DisplayName("Perfis de acesso")
@TestInstance(TestInstance.Lifecycle.PER_CLASS)
class PerfisDeAcessoIntegracaoTest extends TesteDeIntegracao {

    private static final String SENHA = "SenhaPerfil123";
    private static final String MES = "2030-02"; // um mês que nenhum outro teste usa

    @Value("${local.server.port}")
    private int porta;

    @Autowired private PessoaRepository pessoaRepository;
    @Autowired private PerfilAcessoRepository perfilRepository;
    @Autowired private UsuarioRepository usuarioRepository;
    @Autowired private PasswordEncoder passwordEncoder;
    @Autowired private GuardaAcessoAdministrativo guarda;
    @Autowired private TransactionTemplate transacao;

    private ApiDeTeste api;
    private String tokenAdmin;

    private Pessoa pessoaMembro;
    private String tokenMembro;
    private Long idUsuarioMembro;

    @BeforeAll
    void preparar() throws Exception {
        api = new ApiDeTeste(porta);
        tokenAdmin = api.token(ADMIN_EMAIL, ADMIN_SENHA);

        pessoaMembro = pessoaRepository.save(new Pessoa("Membro Perfis Teste", TipoPessoa.PESSOA));
        PerfilAcesso membro = perfilRepository.findByNomeIgnoreCase("Membro").orElseThrow();
        idUsuarioMembro = usuarioRepository.save(new Usuario("membro.perfis@teste.com",
                passwordEncoder.encode(SENHA), membro, pessoaMembro)).getId();
        tokenMembro = api.token("membro.perfis@teste.com", SENHA);
    }

    // ------------------------------------------------------------------
    // O que cada perfil enxerga
    // ------------------------------------------------------------------

    @Test
    @DisplayName("Membro semeado: o que ele vê hoje continua; o resto da API dá 403")
    void membroSemeado() throws Exception {
        // O que o membro sempre pôde
        assertThat(api.get("/api/eu/meses", tokenMembro).status()).isEqualTo(200);
        assertThat(api.get("/api/eu/dashboard/" + MES, tokenMembro).status()).isEqualTo(200);
        assertThat(api.get("/api/eu/contestacoes", tokenMembro).status()).isEqualTo(200);
        assertThat(api.get("/api/eu/contas-fixas/" + MES, tokenMembro).status()).isEqualTo(200);

        // O que nunca pôde
        for (String caminho : List.of("/api/caixa", "/api/transacoes", "/api/pessoas", "/api/regras", "/api/cartoes",
                "/api/fechamentos/" + MES, "/api/recebimentos/competencias/" + MES, "/api/contestacoes",
                "/api/dashboard/" + MES, "/api/usuarios", "/api/perfis", "/api/permissoes", "/api/sync/ultima")) {
            assertThat(api.get(caminho, tokenMembro).status()).as(caminho).isEqualTo(403);
        }
        assertThat(api.post("/api/sync", null, tokenMembro).status()).isEqualTo(403);
        assertThat(api.post("/api/caixa/1/confirmar", null, tokenMembro).status()).isEqualTo(403);
    }

    @Test
    @DisplayName("Dashboard: sem DADOS_FAMILIA_VER só o dele; com a permissão, o de toda a família")
    void dashboardComESemFamilia() throws Exception {
        PerfilAcesso soProprio = criarPerfil("TPA Dashboard proprio", Permissao.DASHBOARD_VER);
        PerfilAcesso familia = criarPerfil("TPA Dashboard familia", Permissao.DASHBOARD_VER, Permissao.DADOS_FAMILIA_VER);
        String tokenProprio = novoUsuario("dash.proprio@teste.com", soProprio, "Dash Proprio Teste");
        String tokenFamilia = novoUsuario("dash.familia@teste.com", familia, "Dash Familia Teste");

        assertThat(api.get("/api/eu/dashboard/" + MES, tokenProprio).status()).isEqualTo(200);
        assertThat(api.get("/api/dashboard/" + MES, tokenProprio).status()).isEqualTo(403);

        assertThat(api.get("/api/dashboard/" + MES, tokenFamilia).status()).isEqualTo(200);
        assertThat(api.get("/api/eu/dashboard/" + MES, tokenFamilia).status()).isEqualTo(200);
    }

    @Test
    @DisplayName("Tela por pessoa abre sem DADOS_FAMILIA_VER (filtrada); o que é da família segue exigindo")
    void telaPorPessoaEDaFamilia() throws Exception {
        PerfilAcesso semFamilia = criarPerfil("TPA Caixa sem familia", Permissao.CAIXA_VER, Permissao.CAIXA_EDITAR);
        PerfilAcesso comFamilia = criarPerfil("TPA Caixa com familia", Permissao.CAIXA_VER, Permissao.CAIXA_EDITAR,
                Permissao.DADOS_FAMILIA_VER);
        String tokenSem = novoUsuario("caixa.sem@teste.com", semFamilia, "Caixa Sem Teste");
        String tokenCom = novoUsuario("caixa.com@teste.com", comFamilia, "Caixa Com Teste");

        // O filtro por pessoa mora nos services (veja EscopoPorPessoaIntegracaoTest): as duas abrem a Caixa
        assertThat(api.get("/api/caixa", tokenSem).status()).isEqualTo(200);
        assertThat(api.get("/api/caixa/resumo", tokenSem).status()).isEqualTo(200);
        assertThat(api.get("/api/caixa", tokenCom).status()).isEqualTo(200);

        // "Confirmar tudo até uma data" mexe nas compras de todos: só com a família
        assertThat(api.post("/api/caixa/confirmar-ate", "{\"data\": \"2000-01-01\"}", tokenSem).status()).isEqualTo(403);

        // Só a permissão da Caixa não abre as outras telas
        assertThat(api.get("/api/fechamentos/" + MES, tokenCom).status()).isEqualTo(403);
        assertThat(api.get("/api/usuarios", tokenCom).status()).isEqualTo(403);
    }

    @Test
    @DisplayName("Leituras que várias telas usam aceitam qualquer uma das permissões da lista")
    void leiturasComMaisDeUmaPermissao() throws Exception {
        // A Conta corrente lê /api/transacoes (e só isso)
        PerfilAcesso contaCorrente = criarPerfil("TPA Conta corrente", Permissao.CONTA_CORRENTE_VER, Permissao.DADOS_FAMILIA_VER);
        String token = novoUsuario("conta.corrente@teste.com", contaCorrente, "Conta Corrente Teste");
        assertThat(api.get("/api/transacoes", token).status()).isEqualTo(200);
        assertThat(api.get("/api/caixa", token).status()).isEqualTo(403);
        assertThat(api.get("/api/pessoas", token).status()).isEqualTo(403);

        // O Acesso precisa da lista de pessoas para ligar usuário a pessoa, mesmo sem DADOS_FAMILIA_VER
        PerfilAcesso soAcesso = criarPerfil("TPA So acesso", Permissao.ACESSO_ADMINISTRAR);
        String tokenAcesso = novoUsuario("so.acesso@teste.com", soAcesso, "So Acesso Teste");
        assertThat(api.get("/api/pessoas", tokenAcesso).status()).isEqualTo(200);
        assertThat(api.get("/api/perfis", tokenAcesso).status()).isEqualTo(200);
        assertThat(api.get("/api/transacoes", tokenAcesso).status()).isEqualTo(403);

        // Editar compra: Caixa ou Cartão de crédito
        PerfilAcesso editor = criarPerfil("TPA Editor cartao", Permissao.TRANSACOES_VER, Permissao.TRANSACOES_EDITAR,
                Permissao.DADOS_FAMILIA_VER);
        String tokenEditor = novoUsuario("editor.cartao@teste.com", editor, "Editor Cartao Teste");
        assertThat(api.get("/api/divisoes-salvas", tokenEditor).status()).isEqualTo(200);
        assertThat(api.get("/api/cartoes", tokenEditor).status()).isEqualTo(200);
        // 404 (a compra não existe) e não 403: passou pela checagem de permissão
        assertThat(api.get("/api/transacoes/999999999/sugestoes", tokenEditor).status()).isEqualTo(404);
        assertThat(api.get("/api/regras", tokenEditor).status()).isEqualTo(403);
    }

    @Test
    @DisplayName("A mudança de perfil vale na hora, sem novo login (o token continua o mesmo)")
    void mudancaValeSemNovoLogin() throws Exception {
        PerfilAcesso gestor = criarPerfil("TPA Gestor de acesso", Permissao.ACESSO_ADMINISTRAR, Permissao.DADOS_FAMILIA_VER);
        PerfilAcesso basico = criarPerfil("TPA Basico", Permissao.DASHBOARD_VER, Permissao.DADOS_FAMILIA_VER);
        String token = novoUsuario("muda.perfil@teste.com", basico, "Muda Perfil Teste");
        Long id = usuarioRepository.findByEmail("muda.perfil@teste.com").orElseThrow().getId();

        assertThat(api.get("/api/perfis", token).status()).isEqualTo(403);

        // O admin troca o perfil dele...
        Resposta troca = api.put("/api/usuarios/" + id + "/perfil", "{\"perfilId\": " + gestor.getId() + "}", tokenAdmin);
        assertThat(troca.status()).isEqualTo(200);
        assertThat(troca.corpo()).contains("\"perfilNome\":\"TPA Gestor de acesso\"").contains("ACESSO_ADMINISTRAR");
        // ...e o MESMO token já abre a tela nova
        assertThat(api.get("/api/perfis", token).status()).isEqualTo(200);

        // Editar as permissões do perfil também vale na hora
        Resposta edita = api.put("/api/perfis/" + gestor.getId(),
                "{\"nome\": \"TPA Gestor de acesso\", \"permissoes\": [\"DASHBOARD_VER\", \"DADOS_FAMILIA_VER\"]}", tokenAdmin);
        assertThat(edita.status()).isEqualTo(200);
        assertThat(api.get("/api/perfis", token).status()).isEqualTo(403);

        // Usuário desativado: o token deixa de valer (401), mesmo sem vencer
        assertThat(api.get("/api/dashboard/" + MES, token).status()).isEqualTo(200);
        assertThat(api.delete("/api/usuarios/" + id, tokenAdmin).status()).isEqualTo(204);
        assertThat(api.get("/api/dashboard/" + MES, token).status()).isEqualTo(401);
    }

    @Test
    @DisplayName("Login e /api/auth/eu devolvem as permissões (é daí que o front monta o menu)")
    void loginDevolvePermissoes() throws Exception {
        Resposta login = api.post("/api/auth/login",
                "{\"email\": \"membro.perfis@teste.com\", \"senha\": \"" + SENHA + "\"}", null);
        assertThat(login.status()).isEqualTo(200);
        assertThat(login.corpo()).contains("\"perfilNome\":\"Membro\"").contains("MEUS_MESES_VER")
                .contains("\"perfil\":\"MEMBRO\"").doesNotContain("CAIXA_VER");

        Resposta eu = api.get("/api/auth/eu", tokenMembro);
        assertThat(eu.status()).isEqualTo(200);
        assertThat(eu.corpo()).contains("DASHBOARD_VER").doesNotContain("ACESSO_ADMINISTRAR");

        Resposta admin = api.get("/api/auth/eu", tokenAdmin);
        assertThat(admin.corpo()).contains("ACESSO_ADMINISTRAR").contains("DADOS_FAMILIA_VER")
                .contains("\"perfil\":\"ADMIN\"");
    }

    // ------------------------------------------------------------------
    // Gestão dos perfis
    // ------------------------------------------------------------------

    @Test
    @DisplayName("Criar, listar com as contagens, editar (inclusive renomear) e excluir um perfil")
    void crud() throws Exception {
        Resposta criado = api.post("/api/perfis",
                "{\"nome\": \"TPA Crud\", \"permissoes\": [\"CAIXA_VER\", \"CAIXA_EDITAR\", \"DADOS_FAMILIA_VER\"]}", tokenAdmin);
        assertThat(criado.status()).isEqualTo(201);
        long id = criado.id();

        // A tabela: nome, quantidade de permissões e de usuários
        String lista = api.get("/api/perfis", tokenAdmin).corpo();
        assertThat(lista).contains("\"nome\":\"TPA Crud\"").contains("\"qtdPermissoes\":3").contains("\"qtdUsuarios\":0");
        assertThat(lista).contains("\"nome\":\"Administrador\"").contains("\"nome\":\"Membro\"");

        Resposta um = api.get("/api/perfis/" + id, tokenAdmin);
        assertThat(um.corpo()).contains("CAIXA_EDITAR").contains("DADOS_FAMILIA_VER");

        Resposta editado = api.put("/api/perfis/" + id,
                "{\"nome\": \"TPA Crud renomeado\", \"permissoes\": [\"CAIXA_VER\"]}", tokenAdmin);
        assertThat(editado.status()).isEqualTo(200);
        assertThat(editado.corpo()).contains("TPA Crud renomeado").doesNotContain("CAIXA_EDITAR");

        assertThat(api.delete("/api/perfis/" + id, tokenAdmin).status()).isEqualTo(204);
        assertThat(api.get("/api/perfis/" + id, tokenAdmin).status()).isEqualTo(404);
    }

    @Test
    @DisplayName("O catálogo de permissões vem agrupado por tela")
    void catalogo() throws Exception {
        Resposta r = api.get("/api/permissoes", tokenAdmin);
        assertThat(r.status()).isEqualTo(200);
        for (Permissao p : Permissao.values()) {
            assertThat(r.corpo()).contains("\"codigo\":\"" + p.name() + "\"");
        }
        assertThat(r.corpo()).contains("\"chave\":\"CAIXA\"").contains("\"acao\":\"ESPECIAL\"");
    }

    @Test
    @DisplayName("Validações: EDITAR exige VER, permissão desconhecida, nome repetido, lista vazia")
    void validacoes() throws Exception {
        assertThat(api.post("/api/perfis", "{\"nome\": \"TPA Invalido 1\", \"permissoes\": [\"CAIXA_EDITAR\"]}", tokenAdmin)
                .corpo()).contains("exige também CAIXA_VER");
        assertThat(api.post("/api/perfis", "{\"nome\": \"TPA Invalido 2\", \"permissoes\": [\"VOAR\"]}", tokenAdmin)
                .corpo()).contains("Permissão desconhecida");
        assertThat(api.post("/api/perfis", "{\"nome\": \"TPA Invalido 3\", \"permissoes\": []}", tokenAdmin)
                .corpo()).contains("pelo menos uma permissão");
        assertThat(api.post("/api/perfis", "{\"nome\": \"  \", \"permissoes\": [\"CAIXA_VER\"]}", tokenAdmin).status())
                .isEqualTo(400);

        // Mesmo nome do perfil semeado, em minúsculas
        Resposta repetido = api.post("/api/perfis", "{\"nome\": \"membro\", \"permissoes\": [\"CAIXA_VER\"]}", tokenAdmin);
        assertThat(repetido.status()).isEqualTo(422);
        assertThat(repetido.corpo()).contains("Já existe um perfil");
    }

    // ------------------------------------------------------------------
    // As proteções
    // ------------------------------------------------------------------

    @Test
    @DisplayName("Excluir perfil com usuários vinculados: 422, com a contagem")
    void naoExcluiPerfilComUsuarios() throws Exception {
        PerfilAcesso emUso = criarPerfil("TPA Em uso", Permissao.DASHBOARD_VER, Permissao.DADOS_FAMILIA_VER);
        novoUsuario("em.uso@teste.com", emUso, "Em Uso Teste");

        Resposta r = api.delete("/api/perfis/" + emUso.getId(), tokenAdmin);

        assertThat(r.status()).isEqualTo(422);
        assertThat(r.corpo()).contains("1 usuário usa este perfil");
        assertThat(perfilRepository.findById(emUso.getId())).isPresent();

        // Os perfis semeados também seguem a regra (têm usuários)
        Long idMembro = perfilRepository.findByNomeIgnoreCase("Membro").orElseThrow().getId();
        assertThat(api.delete("/api/perfis/" + idMembro, tokenAdmin).status()).isEqualTo(422);
        Long idAdmin = perfilRepository.findByNomeIgnoreCase("Administrador").orElseThrow().getId();
        assertThat(api.delete("/api/perfis/" + idAdmin, tokenAdmin).status()).isEqualTo(422);
    }

    @Test
    @DisplayName("Ninguém tira o próprio acesso: nem editando o perfil, nem trocando de perfil, nem se desativando")
    void naoTiraOProprioAcesso() throws Exception {
        Long idAdmin = usuarioRepository.findByEmail(ADMIN_EMAIL).orElseThrow().getId();
        Long idPerfilAdmin = perfilRepository.findByNomeIgnoreCase("Administrador").orElseThrow().getId();
        PerfilAcesso semAcesso = criarPerfil("TPA Sem acesso", Permissao.DASHBOARD_VER, Permissao.DADOS_FAMILIA_VER);

        // 1. Tirar ACESSO_ADMINISTRAR do perfil que ele mesmo usa
        Resposta edita = api.put("/api/perfis/" + idPerfilAdmin,
                "{\"nome\": \"Administrador\", \"permissoes\": [\"DASHBOARD_VER\", \"DADOS_FAMILIA_VER\"]}", tokenAdmin);
        assertThat(edita.status()).isEqualTo(422);
        assertThat(edita.corpo()).contains("próprio acesso");

        // 2. Trocar o próprio perfil por um sem acesso
        Resposta troca = api.put("/api/usuarios/" + idAdmin + "/perfil", "{\"perfilId\": " + semAcesso.getId() + "}", tokenAdmin);
        assertThat(troca.status()).isEqualTo(422);
        assertThat(troca.corpo()).contains("próprio acesso");

        // 3. Desativar a si mesmo
        assertThat(api.delete("/api/usuarios/" + idAdmin, tokenAdmin).status()).isEqualTo(422);

        // Nada foi gravado: ele continua administrador, com todas as permissões
        PerfilAcesso depois = perfilRepository.findById(idPerfilAdmin).orElseThrow();
        assertThat(depois.getPermissoes()).containsAll(EnumSet.allOf(Permissao.class));
        assertThat(usuarioRepository.findByEmail(ADMIN_EMAIL).orElseThrow().getPerfil().getId()).isEqualTo(idPerfilAdmin);
        assertThat(api.get("/api/perfis", tokenAdmin).status()).isEqualTo(200);
    }

    @Test
    @DisplayName("O app nunca fica sem um administrador ativo (a trava desfaz a mudança)")
    void nuncaSemAdministrador() {
        long antes = usuarioRepository.contarAtivosComPermissao(Permissao.ACESSO_ADMINISTRAR);
        assertThat(antes).isGreaterThanOrEqualTo(1);

        // Dentro de uma transação, desativa TODOS os administradores e pede a conferência: tem que recusar
        assertThatThrownBy(() -> transacao.executeWithoutResult(status -> {
            usuarioRepository.findAll().stream()
                    .filter(u -> u.getPerfil().tem(Permissao.ACESSO_ADMINISTRAR))
                    .forEach(u -> u.setAtivo(false));
            guarda.verificar(null);
        })).isInstanceOf(RegraNegocioException.class).hasMessageContaining("sem administrador");

        // A transação voltou atrás: todos continuam ativos
        assertThat(usuarioRepository.contarAtivosComPermissao(Permissao.ACESSO_ADMINISTRAR)).isEqualTo(antes);
    }

    @Test
    @DisplayName("Com dois administradores, um pode tirar o acesso do outro (mas nunca o próprio)")
    void doisAdministradores() throws Exception {
        PerfilAcesso gestor = criarPerfil("TPA Segundo admin", Permissao.ACESSO_ADMINISTRAR, Permissao.DADOS_FAMILIA_VER);
        String tokenGestor = novoUsuario("segundo.admin@teste.com", gestor, "Segundo Admin Teste");

        // O gestor tira o acesso de si mesmo: recusado
        Resposta propria = api.put("/api/perfis/" + gestor.getId(),
                "{\"nome\": \"TPA Segundo admin\", \"permissoes\": [\"DADOS_FAMILIA_VER\"]}", tokenGestor);
        assertThat(propria.status()).isEqualTo(422);
        assertThat(propria.corpo()).contains("próprio acesso");

        // O Administrador principal tira o acesso do perfil do gestor: permitido (ele continua administrando)
        Resposta dele = api.put("/api/perfis/" + gestor.getId(),
                "{\"nome\": \"TPA Segundo admin\", \"permissoes\": [\"DADOS_FAMILIA_VER\"]}", tokenAdmin);
        assertThat(dele.status()).isEqualTo(200);
        assertThat(api.get("/api/perfis", tokenGestor).status()).isEqualTo(403);
    }

    @Test
    @DisplayName("Perfil sem DADOS_FAMILIA_VER exige uma pessoa ligada ao usuário")
    void semFamiliaExigePessoa() throws Exception {
        Long idMembro = perfilRepository.findByNomeIgnoreCase("Membro").orElseThrow().getId();

        // Criar usuário com o perfil Membro e sem pessoa
        Resposta sem = api.post("/api/usuarios",
                "{\"email\": \"sem.pessoa@teste.com\", \"perfilId\": " + idMembro + "}", tokenAdmin);
        assertThat(sem.status()).isEqualTo(422);
        assertThat(sem.corpo()).contains("ligue o usuário a uma pessoa");

        // Trocar o perfil de alguém sem pessoa (o administrador do teste) para o Membro
        Long idAdmin = usuarioRepository.findByEmail(ADMIN_EMAIL).orElseThrow().getId();
        PerfilAcesso gestor = criarPerfil("TPA Sem pessoa", Permissao.ACESSO_ADMINISTRAR, Permissao.DADOS_FAMILIA_VER);
        String tokenGestor = novoUsuarioSemPessoa("gestor.sem.pessoa@teste.com", gestor);
        Long idGestor = usuarioRepository.findByEmail("gestor.sem.pessoa@teste.com").orElseThrow().getId();
        Resposta troca = api.put("/api/usuarios/" + idGestor + "/perfil", "{\"perfilId\": " + idMembro + "}", tokenGestor);
        assertThat(troca.status()).isEqualTo(422);
        assertThat(idAdmin).isNotNull();

        // Tirar DADOS_FAMILIA_VER de um perfil que tem usuário sem pessoa
        Resposta edita = api.put("/api/perfis/" + gestor.getId(),
                "{\"nome\": \"TPA Sem pessoa\", \"permissoes\": [\"ACESSO_ADMINISTRAR\"]}", tokenAdmin);
        assertThat(edita.status()).isEqualTo(422);
        assertThat(edita.corpo()).contains("não têm uma pessoa ligada");
    }

    @Test
    @DisplayName("Criar usuário com perfil e trocar o perfil dele pela API")
    void criarETrocarPerfilDeUsuario() throws Exception {
        Pessoa pessoa = pessoaRepository.save(new Pessoa("Novo Usuario Perfis", TipoPessoa.PESSOA));
        Long idMembro = perfilRepository.findByNomeIgnoreCase("Membro").orElseThrow().getId();

        Resposta criado = api.post("/api/usuarios", "{\"email\": \"novo.usuario.perfis@teste.com\", "
                + "\"senha\": \"SenhaNova123\", \"perfilId\": " + idMembro + ", \"pessoaId\": " + pessoa.getId() + "}", tokenAdmin);
        assertThat(criado.status()).isEqualTo(201);
        assertThat(criado.corpo()).contains("\"perfilNome\":\"Membro\"");

        PerfilAcesso outro = criarPerfil("TPA Troca", Permissao.DASHBOARD_VER);
        Resposta troca = api.put("/api/usuarios/" + criado.id() + "/perfil", "{\"perfilId\": " + outro.getId() + "}", tokenAdmin);
        assertThat(troca.status()).isEqualTo(200);
        assertThat(troca.corpo()).contains("\"perfilNome\":\"TPA Troca\"");

        // Perfil que não existe
        assertThat(api.put("/api/usuarios/" + criado.id() + "/perfil", "{\"perfilId\": 999999999}", tokenAdmin).status())
                .isEqualTo(404);
    }

    // ------------------------------------------------------------------

    private PerfilAcesso criarPerfil(String nome, Permissao... permissoes) {
        Set<Permissao> conjunto = EnumSet.noneOf(Permissao.class);
        conjunto.addAll(List.of(permissoes));
        return perfilRepository.save(new PerfilAcesso(nome, conjunto));
    }

    /** Cria um usuário (com uma pessoa nova) no perfil dado e devolve o token dele. */
    private String novoUsuario(String email, PerfilAcesso perfil, String nomeDaPessoa) throws Exception {
        Pessoa pessoa = pessoaRepository.save(new Pessoa(nomeDaPessoa, TipoPessoa.PESSOA));
        usuarioRepository.save(new Usuario(email, passwordEncoder.encode(SENHA), perfil, pessoa));
        return api.token(email, SENHA);
    }

    private String novoUsuarioSemPessoa(String email, PerfilAcesso perfil) throws Exception {
        usuarioRepository.save(new Usuario(email, passwordEncoder.encode(SENHA), perfil, null));
        return api.token(email, SENHA);
    }
}
