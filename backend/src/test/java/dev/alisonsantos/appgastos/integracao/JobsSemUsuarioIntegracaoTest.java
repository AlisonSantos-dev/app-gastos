package dev.alisonsantos.appgastos.integracao;

import dev.alisonsantos.appgastos.TesteDeIntegracao;
import dev.alisonsantos.appgastos.acesso.Permissao;
import dev.alisonsantos.appgastos.sync.OrigemSincronizacao;
import dev.alisonsantos.appgastos.sync.SincronizacaoAgendada;
import dev.alisonsantos.appgastos.sync.SincronizacaoService;
import dev.alisonsantos.appgastos.usuario.Usuario;
import dev.alisonsantos.appgastos.usuario.UsuarioRepository;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.aop.support.AopUtils;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.ApplicationContext;
import org.springframework.core.annotation.AnnotatedElementUtils;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.access.annotation.Secured;
import org.springframework.security.access.prepost.PostAuthorize;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.authentication.AuthenticationCredentialsNotFoundException;
import org.springframework.security.core.AuthenticationException;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.web.bind.annotation.RestController;

import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.EnumSet;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Os trabalhos que rodam SEM usuário logado continuam funcionando depois dos perfis de acesso:
 *   - o sync agendado da Pluggy (@Scheduled, de manhã e no fim da tarde);
 *   - o InicializadorAdmin (cria o primeiro administrador quando o banco está vazio).
 *
 * A garantia é estrutural: a checagem de permissão (@PreAuthorize) existe SÓ nos controllers.
 * Services, jobs e runners nunca são barrados, porque não há ninguém logado neles.
 */
@DisplayName("Jobs sem usuário logado")
class JobsSemUsuarioIntegracaoTest extends TesteDeIntegracao {

    @Autowired private ApplicationContext contexto;
    @Autowired private SincronizacaoService sincronizacaoService;
    @Autowired private UsuarioRepository usuarioRepository;

    @BeforeEach
    @AfterEach
    void semUsuarioLogado() {
        // Um job do Spring roda numa thread sem ninguém autenticado
        SecurityContextHolder.clearContext();
    }

    @Test
    @DisplayName("A checagem de permissão fica só nos controllers: nenhum service ou job tem @PreAuthorize")
    void permissaoSoNosControllers() {
        List<String> fora = new ArrayList<>();
        for (String nome : contexto.getBeanDefinitionNames()) {
            Class<?> tipo = contexto.getType(nome);
            if (tipo == null) {
                continue;
            }
            Class<?> classe = AopUtils.getTargetClass(contexto.getBean(nome));
            if (!classe.getName().startsWith("dev.alisonsantos.appgastos")
                    || AnnotatedElementUtils.hasAnnotation(classe, RestController.class)) {
                continue;
            }
            if (temAutorizacao(classe)) {
                fora.add(classe.getSimpleName());
            }
            for (Method metodo : classe.getDeclaredMethods()) {
                if (temAutorizacao(metodo)) {
                    fora.add(classe.getSimpleName() + "." + metodo.getName());
                }
            }
        }
        assertThat(fora).as("classes fora dos controllers com @PreAuthorize/@Secured").isEmpty();
    }

    @Test
    @DisplayName("O sync agendado roda sem usuário logado e nunca esbarra na segurança")
    void syncAgendadoSemUsuario() {
        assertThat(SecurityContextHolder.getContext().getAuthentication()).isNull();

        // O que o @Scheduled chama. Os testes não falam com a Pluggy de verdade: pode terminar bem
        // ou falhar por falta de conexão, mas NUNCA por segurança.
        try {
            sincronizacaoService.sincronizar(OrigemSincronizacao.AGENDADA);
        } catch (RuntimeException e) {
            assertThat(causas(e)).noneMatch(c -> c instanceof AccessDeniedException
                    || c instanceof AuthenticationException || c instanceof AuthenticationCredentialsNotFoundException);
        }

        // E o método agendado em si nunca deixa um erro escapar
        new SincronizacaoAgendada(sincronizacaoService).sincronizarNoHorario();
    }

    @Test
    @DisplayName("O primeiro administrador criado na subida do app tem o perfil Administrador com tudo")
    void inicializadorCriaAdministradorComPerfil() {
        Usuario admin = usuarioRepository.findByEmail(ADMIN_EMAIL).orElseThrow();

        assertThat(admin.getPerfil().getNome()).isEqualTo("Administrador");
        assertThat(admin.getPerfil().getPermissoes()).containsAll(EnumSet.allOf(Permissao.class));
    }

    private static boolean temAutorizacao(java.lang.reflect.AnnotatedElement elemento) {
        return AnnotatedElementUtils.hasAnnotation(elemento, PreAuthorize.class)
                || AnnotatedElementUtils.hasAnnotation(elemento, PostAuthorize.class)
                || AnnotatedElementUtils.hasAnnotation(elemento, Secured.class);
    }

    private static List<Throwable> causas(Throwable erro) {
        List<Throwable> lista = new ArrayList<>();
        for (Throwable t = erro; t != null && !lista.contains(t); t = t.getCause()) {
            lista.add(t);
        }
        return lista;
    }
}
