/*
 * COMPONENTE REUTILIZÁVEL: um cartão com um título e um valor em reais.
 * Usado várias vezes na tela inicial (um por pessoa, o total geral...).
 *
 * Uso:
 *   <app-cartao-resumo titulo="Gabriella" [valor]="1385.33" cor="#F472B6" detalhe="12 itens" />
 *
 * Repare nos colchetes: [valor]="1385.33" passa um NÚMERO (ou uma variável).
 * Sem colchetes, titulo="Gabriella" passa um TEXTO fixo.
 */
import { Component, input } from '@angular/core';
import { CurrencyPipe } from '@angular/common';

@Component({
  selector: 'app-cartao-resumo',
  imports: [CurrencyPipe],
  template: `
    <article class="cartao-resumo" [style.border-left-color]="cor() || 'var(--borda)'">
      <span class="titulo">{{ titulo() }}</span>
      <!-- o pipe currency formata o número: 1385.33 vira R$ 1.385,33 -->
      <strong class="valor">{{ valor() | currency: 'BRL' }}</strong>
      @if (detalhe()) {
        <span class="detalhe">{{ detalhe() }}</span>
      }
    </article>
  `,
  styles: `
    .cartao-resumo {
      display: flex;
      flex-direction: column;
      gap: 4px;
      background: var(--superficie);
      border: 1px solid var(--borda);
      border-left-width: 4px;
      border-radius: var(--raio);
      padding: 14px 16px;
      min-width: 0;
    }
    .titulo {
      color: var(--texto-suave);
      font-size: 13px;
    }
    .valor {
      font-size: 22px;
      font-variant-numeric: tabular-nums;
    }
    .detalhe {
      color: var(--texto-suave);
      font-size: 12px;
    }
  `,
})
export class CartaoResumo {
  readonly titulo = input.required<string>();
  readonly valor = input.required<number>();
  readonly cor = input<string | null>(null);
  readonly detalhe = input<string | null>(null);
}
