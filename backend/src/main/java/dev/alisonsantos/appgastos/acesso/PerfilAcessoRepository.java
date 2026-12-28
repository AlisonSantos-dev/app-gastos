package dev.alisonsantos.appgastos.acesso;

import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;

public interface PerfilAcessoRepository extends JpaRepository<PerfilAcesso, Long> {

    List<PerfilAcesso> findAllByOrderByNomeAsc();

    @Query("SELECT p FROM PerfilAcesso p WHERE lower(p.nome) = lower(:nome)")
    Optional<PerfilAcesso> findByNomeIgnoreCase(@Param("nome") String nome);

    /**
     * Trava todos os perfis até o fim da transação. Quem mexe em acesso chama isto
     * primeiro: duas mudanças ao mesmo tempo (cada uma tirando "o outro" administrador)
     * esperam uma pela outra, e a segunda enxerga o resultado da primeira.
     */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT p FROM PerfilAcesso p ORDER BY p.id")
    List<PerfilAcesso> travarTodos();
}
