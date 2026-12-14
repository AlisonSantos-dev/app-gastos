package dev.alisonsantos.appgastos.sync;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;

public interface ExecucaoSincronizacaoRepository extends JpaRepository<ExecucaoSincronizacao, Long> {

    /** A sincronização mais recente (manual ou agendada). */
    Optional<ExecucaoSincronizacao> findFirstByOrderByInicioDesc();
}
