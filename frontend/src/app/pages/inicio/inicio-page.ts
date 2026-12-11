/*
 * TELA INICIAL: o painel do mês.
 *
 * Para o ADMIN, mostra:
 *   - quantas compras estão esperando na caixa (com atalho para lá),
 *   - quanto cada pessoa deve no mês escolhido,
 *   - se as faturas batem com o banco,
 *   - os alertas do fechamento.
 *
 * Para o MEMBRO, por enquanto, só a saudação (a área dele chega na Etapa 27).
 */
import { Component, computed, effect, inject, signal, untracked } from '@angular/core';
import { CurrencyPipe, DatePipe } from '@angular/common';
import { RouterLink } from '@angular/router';

import { AuthService } from '../../core/auth/auth.service';
import { CaixaService } from '../../servicos/caixa.service';
import { FechamentoService } from '../../servicos/fechamento.service';
import { CartaoResumo } from '../../shared/componentes/cartao-resumo/cartao-resumo';
import { SeletorMes } from '../../shared/componentes/seletor-mes/seletor-mes';
import { competenciaAtual } from '../../shared/competencia';
import { Fechamento, ResumoCaixa, TotalPessoa } from '../../shared/modelos';

@Component({
  selector: 'app-inicio-page',
  imports: [CartaoResumo, CurrencyPipe, DatePipe, RouterLink, SeletorMes],
  templateUrl: './inicio-page.html',
  styleUrl: './inicio-page.scss',
})
export class InicioPage {
  protected readonly auth = inject(AuthService);
  private readonly fechamentoService = inject(FechamentoService);
  private readonly caixaService = inject(CaixaService);

  // ---------- estado da tela ----------
  readonly competencia = signal(competenciaAtual());
  readonly fechamento = signal<Fechamento | null>(null);
  readonly caixa = signal<ResumoCaixa | null>(null);
  readonly carregando = signal(false);
  readonly erro = signal<string | null>(null);

  // ---------- valores calculados ----------
  /** As pessoas com valor no mês, da maior para a menor */
  readonly pessoas = computed<TotalPessoa[]>(() =>
    [...(this.fechamento()?.pessoas ?? [])]
      .filter((p) => p.total !== 0)
      .sort((a, b) => b.total - a.total),
  );

  /** Quantas faturas batem / quantas existem */
  readonly faturasOk = computed(() => {
    const lista = this.fechamento()?.conferencia ?? [];
    return { batem: lista.filter((f) => f.bate).length, total: lista.length };
  });

  constructor() {
    // O painel só existe para o ADMIN: membro não chama essas APIs (daria 403).
    // Quando o mês muda no seletor, o effect carrega de novo.
    effect(() => {
      this.competencia();
      if (this.auth.ehAdmin()) {
        untracked(() => this.carregar());
      }
    });
  }

  /** Busca o resumo do mês e o resumo da caixa */
  carregar(): void {
    this.carregando.set(true);
    this.erro.set(null);

    this.fechamentoService.consultar(this.competencia()).subscribe({
      next: (resposta) => {
        this.fechamento.set(resposta);
        this.carregando.set(false);
      },
      error: () => {
        this.fechamento.set(null);
        this.carregando.set(false);
        this.erro.set('Não consegui carregar o resumo deste mês.');
      },
    });

    this.caixaService.resumo().subscribe({
      next: (resposta) => this.caixa.set(resposta),
      error: () => this.caixa.set(null),
    });
  }

  /** Texto do detalhe de cada pessoa: "Cartões R$ x · Fixas R$ y" */
  detalhe(p: TotalPessoa): string {
    const partes: string[] = [];
    const reais = (v: number) => v.toLocaleString('pt-BR', { style: 'currency', currency: 'BRL' });
    if (p.cartoes) partes.push(`Cartões ${reais(p.cartoes)}`);
    if (p.contaCorrente) partes.push(`Conta ${reais(p.contaCorrente)}`);
    if (p.contasFixas) partes.push(`Fixas ${reais(p.contasFixas)}`);
    return partes.join(' · ');
  }
}
