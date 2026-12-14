/*
 * MEUS MESES (área do membro): a lista dos meses publicados da pessoa logada,
 * com quanto ela devia, quanto pagou e quanto falta.
 *
 * Clicando num mês, abre o detalhe (/meus-meses/2026-12).
 */
import { Component, inject, signal } from '@angular/core';
import { CurrencyPipe } from '@angular/common';
import { RouterLink } from '@angular/router';

import { AreaMembroService } from '../../../servicos/area-membro.service';
import { rotulo } from '../../../shared/competencia';
import { MesDoMembro } from '../../../shared/modelos';
import { TEXTO_SITUACAO, classeSituacao } from '../../../shared/situacao';

@Component({
  selector: 'app-meus-meses-page',
  imports: [CurrencyPipe, RouterLink],
  template: `
    <h1>Meus meses</h1>
    <p class="suave-texto">Os meses que já foram fechados. Clique para ver o detalhe.</p>

    @if (erro()) {
      <p class="aviso-erro">{{ erro() }}</p>
    }

    @if (meses(); as lista) {
      @if (lista.length === 0) {
        <p class="cartao suave-texto">Nenhum mês fechado ainda.</p>
      }
      <ul class="lista-meses">
        @for (m of lista; track m.competencia) {
          <li>
            <!-- [routerLink] com uma lista: ['/meus-meses', '2026-12'] vira /meus-meses/2026-12 -->
            <a class="mes" [routerLink]="['/meus-meses', m.competencia]">
              <span class="nome-mes">
                <strong>{{ rotulo(m.competencia) }}</strong>
                <span [class]="'selo-situacao ' + classeSituacao(m.situacao)">{{ texto[m.situacao] }}</span>
              </span>
              <span class="valores">
                <span><small>devia</small> {{ m.devido | currency: 'BRL' }}</span>
                <span><small>pagou</small> {{ m.recebido | currency: 'BRL' }}</span>
                <span><small>falta</small> <strong>{{ m.saldo | currency: 'BRL' }}</strong></span>
              </span>
              <span class="seta" aria-hidden="true">›</span>
            </a>
          </li>
        }
      </ul>
    } @else if (!erro()) {
      <p class="suave-texto">Carregando...</p>
    }
  `,
  styles: `
    .lista-meses {
      list-style: none;
      margin: 16px 0 0;
      padding: 0;
      display: flex;
      flex-direction: column;
      gap: 8px;
    }
    .mes {
      display: flex;
      flex-wrap: wrap;
      align-items: center;
      gap: 12px;
      background: var(--superficie);
      border: 1px solid var(--borda);
      border-radius: var(--raio);
      color: var(--texto);
      padding: 14px 16px;
      text-decoration: none;
    }
    .mes:hover {
      background: var(--superficie-2);
    }
    .nome-mes {
      display: flex;
      align-items: center;
      gap: 10px;
      min-width: 220px;
    }
    .valores {
      display: flex;
      gap: 18px;
      margin-left: auto;
      font-variant-numeric: tabular-nums;
    }
    small {
      color: var(--texto-suave);
      margin-right: 4px;
    }
    .seta {
      color: var(--texto-suave);
      font-size: 20px;
    }
    @media (max-width: 640px) {
      .valores {
        margin-left: 0;
        width: 100%;
        justify-content: space-between;
      }
      .seta {
        display: none;
      }
    }
  `,
})
export class MeusMesesPage {
  private readonly areaMembro = inject(AreaMembroService);

  readonly meses = signal<MesDoMembro[] | null>(null);
  readonly erro = signal<string | null>(null);

  // funções e constantes usadas no template
  readonly rotulo = rotulo;
  readonly texto = TEXTO_SITUACAO;
  readonly classeSituacao = classeSituacao;

  constructor() {
    this.areaMembro.meses().subscribe({
      next: (lista) => this.meses.set(lista),
      error: () => this.erro.set('Não consegui carregar os seus meses.'),
    });
  }
}
