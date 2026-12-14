/*
 * TELA DE TRANSAÇÕES: a lista de todos os lançamentos, com filtros,
 * e o editor que abre do lado quando você clica numa compra.
 *
 * Ela é o "pai" do EditorTransacao:
 *   - entrega a transação escolhida e a lista de pessoas (inputs),
 *   - escuta os avisos "alterou" e "fechar" (outputs).
 *
 * Dá para chegar aqui já filtrado, pela URL: /transacoes?texto=UBER
 * (a Caixa usa isso no botão "Editar").
 */
import { Component, computed, effect, inject, input, signal } from '@angular/core';
import { CurrencyPipe, DatePipe } from '@angular/common';
import { FormsModule } from '@angular/forms';

import { PessoaService } from '../../servicos/pessoa.service';
import { TransacaoService } from '../../servicos/transacao.service';
import { FiltroTransacoes, Pessoa, Transacao } from '../../shared/modelos';
import { AvisoAlteracao, EditorTransacao } from './editor-transacao/editor-transacao';

const TAMANHO_PAGINA = 50;

@Component({
  selector: 'app-transacoes-page',
  imports: [FormsModule, CurrencyPipe, DatePipe, EditorTransacao],
  templateUrl: './transacoes-page.html',
  styleUrl: './transacoes-page.scss',
})
export class TransacoesPage {
  private readonly transacaoService = inject(TransacaoService);
  private readonly pessoaService = inject(PessoaService);

  /** Vem da URL: /transacoes?texto=... */
  readonly texto = input<string>();

  // ---------- filtros (ligados aos campos com [(ngModel)]) ----------
  filtro: FiltroTransacoes = { texto: '', de: '', ate: '', cartao: '', somenteGastos: true, pessoaId: null };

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

    // Quando a URL traz ?texto=..., usa como filtro e busca.
    // (o effect roda uma vez no começo e de novo se o texto da URL mudar)
    effect(() => {
      this.filtro.texto = this.texto() ?? '';
      this.buscar();
    });
  }

  // ======================================================= busca

  buscar(): void {
    this.carregando.set(true);
    this.erro.set(null);
    this.transacaoService.listar(this.filtro, 0, TAMANHO_PAGINA).subscribe({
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
    this.transacaoService.listar(this.filtro, proxima, TAMANHO_PAGINA).subscribe({
      next: (pagina) => {
        this.itens.update((atuais) => [...atuais, ...pagina.conteudo]);
        this.pagina.set(proxima);
        this.carregando.set(false);
      },
      error: () => this.carregando.set(false),
    });
  }

  limparFiltros(): void {
    this.filtro = { texto: '', de: '', ate: '', cartao: '', somenteGastos: true, pessoaId: null };
    this.buscar();
  }

  // ======================================================= editor

  abrir(t: Transacao): void {
    this.selecionada.set(t);
  }

  fecharEditor(): void {
    this.selecionada.set(null);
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
