package dev.alisonsantos.appgastos.usuario;

import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;

public interface UsuarioRepository extends JpaRepository<Usuario, Long> {

    @EntityGraph(attributePaths = {"pessoa", "perfil", "perfil.permissoes"})
    Optional<Usuario> findByEmail(String email);

    @EntityGraph(attributePaths = {"pessoa", "perfil", "perfil.permissoes"})
    List<Usuario> findAllByOrderByEmailAsc();

    /** O usuário já com a pessoa ligada a ele (usado a cada requisição da área do membro). */
    @EntityGraph(attributePaths = {"pessoa", "perfil", "perfil.permissoes"})
    Optional<Usuario> findWithPessoaById(Long id);

    boolean existsByEmail(String email);

    boolean existsByPessoaId(Long pessoaId);

    /** Quantos usuários usam o perfil (a tela de perfis mostra e a exclusão confere). */
    long countByPerfilId(Long perfilId);

    /** Há alguém vinculado ao perfil sem uma pessoa ligada? (perfil sem DADOS_FAMILIA_VER exige pessoa) */
    boolean existsByPerfilIdAndPessoaIsNull(Long perfilId);

    /** Quantos usuários ATIVOS têm ACESSO_ADMINISTRAR. Nunca pode chegar a zero. */
    @Query("""
            SELECT count(u) FROM Usuario u
            WHERE u.ativo = true
              AND :permissao MEMBER OF u.perfil.permissoes
            """)
    long contarAtivosComPermissao(@Param("permissao") dev.alisonsantos.appgastos.acesso.Permissao permissao);
}
