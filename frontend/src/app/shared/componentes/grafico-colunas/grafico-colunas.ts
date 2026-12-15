/*
 * COMPONENTE REUTILIZÁVEL: gráfico de colunas (um valor por mês).
 * Usado no Dashboard: a evolução dos 12 meses e o comprometido.
 *
 *   <app-grafico-colunas [dados]="meses" [destaque]="'2027-01'" [clicavel]="true"
 *                        (escolher)="competencia.set($event)" />
 *
 * Feito só com HTML e CSS (sem biblioteca de gráficos):
 *   - cada coluna é um <button>: dá para passar o mouse, tocar no celular
 *     ou navegar com o Tab, e a "dica" (tooltip) mostra o mês e o valor;
 *   - a altura da barra é uma porcentagem do maior valor (a "escala");
 *   - embaixo, "Ver em tabela" mostra os mesmos números em texto
 *     (para quem não enxerga cores ou prefere ler).
 */
import { Component, computed, input, output, signal } from '@angular/core';
import { CurrencyPipe } from '@angular/common';

/** Um ponto do gráfico */
export interface PontoColuna {
  chave: string;    // ex.: "2027-01" (o que o (escolher) devolve)
  rotulo: string;   // embaixo da coluna: "jan"
  titulo: string;   // na dica e na tabela: "Janeiro de 2027"
  valor: number;
}

const COMPACTO = new Intl.NumberFormat('pt-BR', {
  style: 'currency',
  currency: 'BRL',
  notation: 'compact',
  maximumFractionDigits: 1,
});

@Component({
  selector: 'app-grafico-colunas',
  imports: [CurrencyPipe],
  template: `
    <figure
      class="grafico"
      [class.serie-2]="serie() === 2"
      [class.sem-destaque]="destaque() === null"
      [attr.aria-label]="descricao()"
    >
      <div class="area" (mouseleave)="emFoco.set(null)">
        <!-- A linha de referência do topo (o maior valor da escala) -->
        <div class="grade topo"><span>{{ topoTexto() }}</span></div>
        <div class="grade meio"></div>
        <div class="grade base"></div>

        <div class="colunas">
          @for (p of dados(); track p.chave; let i = $index) {
            <button
              type="button"
              class="coluna"
              [class.destaque]="p.chave === destaque()"
              [class.clicavel]="clicavel()"
              [attr.aria-label]="p.titulo + ': ' + (p.valor | currency: 'BRL')"
              (mouseenter)="emFoco.set(i)"
              (focus)="emFoco.set(i)"
              (blur)="emFoco.set(null)"
              (click)="clicar(p, i)"
            >
              <span class="barra" [style.height.%]="altura(p.valor)"></span>
            </button>
          }
        </div>

        @if (pontoEmFoco(); as p) {
          <div class="dica" role="status" [style.left.%]="posicaoDica()">
            <small>{{ p.titulo }}</small>
            <strong>{{ p.valor | currency: 'BRL' }}</strong>
          </div>
        }
      </div>

      <div class="eixo" aria-hidden="true">
        @for (p of dados(); track p.chave) {
          <span [class.destaque]="p.chave === destaque()">{{ p.rotulo }}</span>
        }
      </div>

      <details class="tabela-dados">
        <summary>Ver em tabela</summary>
        <table class="tabela">
          <thead>
            <tr><th>Mês</th><th class="num">Valor</th></tr>
          </thead>
          <tbody>
            @for (p of dados(); track p.chave) {
              <tr [class.linha-destaque]="p.chave === destaque()">
                <td>{{ p.titulo }}</td>
                <td class="num">{{ p.valor | currency: 'BRL' }}</td>
              </tr>
            }
          </tbody>
        </table>
      </details>
    </figure>
  `,
  styles: `
    .grafico {
      /* As cores das séries (validadas para o fundo escuro do app) */
      --serie: #338ced;
      margin: 0;
    }
    .grafico.serie-2 {
      --serie: #e76624;
    }
    .area {
      position: relative;
      height: 170px;
      margin-top: 22px;
    }
    /* Grade discreta: só o topo, o meio e a base */
    .grade {
      position: absolute;
      left: 0;
      right: 0;
      border-top: 1px dashed var(--borda);
    }
    .grade.topo {
      top: 0;
    }
    .grade.meio {
      top: 50%;
    }
    .grade.base {
      bottom: 0;
      border-top: 1px solid var(--borda);
    }
    .grade span {
      position: absolute;
      top: -18px;
      left: 0;
      font-size: 11px;
      color: var(--texto-suave);
    }
    .colunas {
      position: absolute;
      inset: 0;
      display: flex;
      gap: 2px;
    }
    /* A coluna inteira é a área de toque (bem maior que a barra) */
    .coluna {
      flex: 1;
      display: flex;
      align-items: flex-end;
      justify-content: center;
      background: transparent;
      border: none;
      border-radius: 6px;
      padding: 0;
      cursor: default;
    }
    .coluna.clicavel {
      cursor: pointer;
    }
    .coluna:hover,
    .coluna:focus-visible {
      background: var(--superficie-2);
      outline: none;
    }
    /* A barra: fina, com a ponta arredondada e presa na base */
    .barra {
      display: block;
      width: min(70%, 26px);
      min-height: 2px;
      border-radius: 4px 4px 0 0;
      background: color-mix(in srgb, var(--serie) 45%, var(--superficie));
    }
    /* Sem coluna em destaque, todas ficam na cor cheia */
    .sem-destaque .barra,
    .coluna.destaque .barra,
    .coluna:hover .barra,
    .coluna:focus-visible .barra {
      background: var(--serie);
    }
    .dica {
      position: absolute;
      top: -8px;
      transform: translate(-50%, -100%);
      background: var(--superficie-2);
      border: 1px solid var(--borda);
      border-radius: 8px;
      padding: 6px 10px;
      display: flex;
      flex-direction: column;
      white-space: nowrap;
      pointer-events: none;
      z-index: 2;
      box-shadow: 0 4px 12px rgba(0, 0, 0, 0.4);
    }
    .dica small {
      color: var(--texto-suave);
      font-size: 12px;
    }
    .eixo {
      display: flex;
      gap: 2px;
      margin-top: 6px;
    }
    .eixo span {
      flex: 1;
      text-align: center;
      font-size: 11px;
      color: var(--texto-suave);
    }
    .eixo span.destaque {
      color: var(--texto);
      font-weight: 600;
    }
    .tabela-dados {
      margin-top: 10px;
      font-size: 13px;
    }
    .tabela-dados summary {
      cursor: pointer;
      color: var(--texto-suave);
    }
    .tabela-dados .tabela {
      margin-top: 6px;
    }
    .linha-destaque td {
      font-weight: 600;
    }
  `,
})
export class GraficoColunas {
  readonly dados = input.required<PontoColuna[]>();
  /** A chave da coluna em destaque (ex.: o mês escolhido) */
  readonly destaque = input<string | null>(null);
  /** 1 = azul, 2 = laranja */
  readonly serie = input<1 | 2>(1);
  /** Se true, clicar numa coluna avisa o pai pelo (escolher) */
  readonly clicavel = input(false);
  /** Descrição para leitores de tela */
  readonly descricao = input('');

  readonly escolher = output<string>();

  /** A coluna com o mouse em cima (ou com o foco do teclado) */
  readonly emFoco = signal<number | null>(null);

  readonly pontoEmFoco = computed(() => {
    const i = this.emFoco();
    return i === null ? null : (this.dados()[i] ?? null);
  });

  /** O topo da escala: o maior valor, arredondado para um número "redondo" */
  readonly topo = computed(() => topoRedondo(Math.max(0, ...this.dados().map((p) => p.valor))));

  readonly topoTexto = computed(() => (this.topo() > 0 ? COMPACTO.format(this.topo()) : ''));

  /** A dica fica em cima da coluna, sem sair pelas bordas */
  readonly posicaoDica = computed(() => {
    const i = this.emFoco() ?? 0;
    const n = this.dados().length || 1;
    return Math.min(88, Math.max(12, ((i + 0.5) / n) * 100));
  });

  altura(valor: number): number {
    const topo = this.topo();
    return topo > 0 ? (Math.max(0, valor) / topo) * 100 : 0;
  }

  clicar(p: PontoColuna, i: number): void {
    this.emFoco.set(i);
    if (this.clicavel()) {
      this.escolher.emit(p.chave);
    }
  }
}

/** 3.180 vira 4.000; 870 vira 1.000; 12.400 vira 15.000 */
export function topoRedondo(maximo: number): number {
  if (maximo <= 0) {
    return 0;
  }
  const potencia = Math.pow(10, Math.floor(Math.log10(maximo)));
  const passos = [1, 1.5, 2, 2.5, 3, 4, 5, 6, 8, 10];
  const passo = passos.find((p) => p * potencia >= maximo) ?? 10;
  return passo * potencia;
}
