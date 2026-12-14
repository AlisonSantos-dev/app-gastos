/*
 * TELA "CONTA CORRENTE": o extrato, como no app do banco.
 *
 * Só para CONSULTA: os Pix que você fez e recebeu, os boletos, as
 * transferências. Nada daqui entra no Fechamento (o mês é o cartão de
 * crédito + as contas fixas), e nada daqui vai para a Caixa.
 *
 * A conta corrente continua ajudando por trás: é nela que o app acha o
 * pagamento das contas fixas e sugere os Pix recebidos em Recebimentos.
 */
import { Component, computed, inject, signal } from '@angular/core';
import { CurrencyPipe, DatePipe } from '@angular/common';
import { FormsModule } from '@angular/forms';

import { TransacaoService } from '../../servicos/transacao.service';
import { FiltroTransacoes, Transacao } from '../../shared/modelos';

const TAMANHO_PAGINA = 100;

/** "2026-12-01" e "2026-12-31": o mês de hoje */
function mesAtual(): { de: string; ate: string } {
  const hoje = new Date();
  const doisDigitos = (n: number) => String(n).padStart(2, '0');
  const ano = hoje.getFullYear();
  const mes = hoje.getMonth() + 1;
  const ultimoDia = new Date(ano, mes, 0).getDate();
  return { de: `${ano}-${doisDigitos(mes)}-01`, ate: `${ano}-${doisDigitos(mes)}-${doisDigitos(ultimoDia)}` };
}

@Component({
  selector: 'app-conta-corrente-page',
  imports: [FormsModule, CurrencyPipe, DatePipe],
  styleUrl: '../transacoes/transacoes-page.scss',
  template: `
    <h1>Conta corrente</h1>
    <p class="explicacao suave">
      O extrato das contas correntes, só para consulta: Pix, boletos e transferências.
      Nada daqui entra no <strong>Fechamento</strong> nem na <strong>Caixa</strong>.
    </p>

    <form class="filtros cartao" (ngSubmit)="buscar()">
      <div class="campo texto">
        <label for="texto">Buscar</label>
        <input id="texto" name="texto" [(ngModel)]="filtro.texto" placeholder="ex.: nome de quem recebeu o Pix" />
      </div>
      <div class="campo">
        <label for="de">De</label>
        <input id="de" name="de" type="date" [(ngModel)]="filtro.de" />
      </div>
      <div class="campo">
        <label for="ate">Até</label>
        <input id="ate" name="ate" type="date" [(ngModel)]="filtro.ate" />
      </div>
      <div class="botoes">
        <button type="submit" class="botao primario">Buscar</button>
      </div>
    </form>

    @if (erro()) {
      <p class="aviso-erro">{{ erro() }}</p>
    }

    <div class="resumo-extrato">
      <span>Entradas <strong class="entrada">{{ entradas() | currency: 'BRL' }}</strong></span>
      <span>Saídas <strong class="saida">{{ saidas() | currency: 'BRL' }}</strong></span>
      <small class="suave">{{ itens().length }} de {{ totalElementos() }} lançamentos</small>
    </div>

    <ul class="lista">
      @for (t of itens(); track t.id) {
        <li>
          <div class="linha extrato">
            <span class="data">{{ t.data | date: 'dd/MM/yy' }}</span>
            <span class="o-que">
              <strong>{{ t.descricaoBanco }}</strong>
              <small class="suave">{{ t.conta }}</small>
            </span>
            <strong class="valor" [class.entrada]="t.movimento === 'CREDITO'" [class.saida]="t.movimento === 'DEBITO'">
              {{ t.movimento === 'CREDITO' ? '+' : '−' }} {{ abs(t.valor) | currency: 'BRL' }}
            </strong>
          </div>
        </li>
      }
    </ul>

    @if (!carregando() && itens().length === 0 && !erro()) {
      <p class="cartao suave vazio">Nenhum lançamento nesse período.</p>
    }
    @if (carregando()) {
      <p class="suave centro">Carregando...</p>
    }
    @if (itens().length < totalElementos() && !carregando()) {
      <div class="centro">
        <button type="button" class="botao discreto" (click)="carregarMais()">Carregar mais</button>
      </div>
    }
  `,
})
export class ContaCorrentePage {
  private readonly transacaoService = inject(TransacaoService);

  filtro: FiltroTransacoes = { texto: '', ...mesAtual(), somenteGastos: false, tipoConta: 'CORRENTE' };

  readonly itens = signal<Transacao[]>([]);
  readonly totalElementos = signal(0);
  readonly pagina = signal(0);
  readonly carregando = signal(false);
  readonly erro = signal<string | null>(null);

  /** Os totais do que está na tela */
  readonly entradas = computed(() =>
    this.itens().filter((t) => t.movimento === 'CREDITO').reduce((soma, t) => soma + Math.abs(t.valor), 0),
  );
  readonly saidas = computed(() =>
    this.itens().filter((t) => t.movimento === 'DEBITO').reduce((soma, t) => soma + Math.abs(t.valor), 0),
  );

  readonly abs = Math.abs;

  constructor() {
    this.buscar();
  }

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
        this.erro.set('Não consegui carregar o extrato.');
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
}
