package dev.alisonsantos.appgastos.usuario;

import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface UsuarioRepository extends JpaRepository<Usuario, Long> {

    @EntityGraph(attributePaths = "pessoa")
    Optional<Usuario> findByEmail(String email);

    @EntityGraph(attributePaths = "pessoa")
    List<Usuario> findAllByOrderByEmailAsc();

    /** O usuário já com a pessoa ligada a ele (usado a cada requisição da área do membro). */
    @EntityGraph(attributePaths = "pessoa")
    Optional<Usuario> findWithPessoaById(Long id);

    boolean existsByEmail(String email);

    boolean existsByPessoaId(Long pessoaId);
}
