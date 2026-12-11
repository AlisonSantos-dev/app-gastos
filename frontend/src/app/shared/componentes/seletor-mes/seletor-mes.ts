/*
 * COMPONENTE REUTILIZÁVEL: o seletor de mês "‹ Dezembro de 2026 ›".
 * Usado no Início, no Fechamento e nos Recebimentos.
 *
 * Novidade: model(). É um input e um output ao mesmo tempo
 * ("ligação nos dois sentidos", como o [(ngModel)]):
 *
 *   <app-seletor-mes [(competencia)]="competencia" />
 *
 *   - o pai entrega o mês atual (o signal competencia do pai),
 *   - quando você clica em ‹ ou ›, o componente muda o valor,
 *     e o signal do PAI muda junto, sozinho.
 */
import { Component, computed, model } from '@angular/core';

import { deslocar, rotulo } from '../../competencia';

@Component({
  selector: 'app-seletor-mes',
  template: `
    <div class="seletor">
      <button type="button" class="botao discreto" (click)="mudar(-1)" aria-label="Mês anterior">‹</button>
      <div class="mes">
        <strong>{{ titulo() }}</strong>
        <small>faturas que vencem neste mês</small>
      </div>
      <button type="button" class="botao discreto" (click)="mudar(1)" aria-label="Próximo mês">›</button>
    </div>
  `,
  styles: `
    .seletor {
      display: inline-flex;
      align-items: center;
      gap: 12px;
    }
    .botao {
      padding: 6px 14px;
      font-size: 18px;
    }
    .mes {
      display: flex;
      flex-direction: column;
      min-width: 170px;
      text-align: center;
    }
    strong {
      font-size: 17px;
    }
    small {
      color: var(--texto-suave);
      font-size: 12px;
    }
  `,
})
export class SeletorMes {
  /** O mês no formato "2026-12", ligado nos dois sentidos com o pai */
  readonly competencia = model.required<string>();

  readonly titulo = computed(() => rotulo(this.competencia()));

  mudar(passo: number): void {
    // .update() num model() avisa o pai automaticamente
    this.competencia.update((atual) => deslocar(atual, passo));
  }
}
