package dev.alisonsantos.appgastos.seguranca;

import dev.alisonsantos.appgastos.pessoa.Pessoa;
import dev.alisonsantos.appgastos.pessoa.PessoaRepository;
import dev.alisonsantos.appgastos.usuario.Perfil;
import dev.alisonsantos.appgastos.usuario.SenhaForte;
import dev.alisonsantos.appgastos.usuario.Usuario;
import dev.alisonsantos.appgastos.usuario.UsuarioRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

/**
 * Cria o PRIMEIRO administrador, para resolver o "ovo e a galinha": para
 * criar usuários é preciso estar logado como admin, mas no começo não
 * existe nenhum usuário.
 *
 * Só age quando a tabela de usuários está VAZIA. Usa o ADMIN_EMAIL e o
 * ADMIN_SENHA do .env, e liga o admin à pessoa marcada como titular.
 * Depois disso, essas duas variáveis não são mais usadas.
 *
 * ApplicationRunner: roda uma vez, logo depois que o app termina de subir.
 */
@Component
public class InicializadorAdmin implements ApplicationRunner {

    private static final Logger log = LoggerFactory.getLogger(InicializadorAdmin.class);

    private final UsuarioRepository usuarioRepository;
    private final PessoaRepository pessoaRepository;
    private final PasswordEncoder passwordEncoder;
    private final SegurancaProperties properties;

    public InicializadorAdmin(UsuarioRepository usuarioRepository, PessoaRepository pessoaRepository,
                              PasswordEncoder passwordEncoder, SegurancaProperties properties) {
        this.usuarioRepository = usuarioRepository;
        this.pessoaRepository = pessoaRepository;
        this.passwordEncoder = passwordEncoder;
        this.properties = properties;
    }

    @Override
    @Transactional
    public void run(ApplicationArguments args) {
        if (usuarioRepository.count() > 0) {
            return;
        }
        String email = properties.adminEmail();
        String senha = properties.adminSenha();
        if (email == null || email.isBlank() || senha == null || senha.isBlank()) {
            log.warn("Nenhum usuário cadastrado. Defina ADMIN_EMAIL e ADMIN_SENHA no .env e reinicie o app.");
            return;
        }
        SenhaForte.validar(senha);

        Pessoa titular = pessoaRepository.findAll().stream()
                .filter(Pessoa::isTitular)
                .findFirst()
                .orElse(null);

        usuarioRepository.save(new Usuario(email, passwordEncoder.encode(senha), Perfil.ADMIN, titular));
        log.info("Primeiro administrador criado: {} (pessoa: {})", Usuario.normalizarEmail(email),
                titular == null ? "nenhuma" : titular.getNome());
    }
}
