/*
 * COMPONENTE REUTILIZÁVEL: a "etiqueta" de uma pessoa, com a cor dela.
 *
 * Uso em qualquer tela:
 *   <app-chip-pessoa nome="Gabriella" cor="#F472B6" />
 *
 * Aqui o HTML e o estilo ficam DENTRO da classe (template e styles),
 * porque são pequenos. Nas telas maiores, usamos arquivos separados.
 */
import { Component, input } from '@angular/core';

@Component({
  selector: 'app-chip-pessoa',
  template: `
    <span class="chip">
      <span class="bolinha" [style.background]="cor() || 'var(--texto-suave)'"></span>
      {{ nome() }}
    </span>
  `,
  styles: `
    .chip {
      display: inline-flex;
      align-items: center;
      gap: 6px;
      border: 1px solid var(--borda);
      border-radius: 999px;
      padding: 2px 10px;
      font-size: 13px;
      white-space: nowrap;
    }
    .bolinha {
      width: 8px;
      height: 8px;
      border-radius: 50%;
    }
  `,
})
export class ChipPessoa {
  // input.required = o componente PRECISA receber esse valor (senão, erro de compilação)
  readonly nome = input.required<string>();
  readonly cor = input<string | null>(null);
}
