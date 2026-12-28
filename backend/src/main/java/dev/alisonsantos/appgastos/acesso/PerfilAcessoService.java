package dev.alisonsantos.appgastos.acesso;

import dev.alisonsantos.appgastos.comum.RecursoNaoEncontradoException;
import dev.alisonsantos.appgastos.comum.RegraNegocioException;
import dev.alisonsantos.appgastos.usuario.UsuarioRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.EnumSet;
import java.util.List;
import java.util.Set;

/**
 * Cadastro dos perfis de acesso, com as proteções:
 *   - nome único;
 *   - EDITAR exige o VER da mesma tela;
 *   - não exclui perfil que tem usuários;
 *   - o app nunca fica sem administrador, e ninguém tira o próprio acesso (GuardaAcessoAdministrativo);
 *   - perfil sem DADOS_FAMILIA_VER só serve para quem tem uma pessoa ligada ao usuário.
 */
@Service
public class PerfilAcessoService {

    private final PerfilAcessoRepository repository;
    private final UsuarioRepository usuarioRepository;
    private final GuardaAcessoAdministrativo guarda;
    private final ProvedorPermissoes provedor;

    public PerfilAcessoService(PerfilAcessoRepository repository, UsuarioRepository usuarioRepository,
                               GuardaAcessoAdministrativo guarda, ProvedorPermissoes provedor) {
        this.repository = repository;
        this.usuarioRepository = usuarioRepository;
        this.guarda = guarda;
        this.provedor = provedor;
    }

    @Transactional(readOnly = true)
    public List<PerfilResumoResponse> listar() {
        return repository.findAllByOrderByNomeAsc().stream()
                .map(p -> new PerfilResumoResponse(p.getId(), p.getNome(), p.getPermissoes().size(),
                        usuarioRepository.countByPerfilId(p.getId())))
                .toList();
    }

    @Transactional(readOnly = true)
    public PerfilResponse obter(Long id) {
        PerfilAcesso perfil = encontrar(id);
        return PerfilResponse.de(perfil, usuarioRepository.countByPerfilId(id));
    }

    @Transactional
    public PerfilResponse criar(PerfilRequest pedido) {
        String nome = pedido.nome().trim();
        validarNomeLivre(nome, null);
        PerfilAcesso perfil = repository.save(new PerfilAcesso(nome, validarPermissoes(pedido.permissoes())));
        return PerfilResponse.de(perfil, 0);
    }

    @Transactional
    public PerfilResponse atualizar(Long id, PerfilRequest pedido, Long atorId) {
        guarda.travar();
        PerfilAcesso perfil = encontrar(id);
        String nome = pedido.nome().trim();
        validarNomeLivre(nome, id);
        Set<Permissao> novas = validarPermissoes(pedido.permissoes());

        if (!novas.contains(Permissao.DADOS_FAMILIA_VER) && usuarioRepository.existsByPerfilIdAndPessoaIsNull(id)) {
            throw new RegraNegocioException("Há usuários com este perfil que não têm uma pessoa ligada. Sem a permissão "
                    + "de ver os dados da família, o perfil só funciona para quem está ligado a uma pessoa.");
        }

        perfil.renomear(nome);
        perfil.trocarPermissoes(novas);
        guarda.verificar(atorId);
        provedor.invalidarTodosAposCommit();
        return PerfilResponse.de(perfil, usuarioRepository.countByPerfilId(id));
    }

    @Transactional
    public void excluir(Long id, Long atorId) {
        guarda.travar();
        PerfilAcesso perfil = encontrar(id);
        long usuarios = usuarioRepository.countByPerfilId(id);
        if (usuarios > 0) {
            throw new RegraNegocioException("Não dá para excluir o perfil \"" + perfil.getNome() + "\": "
                    + usuarios + (usuarios == 1 ? " usuário usa" : " usuários usam") + " este perfil. "
                    + "Troque o perfil deles antes.");
        }
        repository.delete(perfil);
        guarda.verificar(atorId);
        provedor.invalidarTodosAposCommit();
    }

    // ------------------------------------------------------------------

    @Transactional(readOnly = true)
    public PerfilAcesso encontrar(Long id) {
        return repository.findById(id).orElseThrow(() -> RecursoNaoEncontradoException.de("Perfil", id));
    }

    private void validarNomeLivre(String nome, Long idAtual) {
        if (nome.isBlank()) {
            throw new RegraNegocioException("O nome do perfil não pode ficar vazio.");
        }
        repository.findByNomeIgnoreCase(nome).ifPresent(existente -> {
            if (!existente.getId().equals(idAtual)) {
                throw new RegraNegocioException("Já existe um perfil chamado \"" + existente.getNome() + "\".");
            }
        });
    }

    /** Converte os nomes em permissões e confere as regras da lista. */
    static Set<Permissao> validarPermissoes(List<String> nomes) {
        Set<Permissao> permissoes = EnumSet.noneOf(Permissao.class);
        for (String nome : nomes) {
            try {
                permissoes.add(Permissao.valueOf(nome == null ? "" : nome.trim()));
            } catch (IllegalArgumentException e) {
                throw new RegraNegocioException("Permissão desconhecida: " + nome + ".");
            }
        }
        if (permissoes.isEmpty()) {
            throw new RegraNegocioException("Marque pelo menos uma permissão.");
        }
        for (Permissao permissao : permissoes) {
            permissao.exigida().ifPresent(exigida -> {
                if (!permissoes.contains(exigida)) {
                    throw new RegraNegocioException("A permissão " + permissao + " exige também " + exigida + ".");
                }
            });
        }
        return permissoes;
    }
}
