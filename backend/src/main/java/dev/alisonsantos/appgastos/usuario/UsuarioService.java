package dev.alisonsantos.appgastos.usuario;

import dev.alisonsantos.appgastos.comum.RecursoNaoEncontradoException;
import dev.alisonsantos.appgastos.comum.RegraNegocioException;
import dev.alisonsantos.appgastos.pessoa.Pessoa;
import dev.alisonsantos.appgastos.pessoa.PessoaService;
import dev.alisonsantos.appgastos.seguranca.CredenciaisInvalidasException;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

/**
 * Cadastro dos usuários e conferência de senha.
 */
@Service
public class UsuarioService {

    private final UsuarioRepository repository;
    private final PessoaService pessoaService;
    private final PasswordEncoder passwordEncoder;

    /**
     * Um hash de uma senha qualquer, usado quando o e-mail não existe: o
     * BCrypt roda do mesmo jeito, e o login leva o mesmo tempo nos dois
     * casos. Sem isso, daria para descobrir quais e-mails existem medindo
     * o tempo da resposta.
     */
    private final String hashFalso;

    public UsuarioService(UsuarioRepository repository, PessoaService pessoaService, PasswordEncoder passwordEncoder) {
        this.repository = repository;
        this.pessoaService = pessoaService;
        this.passwordEncoder = passwordEncoder;
        this.hashFalso = passwordEncoder.encode("usuario-que-nao-existe");
    }

    // ------------------------------------------------------------------
    // Login
    // ------------------------------------------------------------------

    /**
     * Confere e-mail e senha. Qualquer problema (e-mail que não existe,
     * senha errada, usuário desativado) dá o MESMO erro.
     */
    @Transactional
    public Usuario autenticar(String email, String senha) {
        Usuario usuario = repository.findByEmail(Usuario.normalizarEmail(email)).orElse(null);
        String hash = usuario != null ? usuario.getSenhaHash() : hashFalso;
        boolean senhaConfere = passwordEncoder.matches(senha == null ? "" : senha, hash);

        if (usuario == null || !senhaConfere || !usuario.isAtivo()) {
            throw new CredenciaisInvalidasException();
        }
        usuario.registrarAcesso();
        return usuario;
    }

    /**
     * O usuário já no formato da resposta. A conversão acontece DENTRO da
     * transação, porque precisa carregar a pessoa ligada a ele.
     */
    @Transactional(readOnly = true)
    public UsuarioResponse resposta(Long id) {
        return UsuarioResponse.de(encontrar(id));
    }

    @Transactional(readOnly = true)
    public Usuario encontrar(Long id) {
        return repository.findById(id)
                .orElseThrow(() -> RecursoNaoEncontradoException.de("Usuário", id));
    }

    // ------------------------------------------------------------------
    // Cadastro (administrador)
    // ------------------------------------------------------------------

    @Transactional(readOnly = true)
    public List<UsuarioResponse> listar() {
        return repository.findAllByOrderByEmailAsc().stream().map(UsuarioResponse::de).toList();
    }

    @Transactional
    public UsuarioResponse criar(UsuarioRequest pedido) {
        String email = Usuario.normalizarEmail(pedido.email());
        if (repository.existsByEmail(email)) {
            throw new RegraNegocioException("Já existe um usuário com o e-mail " + email + ".");
        }
        // Sem senha: uma aleatória, que ninguém conhece. A pessoa cria a dela pelo convite.
        boolean semSenha = pedido.senha() == null || pedido.senha().isBlank();
        String senha = semSenha ? CodigoSeguro.gerar() : pedido.senha();
        if (!semSenha) {
            SenhaForte.validar(senha);
        }

        Pessoa pessoa = null;
        if (pedido.pessoaId() != null) {
            pessoa = pessoaService.encontrar(pedido.pessoaId());
            if (repository.existsByPessoaId(pessoa.getId())) {
                throw new RegraNegocioException("A pessoa \"" + pessoa.getNome() + "\" já tem um usuário.");
            }
        }
        if (pedido.perfil() == Perfil.MEMBRO && pessoa == null) {
            throw new RegraNegocioException("Um membro precisa estar ligado a uma pessoa (pessoaId).");
        }

        Usuario usuario = new Usuario(email, passwordEncoder.encode(senha), pedido.perfil(), pessoa);
        return UsuarioResponse.de(repository.save(usuario));
    }

    /** "Excluir" = desativar: ele não consegue mais entrar. */
    @Transactional
    public void desativar(Long id, Long idDeQuemPede) {
        if (id.equals(idDeQuemPede)) {
            throw new RegraNegocioException("Você não pode desativar o seu próprio usuário.");
        }
        encontrar(id).setAtivo(false);
    }

    @Transactional
    public void reativar(Long id) {
        encontrar(id).setAtivo(true);
    }

    /**
     * Troca o e-mail (o login) de alguém. Útil quando o login foi criado com
     * um e-mail errado, antes de mandar o convite.
     */
    @Transactional
    public UsuarioResponse alterarEmail(Long id, String novoEmail) {
        Usuario usuario = encontrar(id);
        String email = Usuario.normalizarEmail(novoEmail);
        if (email.equals(usuario.getEmail())) {
            return UsuarioResponse.de(usuario);
        }
        if (repository.existsByEmail(email)) {
            throw new RegraNegocioException("Já existe um usuário com o e-mail " + email + ".");
        }
        usuario.trocarEmail(email);
        return UsuarioResponse.de(usuario);
    }

    /** O administrador define uma senha nova para alguém (ex.: esqueceu a senha). */
    @Transactional
    public void redefinirSenha(Long id, String novaSenha) {
        SenhaForte.validar(novaSenha);
        encontrar(id).trocarSenha(passwordEncoder.encode(novaSenha));
    }

    // ------------------------------------------------------------------
    // O próprio usuário
    // ------------------------------------------------------------------

    /** Troca a própria senha, confirmando a atual. */
    @Transactional
    public void trocarPropriaSenha(Long id, String senhaAtual, String novaSenha) {
        Usuario usuario = encontrar(id);
        if (senhaAtual == null || !passwordEncoder.matches(senhaAtual, usuario.getSenhaHash())) {
            throw new RegraNegocioException("A senha atual não confere.");
        }
        if (senhaAtual.equals(novaSenha)) {
            throw new RegraNegocioException("A senha nova precisa ser diferente da atual.");
        }
        SenhaForte.validar(novaSenha);
        usuario.trocarSenha(passwordEncoder.encode(novaSenha));
    }
}
