/*
 * DETALHE DE UM MÊS (área do membro): /meus-meses/2026-12
 *
 *   - o resumo (devia, pagou, falta),
 *   - as linhas da conta da pessoa (cartão, conta, contas fixas),
 *   - o botão "Não é meu" em cada compra (abre uma contestação),
 *   - os pagamentos registrados,
 *   - as contas fixas das casas que a pessoa pode ver (ex.: "Nossa casa" para a Gabi).
 *
 * O "competencia" vem da própria URL, pelo input() (withComponentInputBinding).
 */
import { Component, computed, effect, inject, input, signal, untracked } from '@angular/core';
import { CurrencyPipe, DatePipe } from '@angular/common';
import { FormsModule } from '@angular/forms';
import { HttpErrorResponse } from '@angular/common/http';
import { RouterLink } from '@angular/router';

import { AreaMembroService } from '../../../servicos/area-membro.service';
import { rotulo } from '../../../shared/competencia';
import { ContaFixaMes, Contestacao, DetalheMesMembro, ItemFechamento } from '../../../shared/modelos';
import { TEXTO_SITUACAO, classeSituacao } from '../../../shared/situacao';

@Component({
  selector: 'app-mes-detalhe-page',
  imports: [CurrencyPipe, DatePipe, FormsModule, RouterLink],
  templateUrl: './mes-detalhe-page.html',
  styleUrl: './mes-detalhe-page.scss',
})
export class MesDetalhePage {
  private readonly areaMembro = inject(AreaMembroService);

  /** Vem da URL: /meus-meses/:competencia */
  readonly competencia = input.required<string>();

  readonly detalhe = signal<DetalheMesMembro | null>(null);
  readonly contasFixas = signal<ContaFixaMes[]>([]);
  readonly contestacoes = signal<Contestacao[]>([]);
  readonly erro = signal<string | null>(null);
  readonly mensagem = signal<string | null>(null);
  readonly enviando = signal(false);

  /** De qual compra o formulário "Não é meu" está aberto */
  readonly contestandoId = signal<number | null>(null);
  motivo = '';

  readonly titulo = computed(() => rotulo(this.competencia()));
  readonly texto = TEXTO_SITUACAO;
  readonly classeSituacao = classeSituacao;

  /** As linhas separadas em grupos, para mostrar com subtítulos */
  readonly gastos = computed(() => (this.detalhe()?.itens ?? []).filter((i) => i.origem !== 'CONTA_FIXA'));
  readonly fixas = computed(() => (this.detalhe()?.itens ?? []).filter((i) => i.origem === 'CONTA_FIXA'));

  /** As contestações deste mês, por compra (para mostrar o status ao lado do item) */
  readonly contestacaoPorCompra = computed(() => {
    const mapa = new Map<number, Contestacao>();
    for (const c of this.contestacoes()) {
      if (c.competencia === this.competencia()) mapa.set(c.transacaoId, c);
    }
    return mapa;
  });

  constructor() {
    effect(() => {
      const competencia = this.competencia();
      untracked(() => this.carregar(competencia));
    });
  }

  private carregar(competencia: string): void {
    this.erro.set(null);
    this.areaMembro.mes(competencia).subscribe({
      next: (d) => this.detalhe.set(d),
      error: (falha: HttpErrorResponse) =>
        this.erro.set(falha.status === 404 ? 'Esse mês ainda não foi fechado.' : 'Não consegui carregar o mês.'),
    });
    this.areaMembro.contasFixas(competencia).subscribe({ next: (l) => this.contasFixas.set(l) });
    this.areaMembro.minhasContestacoes().subscribe({ next: (l) => this.contestacoes.set(l) });
  }

  // ======================================================= contestar

  abrirContestacao(item: ItemFechamento): void {
    this.contestandoId.set(item.transacaoId);
    this.motivo = '';
  }

  enviarContestacao(): void {
    const id = this.contestandoId();
    if (!id) return;
    this.enviando.set(true);
    this.areaMembro.contestar(id, this.motivo.trim() || null).subscribe({
      next: (c) => {
        this.enviando.set(false);
        this.contestandoId.set(null);
        this.contestacoes.update((lista) => [c, ...lista]);
        this.mostrar('Pronto! O Alison vai ver e te responder.');
      },
      error: (falha: HttpErrorResponse) => {
        this.enviando.set(false);
        this.erro.set(falha.error?.mensagem ?? 'Não consegui enviar.');
      },
    });
  }

  textoStatus(c: Contestacao): string {
    return c.status === 'ABERTA' ? 'contestada · aguardando' : c.status === 'ACEITA' ? 'contestação aceita' : 'contestação recusada';
  }

  private mostrar(texto: string): void {
    this.mensagem.set(texto);
    setTimeout(() => this.mensagem() === texto && this.mensagem.set(null), 5000);
  }
}
