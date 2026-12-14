package dev.alisonsantos.appgastos.sync;

import dev.alisonsantos.appgastos.cartao.Cartao;
import dev.alisonsantos.appgastos.classificacao.ClassificadorLancamento;
import dev.alisonsantos.appgastos.cartao.CartaoRepository;
import dev.alisonsantos.appgastos.conta.Conta;
import dev.alisonsantos.appgastos.conta.ContaRepository;
import dev.alisonsantos.appgastos.conta.TipoConta;
import dev.alisonsantos.appgastos.destino.DestinoPadrao;
import dev.alisonsantos.appgastos.edicao.PropagadorParcelas;
import dev.alisonsantos.appgastos.fatura.Fatura;
import dev.alisonsantos.appgastos.fatura.FaturaRepository;
import dev.alisonsantos.appgastos.fatura.StatusFatura;
import dev.alisonsantos.appgastos.legenda.AplicadorLegenda;
import dev.alisonsantos.appgastos.legenda.Regra;
import dev.alisonsantos.appgastos.legenda.RegraRepository;
import dev.alisonsantos.appgastos.pluggy.dto.PluggyAccount;
import dev.alisonsantos.appgastos.pluggy.dto.PluggyBill;
import dev.alisonsantos.appgastos.pluggy.dto.PluggyCreditCardMetadata;
import dev.alisonsantos.appgastos.pluggy.dto.PluggyCreditData;
import dev.alisonsantos.appgastos.pluggy.dto.PluggyTransaction;
import dev.alisonsantos.appgastos.transacao.StatusTransacao;
import dev.alisonsantos.appgastos.transacao.Transacao;
import dev.alisonsantos.appgastos.transacao.TransacaoRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.time.ZoneId;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.function.Function;
import java.util.stream.Collectors;

/**
 * Grava no banco o que veio da Pluggy: contas, faturas e transações.
 *
 * Cada método roda numa transação do banco (@Transactional): ou grava
 * tudo daquela conta, ou nada. Se der erro no meio, o banco volta ao
 * estado anterior, sem deixar dados pela metade.
 *
 * REGRA DE OURO: o sync só atualiza o que vem do banco (valor, data,
 * status, cartão, fatura...). Ele NUNCA mexe no que você define:
 * descrição amigável, pessoa (destino), observação e classificação
 * corrigida à mão. A classificação automática é refeita a cada sync.
 */
@Service
public class SincronizacaoPersistencia {

    private static final Logger log = LoggerFactory.getLogger(SincronizacaoPersistencia.class);

    /** "Hoje" é o dia no Brasil, mesmo com o servidor em UTC. */
    private static final ZoneId FUSO_BRASIL = ZoneId.of("America/Sao_Paulo");

    private final ContaRepository contaRepository;
    private final CartaoRepository cartaoRepository;
    private final FaturaRepository faturaRepository;
    private final TransacaoRepository transacaoRepository;
    private final ClassificadorLancamento classificador;
    private final DestinoPadrao destinoPadrao;
    private final RegraRepository regraRepository;
    private final AplicadorLegenda aplicadorLegenda;
    private final PropagadorParcelas propagadorParcelas;
    private final ReferenciasTransacao referencias;

    public SincronizacaoPersistencia(ContaRepository contaRepository,
                                     CartaoRepository cartaoRepository,
                                     FaturaRepository faturaRepository,
                                     TransacaoRepository transacaoRepository,
                                     ClassificadorLancamento classificador,
                                     DestinoPadrao destinoPadrao,
                                     RegraRepository regraRepository,
                                     AplicadorLegenda aplicadorLegenda,
                                     PropagadorParcelas propagadorParcelas,
                                     ReferenciasTransacao referencias) {
        this.contaRepository = contaRepository;
        this.cartaoRepository = cartaoRepository;
        this.faturaRepository = faturaRepository;
        this.transacaoRepository = transacaoRepository;
        this.classificador = classificador;
        this.destinoPadrao = destinoPadrao;
        this.regraRepository = regraRepository;
        this.aplicadorLegenda = aplicadorLegenda;
        this.propagadorParcelas = propagadorParcelas;
        this.referencias = referencias;
    }

    // ------------------------------------------------------------------
    // Conta
    // ------------------------------------------------------------------

    /**
     * Cria a conta se for nova. Se já existir, não mexe no nome nem no
     * banco, porque você pode ter renomeado no app.
     *
     * @return o id da conta no nosso banco
     */
    @Transactional
    public Long salvarConta(String itemId, PluggyAccount contaPluggy, ResumoSincronizacao resumo) {
        Conta existente = contaRepository.findByPluggyAccountId(contaPluggy.id()).orElse(null);
        if (existente != null) {
            existente.setPluggyItemId(itemId);
            resumo.contaExistente();
            return existente.getId();
        }

        String nome = primeiroPreenchido(
                PluggyConversor.texto(contaPluggy.marketingName(), 100),
                PluggyConversor.texto(contaPluggy.name(), 100),
                "Conta " + contaPluggy.id());
        String banco = primeiroPreenchido(
                PluggyConversor.texto(contaPluggy.name(), 60),
                "Banco");

        Conta nova = new Conta(banco, nome, PluggyConversor.tipoConta(contaPluggy.type()));
        nova.setPluggyItemId(itemId);
        nova.setPluggyAccountId(contaPluggy.id());
        contaRepository.save(nova);

        resumo.contaNova();
        log.info("Sync: conta nova criada: {} ({})", nome, nova.getTipo());
        return nova.getId();
    }

    // ------------------------------------------------------------------
    // Faturas
    // ------------------------------------------------------------------

    /** Cria ou atualiza as faturas fechadas de uma conta de cartão. */
    @Transactional
    public void salvarFaturas(Long contaId, List<PluggyBill> faturasPluggy, ResumoSincronizacao resumo) {
        Conta conta = contaRepository.getReferenceById(contaId);

        for (PluggyBill faturaPluggy : faturasPluggy) {
            if (faturaPluggy.id() == null || faturaPluggy.dueDate() == null) {
                continue;
            }

            Fatura fatura = faturaRepository.findByPluggyBillId(faturaPluggy.id()).orElse(null);
            if (fatura == null) {
                // A fatura que o app já tinha PREVISTO (aberta) vira a oficial: as
                // mesmas compras, agora com o total do banco para conferir.
                LocalDate vencimento = PluggyConversor.data(faturaPluggy.dueDate());
                fatura = faturaAbertaPerto(contaId, vencimento);
                if (fatura == null) {
                    fatura = new Fatura(conta, vencimento);
                    resumo.faturaNova();
                } else {
                    resumo.faturaAtualizada();
                    log.info("Sync: a fatura aberta de {} fechou ({})", vencimento, conta.getNome());
                }
                fatura.setPluggyBillId(faturaPluggy.id());
            } else {
                resumo.faturaAtualizada();
            }

            fatura.setDataVencimento(PluggyConversor.data(faturaPluggy.dueDate()));
            fatura.setDataFechamento(PluggyConversor.data(faturaPluggy.billClosingDate()));
            fatura.setTotalOficial(faturaPluggy.totalAmount());
            fatura.setPagamentoMinimo(faturaPluggy.minimumPaymentAmount());
            fatura.setEncargos(PluggyConversor.encargos(faturaPluggy));

            // Fatura que vem da Pluggy já está fechada. "PAGA" é definido mais à frente.
            if (fatura.getStatus() == StatusFatura.ABERTA) {
                fatura.setStatus(StatusFatura.FECHADA);
            }
            faturaRepository.save(fatura);
        }
    }

    /**
     * A FATURA ABERTA (a que ainda recebe compras), a partir do que a Pluggy
     * diz da conta de cartão: quando ela fecha e quando vence.
     *
     * Ela existe no app ANTES de o banco fechar a fatura. Assim a compra de
     * hoje já cai no mês certo (ex.: compra em dezembro → fatura que vence em
     * janeiro), e você resolve o dono enquanto ainda lembra o que comprou.
     */
    @Transactional
    public void salvarFaturaAberta(Long contaId, PluggyCreditData dadosCartao) {
        // A última fatura FECHADA (com id da Pluggy): base do plano B
        Fatura ultimaFechada = faturaRepository.findByContaIdOrderByDataVencimentoDesc(contaId).stream()
                .filter(f -> f.getPluggyBillId() != null)
                .findFirst()
                .orElse(null);

        Optional<PrevisaoFatura.Datas> datas = PrevisaoFatura.faturaAbertaAtual(dadosCartao, ultimaFechada);
        if (datas.isEmpty()) {
            return;
        }
        LocalDate vencimento = datas.get().vencimento();

        Fatura aberta = faturaAbertaPerto(contaId, vencimento);
        if (aberta == null) {
            aberta = new Fatura(contaRepository.getReferenceById(contaId), vencimento);
            log.info("Sync: fatura aberta prevista, vence em {}", vencimento);
        }
        aberta.setDataVencimento(vencimento);
        aberta.setDataFechamento(datas.get().fechamento());
        faturaRepository.save(aberta);
    }

    /** A fatura aberta (sem id da Pluggy) que vence perto desta data, se existir. */
    private Fatura faturaAbertaPerto(Long contaId, LocalDate vencimento) {
        return faturaRepository.findByContaIdAndPluggyBillIdIsNullOrderByDataVencimentoAsc(contaId).stream()
                .filter(f -> pertoDe(f.getDataVencimento(), vencimento))
                .findFirst()
                .orElse(null);
    }

    /** O banco às vezes muda o vencimento em alguns dias (fim de semana, feriado). */
    private static boolean pertoDe(LocalDate uma, LocalDate outra) {
        return uma != null && outra != null && Math.abs(ChronoUnit.DAYS.between(uma, outra)) <= 7;
    }

    // ------------------------------------------------------------------
    // Transações
    // ------------------------------------------------------------------

    /**
     * Cria as transações novas e atualiza as existentes de uma conta.
     *
     * Para ser rápido, carrega tudo da conta de uma vez (transações,
     * faturas) e trabalha em memória, em vez de consultar o banco a cada
     * transação.
     */
    @Transactional
    public void salvarTransacoes(Long contaId, List<PluggyTransaction> transacoesPluggy,
                                 ResumoSincronizacao resumo) {
        Conta conta = contaRepository.findById(contaId).orElseThrow();
        boolean contaDeCartao = conta.getTipo() == TipoConta.CARTAO_CREDITO;

        // O que já temos no banco, indexado pelo id da Pluggy
        Map<String, Transacao> existentes = transacaoRepository.findByContaId(contaId).stream()
                .collect(Collectors.toMap(Transacao::getPluggyTransactionId, Function.identity()));

        Map<String, Fatura> faturasPorIdPluggy = faturaRepository
                .findByContaIdOrderByDataVencimentoDesc(contaId).stream()
                .filter(fatura -> fatura.getPluggyBillId() != null)
                .collect(Collectors.toMap(Fatura::getPluggyBillId, Function.identity()));

        // As faturas abertas (previstas), para as compras que ainda não têm fatura no banco
        List<Fatura> faturasAbertas = contaDeCartao
                ? new ArrayList<>(faturaRepository.findByContaIdAndPluggyBillIdIsNullOrderByDataVencimentoAsc(contaId))
                : new ArrayList<>();

        // As regras da legenda, carregadas uma vez só para a conta inteira
        List<Regra> regras = regraRepository.findByAtivaTrue();

        Map<String, Cartao> cartoesPorFinal = new HashMap<>();
        Set<String> idsRecebidos = new HashSet<>();
        List<Transacao> novas = new ArrayList<>();

        for (PluggyTransaction transacaoPluggy : transacoesPluggy) {
            if (transacaoPluggy.id() == null || transacaoPluggy.date() == null
                    || transacaoPluggy.amount() == null) {
                resumo.transacaoIgnorada();
                continue;
            }
            if (PluggyConversor.isProjecaoEspuria(transacaoPluggy)) {
                resumo.transacaoIgnorada();
                continue;
            }
            idsRecebidos.add(transacaoPluggy.id());

            Transacao transacao = existentes.get(transacaoPluggy.id());
            if (transacao == null) {
                transacao = new Transacao(
                        transacaoPluggy.id(),
                        conta,
                        transacaoPluggy.date(),
                        transacaoPluggy.amount(),
                        PluggyConversor.descricaoBanco(transacaoPluggy),
                        PluggyConversor.tipoMovimento(transacaoPluggy.type()),
                        PluggyConversor.status(transacaoPluggy.status()));
                novas.add(transacao);
                resumo.transacaoNova();
            } else {
                resumo.transacaoExistente();
            }

            atualizarDadosDoBanco(transacao, transacaoPluggy, conta, contaDeCartao,
                    faturasPorIdPluggy, faturasAbertas, cartoesPorFinal, resumo);

            // Parcela nova de uma compra que você já editou? Ela herda as
            // suas edições (descrição, dono, categoria...), como as irmãs.
            if (transacao.getId() == null) {
                propagadorParcelas.herdarEdicoes(transacao);
            }

            // Classifica (compra, estorno, pagamento de fatura...), menos se
            // você já tiver corrigido a classificação à mão.
            classificador.aplicar(transacao, conta.getTipo());

            // Legenda: nome, categoria e, se a regra disser, o dono.
            aplicadorLegenda.aplicar(transacao, regras);

            // Dono pelo cartão (ou pela conta), menos se você já tiver
            // escolhido à mão ou uma regra tiver decidido.
            destinoPadrao.aplicar(transacao);
        }

        transacaoRepository.saveAll(novas);
        tratarPendentesQueSumiram(existentes.values(), idsRecebidos, novas, resumo);
    }

    /**
     * Copia para a transação tudo o que vem do banco.
     * As transações existentes só são gravadas se algum valor mudar:
     * o Hibernate compara antes de mandar o UPDATE.
     */
    private void atualizarDadosDoBanco(Transacao transacao,
                                       PluggyTransaction transacaoPluggy,
                                       Conta conta,
                                       boolean contaDeCartao,
                                       Map<String, Fatura> faturasPorIdPluggy,
                                       List<Fatura> faturasAbertas,
                                       Map<String, Cartao> cartoesPorFinal,
                                       ResumoSincronizacao resumo) {
        transacao.setDataTransacao(transacaoPluggy.date());
        transacao.setValor(transacaoPluggy.amount());
        transacao.setStatus(PluggyConversor.status(transacaoPluggy.status()));
        transacao.setTipoMovimento(PluggyConversor.tipoMovimento(transacaoPluggy.type()));
        transacao.setCategoriaPluggy(PluggyConversor.texto(transacaoPluggy.category(), 100));
        transacao.setCategoriaPluggyId(PluggyConversor.texto(transacaoPluggy.categoryId(), 20));
        transacao.setOperacaoPluggy(PluggyConversor.texto(transacaoPluggy.operationType(), 40));
        transacao.setCnpj(transacaoPluggy.merchant() == null ? null
                : PluggyConversor.cnpj(transacaoPluggy.merchant().cnpj()));
        transacao.setMerchantNome(PluggyConversor.nomeEstabelecimento(transacaoPluggy.merchant()));
        transacao.setContraparteNome(PluggyConversor.contraparte(transacaoPluggy));

        PluggyCreditCardMetadata dadosCartao = transacaoPluggy.creditCardMetadata();

        // A fatura: a fechada que o banco informa (billId) ou, enquanto ela
        // não fecha, a aberta prevista pela data da compra.
        if (contaDeCartao) {
            String billId = dadosCartao == null ? null : dadosCartao.billId();
            Fatura fechada = billId == null ? null : faturasPorIdPluggy.get(billId);
            // A data do LANÇAMENTO (e não a da compra): numa parcela, a compra é
            // de meses atrás, mas o lançamento é deste ciclo da fatura.
            LocalDate dataDoLancamento = PluggyConversor.data(transacaoPluggy.date());
            transacao.setFatura(fechada != null ? fechada
                    : faturaAbertaPara(dataDoLancamento, faturasAbertas));
        }

        if (dadosCartao == null) {
            return;
        }

        transacao.setDataCompra(dadosCartao.purchaseDate());
        transacao.setMcc(dadosCartao.payeeMCC());
        definirParcela(transacao, dadosCartao);

        // Cartão: pelo final. Se for um final novo, cria o cartão como PENDENTE.
        String finalCartao = PluggyConversor.ultimosDigitosCartao(dadosCartao);
        if (contaDeCartao && finalCartao != null) {
            transacao.setCartao(cartoesPorFinal.computeIfAbsent(finalCartao,
                    digitos -> buscarOuCriarCartao(conta, digitos, resumo)));
        }
    }

    /**
     * A fatura aberta em que o lançamento cai (ver PrevisaoFatura). Se ele
     * é depois do fechamento da última aberta, prevê a do mês seguinte.
     * Sem faturas abertas, fica sem fatura até o banco fechar, como antes.
     */
    private Fatura faturaAbertaPara(LocalDate dataDoLancamento, List<Fatura> faturasAbertas) {
        LocalDate hoje = LocalDate.now(FUSO_BRASIL);
        PrevisaoFatura.Escolha escolha = PrevisaoFatura.escolher(dataDoLancamento, faturasAbertas, hoje);
        if (escolha instanceof PrevisaoFatura.Escolha.PrecisaDaSeguinte) {
            // Compra depois do fechamento da aberta (ex.: dia 3, e ela fechou dia 2):
            // prevê a do mês seguinte, uma só (parcelas futuras já ficaram de fora)
            Fatura seguinte = faturaRepository.save(
                    PrevisaoFatura.seguinte(faturasAbertas.get(faturasAbertas.size() - 1)));
            faturasAbertas.add(seguinte);
            log.info("Sync: fatura seguinte prevista, vence em {}", seguinte.getDataVencimento());
            escolha = PrevisaoFatura.escolher(dataDoLancamento, faturasAbertas, hoje);
        }
        return escolha instanceof PrevisaoFatura.Escolha.Esta esta ? esta.fatura() : null;
    }

    /** Só grava a parcela se for coerente (ex.: 2 de 4). O banco exige isso. */
    private void definirParcela(Transacao transacao, PluggyCreditCardMetadata dadosCartao) {
        Integer numero = dadosCartao.installmentNumber();
        Integer total = dadosCartao.totalInstallments();
        if (numero != null && total != null && total >= 1 && numero >= 1 && numero <= total) {
            transacao.setParcela(numero.shortValue(), total.shortValue());
        } else {
            transacao.setParcela(null, null);
        }
    }

    private Cartao buscarOuCriarCartao(Conta conta, String ultimosDigitos, ResumoSincronizacao resumo) {
        return cartaoRepository.findByContaIdAndUltimosDigitos(conta.getId(), ultimosDigitos)
                .orElseGet(() -> {
                    Cartao novo = cartaoRepository.save(new Cartao(conta, ultimosDigitos));
                    resumo.cartaoNovo();
                    log.info("Sync: cartão novo encontrado: final {} na conta {}", ultimosDigitos, conta.getNome());
                    return novo;
                });
    }

    /**
     * Transação PENDENTE que estava no banco e não veio mais da Pluggy:
     * normalmente é porque ela foi CONFIRMADA com outro id, ou foi cancelada.
     * Sem remover, ela ficaria duplicada.
     *
     * Antes de apagar, procura a confirmada que é a mesma compra
     * (CasadorPendentes). Achou? A confirmada herda tudo o que você já
     * tinha definido na pendente (dono, nome, categoria, divisão, revisão),
     * e o que apontava para a pendente (conta fixa, recebimento,
     * contestação) passa a apontar para a confirmada.
     */
    private void tratarPendentesQueSumiram(Iterable<Transacao> existentes, Set<String> idsRecebidos,
                                           List<Transacao> novas, ResumoSincronizacao resumo) {
        List<Transacao> sumiram = new ArrayList<>();
        for (Transacao transacao : existentes) {
            if (transacao.getStatus() == StatusTransacao.PENDENTE
                    && !idsRecebidos.contains(transacao.getPluggyTransactionId())) {
                sumiram.add(transacao);
            }
        }
        if (sumiram.isEmpty()) {
            return;
        }

        List<CasadorPendentes.Par> pares = CasadorPendentes.casar(sumiram, novas);
        Set<Long> substituidas = new HashSet<>();
        for (CasadorPendentes.Par par : pares) {
            Transacao pendente = par.pendente();
            Transacao confirmada = par.confirmada();
            PropagadorParcelas.copiarEdicoes(pendente, confirmada);
            referencias.transferir(pendente.getId(), confirmada.getId());
            substituidas.add(pendente.getId());
            log.info("Sync: pendente {} confirmada como {} (as edições foram mantidas)",
                    pendente.getPluggyTransactionId(), confirmada.getPluggyTransactionId());
        }
        for (Transacao transacao : sumiram) {
            if (!substituidas.contains(transacao.getId())) {
                referencias.soltar(transacao.getId());
            }
        }

        transacaoRepository.deleteAll(sumiram);
        resumo.pendentesSubstituidas(pares.size());
        resumo.pendentesRemovidas(sumiram.size() - pares.size());
        log.info("Sync: {} pendente(s) sumiram da Pluggy: {} confirmada(s) com outro id, {} removida(s)",
                sumiram.size(), pares.size(), sumiram.size() - pares.size());
    }

    private String primeiroPreenchido(String... valores) {
        for (String valor : valores) {
            if (valor != null) {
                return valor;
            }
        }
        return null;
    }
}
