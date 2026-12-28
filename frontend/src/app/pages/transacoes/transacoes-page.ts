/*
 * TELA "CARTÃO DE CRÉDITO" (rota /transacoes): as compras do cartão, pelo
 * MÊS DA FATURA, com filtros, e o editor que abre do lado quando você clica.
 *
 * O mês aqui é o da FATURA (o vencimento), como no Fechamento: as compras
 * de dezembro aparecem em JANEIRO, porque é a fatura que vence em janeiro.
 * Enquanto a fatura não fecha, ela é uma fatura "aberta" (prevista): as
 * compras vão entrando a cada sincronização, e você já define o dono.
 *
 * A conta corrente (Pix, boletos, transferências) NÃO aparece aqui: ela tem
 * a tela própria, "Conta corrente".
 *
 *
 * Ela é o "pai" do EditorTransacao:
 *   - entrega a transação escolhida e a lista de pessoas (inputs),
 *   - escuta os avisos "alterou" e "fechar" (outputs).
 *
 * Dá para chegar aqui já filtrado, pela URL: /transacoes?texto=UBER
 * (a Caixa usa isso no botão "Editar").
 *
 * E pelo Dashboard (Etapa 37), ao clicar numa categoria:
 *   /transacoes?mes=2027-01&categoria=Mercado&pessoa=2
 *   /transacoes?mes=2027-01&semCategoria=true
 */
import { Component, computed, effect, inject, input, signal, untracked } from '@angular/core';
import { CurrencyPipe, DatePipe } from '@angular/common';
import { FormsModule } from '@angular/forms';

import { AuthService } from '../../core/auth/auth.service';
import { CartaoService } from '../../servicos/cartao.service';
import { FechamentoService } from '../../servicos/fechamento.service';
import { PessoaService } from '../../servicos/pessoa.service';
import { SeletorMes } from '../../shared/componentes/seletor-mes/seletor-mes';
import { competenciaAtual, deslocar, rotulo } from '../../shared/competencia';
import { TransacaoService } from '../../servicos/transacao.service';
import { Conta, ConferenciaFatura, FiltroTransacoes, Pessoa, Transacao } from '../../shared/modelos';
import { AvisoAlteracao, EditorTransacao } from './editor-transacao/editor-transacao';

const TAMANHO_PAGINA = 50;

@Component({
  selector: 'app-transacoes-page',
  imports: [FormsModule, CurrencyPipe, DatePipe, EditorTransacao, SeletorMes],
  templateUrl: './transacoes-page.html',
  styleUrl: './transacoes-page.scss',
})
export class TransacoesPage {
  private readonly auth = inject(AuthService);
  private readonly transacaoService = inject(TransacaoService);
  private readonly pessoaService = inject(PessoaService);
  private readonly fechamentoService = inject(FechamentoService);
  private readonly cartaoService = inject(CartaoService);

  /** Vem da URL: /transacoes?texto=... */
  readonly texto = input<string>();
  /** Vêm da URL, pelo Dashboard: o mês da fatura, a categoria e a pessoa */
  readonly mes = input<string>();
  readonly categoria = input<string>();
  readonly semCategoria = input<string>();
  readonly pessoa = input<string>();

  /** A categoria que veio do Dashboard (aparece como uma "etiqueta" com ✕ para tirar) */
  readonly filtroCategoria = signal<string | null>(null);
  readonly filtroSemCategoria = signal(false);

  // ---------- o mês da fatura ----------
  /**
   * Começa no mês que vem: a fatura que vence no mês que vem é a que está
   * recebendo as compras de agora (ex.: em dezembro, a de janeiro).
   */
  readonly competencia = signal(deslocar(competenciaAtual(), 1));
  /** "Todos os meses": busca sem o mês (a Caixa usa, no botão "Editar") */
  readonly todosOsMeses = signal(false);
  /** As faturas do mês (aberta ou fechada, e quanto soma) */
  readonly faturas = signal<ConferenciaFatura[]>([]);
  readonly rotulo = rotulo;

  // ---------- filtros (ligados aos campos com [(ngModel)]) ----------
  filtro: FiltroTransacoes = { texto: '', cartao: '', somenteGastos: true, pessoaId: null, contaId: null };

  /** Os cartões (as contas de cartão: Nubank, Santander...) para o filtro */
  readonly contasCartao = signal<Conta[]>([]);

  // ---------- estado ----------
  readonly itens = signal<Transacao[]>([]);
  readonly totalElementos = signal(0);
  readonly pagina = signal(0);
  readonly carregando = signal(false);
  readonly erro = signal<string | null>(null);
  readonly pessoas = signal<Pessoa[]>([]);
  readonly selecionada = signal<Transacao | null>(null);
  readonly mensagem = signal<string | null>(null);

  readonly temMais = computed(() => this.itens().length < this.totalElementos());

  constructor() {
    this.pessoaService.listar().subscribe({ next: (lista) => this.pessoas.set(lista) });
    this.cartaoService.listarContas().subscribe({
      next: (lista) => this.contasCartao.set(lista.filter((c) => c.tipo === 'CARTAO_CREDITO' && c.ativa)),
    });

    // Quando a URL traz ?texto=..., procura em TODOS os meses (veio da Caixa).
    effect(() => {
      const texto = this.texto() ?? '';
      untracked(() => {
        this.filtro.texto = texto;
        if (texto) this.todosOsMeses.set(true);
      });
    });

    // Veio do Dashboard (?mes=...&categoria=...): já abre filtrado
    effect(() => {
      const mes = this.mes();
      const categoria = this.categoria();
      const semCategoria = this.semCategoria() === 'true';
      const pessoa = this.pessoa();
      untracked(() => {
        if (mes) {
          this.competencia.set(mes);
          this.todosOsMeses.set(false);
        }
        if (pessoa) this.filtro.pessoaId = Number(pessoa);
        this.filtroCategoria.set(categoria || null);
        this.filtroSemCategoria.set(semCategoria);
      });
    });

    // Quando o mês, o "todos os meses" ou a categoria mudam, busca de novo
    effect(() => {
      this.competencia();
      this.todosOsMeses();
      this.filtroCategoria();
      this.filtroSemCategoria();
      untracked(() => {
        this.buscar();
        this.carregarFaturas();
      });
    });
  }

  /** Tira o filtro de categoria que veio do Dashboard */
  limparCategoria(): void {
    this.filtroCategoria.set(null);
    this.filtroSemCategoria.set(false);
  }

  // ======================================================= busca

  /** O filtro de verdade: o da tela + só cartão + o mês da fatura */
  private filtroCompleto(): FiltroTransacoes {
    return {
      ...this.filtro,
      tipoConta: 'CARTAO_CREDITO',
      competencia: this.todosOsMeses() ? undefined : this.competencia(),
      categoria: this.filtroCategoria(),
      semCategoria: this.filtroSemCategoria(),
    };
  }

  /** As faturas do mês, do Fechamento (a mesma conferência do Início) */
  carregarFaturas(): void {
    if (this.todosOsMeses()) {
      this.faturas.set([]);
      return;
    }
    this.fechamentoService.consultar(this.competencia()).subscribe({
      next: (f) => this.faturas.set(f.conferencia),
      error: () => this.faturas.set([]),
    });
  }

  buscar(): void {
    this.carregando.set(true);
    this.erro.set(null);
    this.transacaoService.listar(this.filtroCompleto(), 0, TAMANHO_PAGINA).subscribe({
      next: (pagina) => {
        this.itens.set(pagina.conteudo);
        this.totalElementos.set(pagina.totalElementos);
        this.pagina.set(0);
        this.carregando.set(false);
      },
      error: () => {
        this.carregando.set(false);
        this.erro.set('Não consegui carregar as transações.');
      },
    });
  }

  carregarMais(): void {
    const proxima = this.pagina() + 1;
    this.carregando.set(true);
    this.transacaoService.listar(this.filtroCompleto(), proxima, TAMANHO_PAGINA).subscribe({
      next: (pagina) => {
        this.itens.update((atuais) => [...atuais, ...pagina.conteudo]);
        this.pagina.set(proxima);
        this.carregando.set(false);
      },
      error: () => this.carregando.set(false),
    });
  }

  limparFiltros(): void {
    this.filtro = { texto: '', cartao: '', somenteGastos: true, pessoaId: null, contaId: null };
    this.todosOsMeses.set(false);
    if (this.filtroCategoria() || this.filtroSemCategoria()) {
      this.limparCategoria(); // a mudança já dispara a busca (o effect do mês e da categoria)
    } else {
      this.buscar();
    }
  }

  /**
   * Clicar no cartãozinho da fatura filtra a lista por aquele cartão
   * (clicar de novo tira o filtro). A fatura traz o NOME da conta.
   */
  filtrarPorFatura(f: ConferenciaFatura): void {
    const conta = this.contasCartao().find((c) => c.nome === f.cartao);
    if (!conta) return;
    this.filtro.contaId = this.filtro.contaId === conta.id ? null : conta.id;
    this.buscar();
  }

  /** O cartãozinho está "escolhido" (é o cartão do filtro)? */
  faturaEscolhida(f: ConferenciaFatura): boolean {
    const conta = this.contasCartao().find((c) => c.nome === f.cartao);
    return !!conta && this.filtro.contaId === conta.id;
  }

  // ======================================================= editor

  /** Sem TRANSACOES_EDITAR a lista é só consulta: clicar na linha não abre o editor */
  readonly podeEditar = computed(() => this.auth.pode('TRANSACOES_EDITAR'));
  /** Sem DADOS_FAMILIA_VER, a tela mostra só as compras da própria pessoa (some o filtro de pessoa) */
  readonly veFamilia = this.auth.veFamilia;

  abrir(t: Transacao): void {
    if (!this.podeEditar()) return;
    this.selecionada.set(t);
  }

  fecharEditor(): void {
    this.selecionada.set(null);
  }

  /** O editor criou uma pessoa: entra na nossa lista (dono e próximos editores) */
  aoCriarPessoa(pessoa: Pessoa): void {
    this.pessoas.update((lista) => [...lista, pessoa].sort((a, b) => a.nome.localeCompare(b.nome)));
  }

  /** O editor avisou que algo mudou */
  aoAlterar(aviso: AvisoAlteracao): void {
    this.mostrar(aviso.mensagem);

    if (!aviso.resultado) {
      // Regra nova: pode ter mudado várias compras da lista. Busca tudo de novo.
      this.buscar();
      this.fecharEditor();
      return;
    }

    // Troca na lista só as transações que voltaram atualizadas (as parcelas também)
    const atualizadas = new Map(aviso.resultado.transacoes.map((t) => [t.id, t]));
    this.itens.update((lista) => lista.map((t) => atualizadas.get(t.id) ?? t));

    // O editor continua aberto, agora com os dados novos
    const atual = this.selecionada();
    if (atual && atualizadas.has(atual.id)) {
      this.selecionada.set(atualizadas.get(atual.id)!);
    }
  }

  private mostrar(texto: string): void {
    this.mensagem.set(texto);
    setTimeout(() => {
      if (this.mensagem() === texto) this.mensagem.set(null);
    }, 6000);
  }

  // ======================================================= apoio para o HTML

  /** Texto da coluna "Dono": o nome, ou as pessoas da divisão */
  dono(t: Transacao): string {
    if (t.divisao.length > 0) {
      return t.divisao.map((d) => d.pessoa).join(' + ');
    }
    return t.pessoa ?? '';
  }
}
