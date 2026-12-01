package dev.alisonsantos.appgastos.contafixa;

import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface GrupoVisivelRepository extends JpaRepository<GrupoVisivel, Long> {

    /** Os grupos que uma pessoa pode ver. */
    List<GrupoVisivel> findByPessoaId(Long pessoaId);

    @EntityGraph(attributePaths = "pessoa")
    List<GrupoVisivel> findAllByOrderByGrupoAsc();

    void deleteByGrupo(String grupo);
}
