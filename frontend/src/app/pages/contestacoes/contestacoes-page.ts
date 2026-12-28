/*
 * CONTESTAÇÕES (administrador): quando alguém da família diz "essa compra não é minha".
 *
 *   - Abertas: aceitar ("não era dela mesmo") ou recusar ("era dela sim"), com uma resposta.
 *   - Aceitas / Recusadas: o histórico.
 *
 * ACEITAR não muda o mês publicado sozinho. Depois de aceitar:
 *   1. Em Transações, corrija o dono da compra.
 *   2. No Fechamento, reabra o mês e publique de novo.
 */
import { Component, effect, inject, signal, untracked } from '@angular/core';
import { CurrencyPipe, DatePipe } from '@angular/common';
import { FormsModule } from '@angular/forms';
import { HttpErrorResponse } from '@angular/common/http';
import { RouterLink } from '@angular/router';

import { AuthService } from '../../core/auth/auth.service';
import { ContestacaoService } from '../../servicos/contestacao.service';
import { rotulo } from '../../shared/competencia';
import { Contestacao, StatusContestacao } from '../../shared/modelos';

@Component({
  selector: 'app-contestacoes-page',
  imports: [CurrencyPipe, DatePipe, FormsModule, RouterLink],
  templateUrl: './contestacoes-page.html',
  styleUrl: './contestacoes-page.scss',
})
export class ContestacoesPage {
  protected readonly auth = inject(AuthService);
  private readonly contestacaoService = inject(ContestacaoService);

  readonly abas: { status: StatusContestacao; texto: string }[] = [
    { status: 'ABERTA', texto: 'Abertas' },
    { status: 'ACEITA', texto: 'Aceitas' },
    { status: 'RECUSADA', texto: 'Recusadas' },
  ];

  readonly status = signal<StatusContestacao>('ABERTA');
  readonly lista = signal<Contestacao[]>([]);
  readonly erro = signal<string | null>(null);
  readonly mensagem = signal<string | null>(null);
  readonly processando = signal<number | null>(null);

  /** A resposta digitada em cada contestação (pelo id) */
  respostas: Record<number, string> = {};

  readonly rotulo = rotulo;

  constructor() {
    effect(() => {
      const status = this.status();
      untracked(() => this.carregar(status));
    });
  }

  private carregar(status: StatusContestacao): void {
    this.contestacaoService.listar(status).subscribe({
      next: (l) => this.lista.set(l),
      error: () => this.erro.set('Não consegui carregar as contestações.'),
    });
  }

  resolver(c: Contestacao, aceita: boolean): void {
    this.processando.set(c.id);
    this.contestacaoService.resolver(c.id, aceita, this.respostas[c.id]?.trim() || null).subscribe({
      next: () => {
        this.processando.set(null);
        this.mensagem.set(
          aceita
            ? `Aceita. Agora corrija o dono de "${c.descricao}" em Cartão de crédito, reabra ${rotulo(c.competencia)} e publique de novo.`
            : 'Recusada. A pessoa vai ver a sua resposta.',
        );
        this.carregar(this.status());
      },
      error: (falha: HttpErrorResponse) => {
        this.processando.set(null);
        this.erro.set(falha.error?.mensagem ?? 'Não consegui responder.');
      },
    });
  }
}
