package dev.alisonsantos.appgastos.usuario;

import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Optional;

public interface LinkSenhaRepository extends JpaRepository<LinkSenha, Long> {

    /** Procura o link pelo hash do código (já trazendo o usuário e a pessoa dele). */
    @EntityGraph(attributePaths = {"usuario", "usuario.pessoa"})
    Optional<LinkSenha> findByCodigoHash(String codigoHash);

    /** Cancela os links ainda não usados de um usuário (ao gerar um novo, ou ao definir a senha). */
    @Modifying
    @Query("DELETE FROM LinkSenha l WHERE l.usuario.id = :usuarioId AND l.usadoEm IS NULL")
    int apagarNaoUsados(@Param("usuarioId") Long usuarioId);
}
