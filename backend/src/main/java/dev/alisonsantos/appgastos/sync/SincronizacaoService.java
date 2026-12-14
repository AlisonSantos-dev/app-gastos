package dev.alisonsantos.appgastos.sync;

import dev.alisonsantos.appgastos.contafixa.ConciliacaoService;
import dev.alisonsantos.appgastos.pluggy.PluggyApiClient;
import dev.alisonsantos.appgastos.pluggy.PluggyProperties;
import dev.alisonsantos.appgastos.pluggy.dto.PluggyAccount;
import dev.alisonsantos.appgastos.pluggy.dto.PluggyItem;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.support.CronExpression;
import org.springframework.stereotype.Service;

import java.time.Instant;
import java.time.ZonedDateTime;
import java.util.List;
import java.util.concurrent.atomic.AtomicBoolean;

/**
 * Orquestra a sincronização com a Pluggy.
 *
 * Para cada banco configurado no .env:
 *   1. confere a conexão (status, última atualização, autorização do Open Finance);
 *   2. busca as contas e grava as novas;
 *   3. se for cartão, busca e grava as faturas;
 *   4. busca todas as transações e grava/atualiza.
 *
 * No final, procura no extrato os pagamentos das contas fixas e guarda
 * o resultado no histórico (tabela "sincronizacao").
 *
 * As chamadas à Pluggy acontecem AQUI, fora de transação do banco.
 * A gravação fica na SincronizacaoPersistencia, com @Transactional.
 * Assim o banco de dados não fica "preso" esperando a resposta da internet.
 *
 * Um erro numa conta não derruba as outras: ele é anotado no resumo,
 * e a sincronização segue para a próxima.
 */
@Service
public class SincronizacaoService {

    private static final Logger log = LoggerFactory.getLogger(SincronizacaoService.class);

    private final PluggyApiClient apiClient;
    private final PluggyProperties properties;
    private final SincronizacaoPersistencia persistencia;
    private final ConciliacaoService conciliacaoContasFixas;
    private final ExecucaoSincronizacaoRepository historico;
    private final AgendamentoProperties agendamento;

    /** Impede duas sincronizações ao mesmo tempo (ex.: clique duplo, ou o botão na hora do automático). */
    private final AtomicBoolean emAndamento = new AtomicBoolean(false);

    public SincronizacaoService(PluggyApiClient apiClient,
                                PluggyProperties properties,
                                SincronizacaoPersistencia persistencia,
                                ConciliacaoService conciliacaoContasFixas,
                                ExecucaoSincronizacaoRepository historico,
                                AgendamentoProperties agendamento) {
        this.apiClient = apiClient;
        this.properties = properties;
        this.persistencia = persistencia;
        this.conciliacaoContasFixas = conciliacaoContasFixas;
        this.historico = historico;
        this.agendamento = agendamento;
    }

    /** O "Sincronizar agora". */
    public ResumoSincronizacao sincronizar() {
        return sincronizar(OrigemSincronizacao.MANUAL);
    }

    /**
     * Sincroniza todos os bancos.
     *
     * @throws IllegalStateException se já houver uma sincronização rodando
     */
    public ResumoSincronizacao sincronizar(OrigemSincronizacao origem) {
        if (!emAndamento.compareAndSet(false, true)) {
            throw new IllegalStateException("Já existe uma sincronização em andamento. Aguarde ela terminar.");
        }

        ResumoSincronizacao resumo = new ResumoSincronizacao();
        resumo.setOrigem(origem);
        try {
            log.info("Sync ({}): iniciando sincronização de {} banco(s)", origem, properties.itemIds().size());
            if (properties.itemIds().isEmpty()) {
                resumo.adicionarErro("Nenhum banco configurado. Defina PLUGGY_ITEM_IDS no .env.");
            }
            for (String itemId : properties.itemIds()) {
                verificarConexao(itemId.trim(), resumo);
                sincronizarBanco(itemId.trim(), resumo);
            }
            conciliarContasFixas(resumo);
        } finally {
            resumo.finalizar();
            emAndamento.set(false);
        }

        guardarNoHistorico(resumo);
        log.info("Sync ({}): concluída em {}s: {}", origem, resumo.getDuracaoSegundos(), resumo);
        return resumo;
    }

    /** A última sincronização e quando roda a próxima automática. */
    public UltimaSincronizacaoResponse ultima() {
        UltimaSincronizacaoResponse.Execucao ultima = historico.findFirstByOrderByInicioDesc()
                .map(UltimaSincronizacaoResponse.Execucao::de)
                .orElse(null);
        return new UltimaSincronizacaoResponse(ultima, agendamento.automatica(), proximaAgendada());
    }

    private Instant proximaAgendada() {
        if (!agendamento.automatica()) {
            return null;
        }
        try {
            ZonedDateTime proxima = CronExpression.parse(agendamento.cron())
                    .next(ZonedDateTime.now(agendamento.fuso()));
            return proxima == null ? null : proxima.toInstant();
        } catch (IllegalArgumentException e) {
            log.warn("app.sync.cron inválido: {}", agendamento.cron());
            return null;
        }
    }

    /**
     * Confere como está a conexão com o banco. Um erro aqui NÃO impede o
     * sync: as contas e transações ainda são buscadas normalmente.
     */
    private void verificarConexao(String itemId, ResumoSincronizacao resumo) {
        try {
            PluggyItem item = apiClient.buscarItem(itemId);
            if (item != null) {
                ConexaoBanco conexao = AvaliadorConexao.avaliar(item, Instant.now(), agendamento.fuso());
                resumo.adicionarConexao(conexao);
                conexao.avisos().forEach(aviso -> log.warn("Sync: {}", aviso));
            }
        } catch (RuntimeException e) {
            log.warn("Sync: não consegui conferir a conexão do item {}: {}", itemId, e.getMessage());
        }
    }

    /** Com o extrato atualizado, procura os pagamentos das contas fixas. Um erro aqui não derruba o sync. */
    private void conciliarContasFixas(ResumoSincronizacao resumo) {
        try {
            int encontrados = conciliacaoContasFixas.conciliarAposSync();
            log.info("Sync: {} pagamento(s) de contas fixas encontrado(s)", encontrados);
        } catch (RuntimeException e) {
            log.warn("Sync: falha ao procurar os pagamentos das contas fixas", e);
            resumo.adicionarErro("Contas fixas: " + e.getMessage());
        }
    }

    /** Guarda o placar no histórico. Se falhar, só registra no log: o sync em si já deu certo. */
    private void guardarNoHistorico(ResumoSincronizacao resumo) {
        try {
            historico.save(ExecucaoSincronizacao.de(resumo));
        } catch (RuntimeException e) {
            log.warn("Sync: não consegui guardar no histórico", e);
        }
    }

    private void sincronizarBanco(String itemId, ResumoSincronizacao resumo) {
        List<PluggyAccount> contas;
        try {
            contas = apiClient.listarContas(itemId);
        } catch (RuntimeException e) {
            log.error("Sync: erro ao buscar as contas do item {}", itemId, e);
            resumo.adicionarErro("Banco " + itemId + ": " + e.getMessage());
            return;
        }

        for (PluggyAccount conta : contas) {
            try {
                Long contaId = persistencia.salvarConta(itemId, conta, resumo);

                if ("CREDIT".equals(conta.type())) {
                    // Primeiro as fechadas (que podem "fechar" uma aberta prevista)...
                    persistencia.salvarFaturas(contaId, apiClient.listarFaturas(conta.id()), resumo);
                    // ...depois a aberta, com as datas que a Pluggy informa do cartão
                    persistencia.salvarFaturaAberta(contaId, conta.creditData());
                }

                // Sem datas: busca todo o histórico disponível na Pluggy
                persistencia.salvarTransacoes(contaId, apiClient.listarTransacoes(conta.id(), null, null), resumo);

            } catch (RuntimeException e) {
                log.error("Sync: erro ao sincronizar a conta {}", conta.id(), e);
                resumo.adicionarErro("Conta " + PluggyConversor.texto(conta.name(), 60) + ": " + e.getMessage());
            }
        }
    }
}
