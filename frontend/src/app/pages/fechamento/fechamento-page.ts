/*
 * TELA DE FECHAMENTO: a conta de cada pessoa no mês.
 *
 *   - Lista quanto cada um deve; clicando numa pessoa, abre as linhas dela.
 *   - "Copiar para WhatsApp" monta o texto da conta da pessoa e copia.
 *   - Publicar: congela o mês (vira a "foto oficial", e os recebimentos passam a contar).
 *   - Reabrir: desfaz a publicação, se precisar corrigir alguma coisa.
 */
import { Component, computed, effect, inject, signal, untracked } from '@angular/core';
import { CurrencyPipe, DatePipe } from '@angular/common';
import { HttpErrorResponse } from '@angular/common/http';

import { AuthService } from '../../core/auth/auth.service';
import { FechamentoService } from '../../servicos/fechamento.service';
import { SeletorMes } from '../../shared/componentes/seletor-mes/seletor-mes';
import { competenciaAtual, rotulo } from '../../shared/competencia';
import { Fechamento, ItemFechamento, TotalPessoa } from '../../shared/modelos';

/** Chave de cada linha que pode ser aberta: o id da pessoa, ou "sem-dono" */
type Chave = number | 'sem-dono';

const reais = (v: number) => v.toLocaleString('pt-BR', { style: 'currency', currency: 'BRL' });

@Component({
  selector: 'app-fechamento-page',
  imports: [CurrencyPipe, DatePipe, SeletorMes],
  templateUrl: './fechamento-page.html',
  styleUrl: './fechamento-page.scss',
})
export class FechamentoPage {
  protected readonly auth = inject(AuthService);
  private readonly fechamentoService = inject(FechamentoService);

  readonly competencia = signal(competenciaAtual());
  readonly fechamento = signal<Fechamento | null>(null);
  readonly carregando = signal(false);
  readonly erro = signal<string | null>(null);
  readonly mensagem = signal<string | null>(null);
  readonly processando = signal(false);
  /** Quando a publicação é recusada por pendências, mostramos o botão "publicar mesmo assim" */
  readonly pendencias = signal<string | null>(null);

  /** Qual pessoa está aberta e as linhas já carregadas de cada uma */
  readonly aberta = signal<Chave | null>(null);
  readonly itens = signal<Map<Chave, ItemFechamento[]>>(new Map());

  readonly publicado = computed(() => this.fechamento()?.status === 'PUBLICADO');
  readonly pessoas = computed(() =>
    [...(this.fechamento()?.pessoas ?? [])].filter((p) => p.total !== 0).sort((a, b) => b.total - a.total),
  );

  constructor() {
    /*
     * Sempre que o mês muda (pelo seletor), carrega de novo.
     * untracked(): "chame isto, mas não fique de olho nos signals que ele usa".
     * Assim, o effect só reage à competência, e não a tudo o que carregar() mexe.
     */
    effect(() => {
      const competencia = this.competencia();
      untracked(() => this.carregar(competencia));
    });
  }

  carregar(competencia: string): void {
    this.carregando.set(true);
    this.erro.set(null);
    this.pendencias.set(null);
    this.aberta.set(null);
    this.itens.set(new Map());

    this.fechamentoService.consultar(competencia).subscribe({
      next: (f) => {
        this.fechamento.set(f);
        this.carregando.set(false);
      },
      error: () => {
        this.fechamento.set(null);
        this.carregando.set(false);
        this.erro.set('Não consegui carregar o fechamento deste mês.');
      },
    });
  }

  // ======================================================= abrir as linhas de uma pessoa

  alternar(chave: Chave): void {
    if (this.aberta() === chave) {
      this.aberta.set(null);
      return;
    }
    this.aberta.set(chave);
    if (!this.itens().has(chave)) {
      this.buscarItens(chave).subscribe({
        next: (lista) => this.itens.update((mapa) => new Map(mapa).set(chave, lista)),
      });
    }
  }

  private buscarItens(chave: Chave) {
    return chave === 'sem-dono'
      ? this.fechamentoService.itens(this.competencia(), null, true)
      : this.fechamentoService.itens(this.competencia(), chave);
  }

  // ======================================================= WhatsApp

  /** Monta o texto da conta da pessoa e copia para a área de transferência */
  copiar(p: TotalPessoa): void {
    if (p.pessoaId === null) return;
    const chave = p.pessoaId;
    const jaTem = this.itens().get(chave);
    if (jaTem) {
      this.copiarTexto(this.montarTexto(p, jaTem));
      return;
    }
    this.buscarItens(chave).subscribe({
      next: (lista) => {
        this.itens.update((mapa) => new Map(mapa).set(chave, lista));
        this.copiarTexto(this.montarTexto(p, lista));
      },
    });
  }

  private montarTexto(p: TotalPessoa, lista: ItemFechamento[]): string {
    const gastos = lista.filter((i) => i.origem !== 'CONTA_FIXA');
    const fixas = lista.filter((i) => i.origem === 'CONTA_FIXA');
    const soma = (l: ItemFechamento[]) => l.reduce((s, i) => s + i.valor, 0);
    const linha = (i: ItemFechamento) =>
      `- ${i.descricao}${i.detalhe ? ` (${i.detalhe})` : ''}: ${reais(i.valor)}`;

    const partes: string[] = [`CONTAS ${p.pessoa.toUpperCase()} · ${rotulo(this.competencia())}`, ''];
    let n = 1;
    if (fixas.length) {
      partes.push(`${n++}) Contas da casa`, ...fixas.map(linha), `Subtotal: ${reais(soma(fixas))}`, '');
    }
    if (gastos.length) {
      partes.push(`${n++}) Cartão de crédito`, ...gastos.map(linha), `Subtotal: ${reais(soma(gastos))}`, '');
    }
    partes.push(`TOTAL FINAL: ${reais(p.total)}`);
    return partes.join('\n');
  }

  private copiarTexto(texto: string): void {
    // navigator.clipboard = a área de transferência do navegador (o Ctrl+C)
    navigator.clipboard.writeText(texto).then(
      () => this.mostrar('Texto copiado! É só colar no WhatsApp.'),
      () => this.mostrar('O navegador não deixou copiar. Tente de novo.'),
    );
  }

  // ======================================================= publicar e reabrir

  publicar(forcar = false): void {
    this.processando.set(true);
    this.pendencias.set(null);
    this.fechamentoService.publicar(this.competencia(), forcar).subscribe({
      next: (f) => {
        this.processando.set(false);
        this.fechamento.set(f);
        this.mostrar('Mês publicado! Agora os recebimentos deste mês contam.');
      },
      error: (falha: HttpErrorResponse) => {
        this.processando.set(false);
        const texto: string = falha.error?.mensagem ?? 'Não consegui publicar.';
        // Recusado por pendências: oferece o "publicar mesmo assim"
        if (texto.includes('pendências')) {
          this.pendencias.set(texto.replace(/\. Resolva ou publique com forcar=true\.?$/, '.'));
        } else {
          this.erro.set(texto);
        }
      },
    });
  }

  reabrir(): void {
    const ok = confirm('Reabrir o mês? Ele volta a ser prévia e os valores podem mudar até você publicar de novo.');
    if (!ok) return;
    this.processando.set(true);
    this.fechamentoService.reabrir(this.competencia()).subscribe({
      next: () => {
        this.processando.set(false);
        this.mostrar('Mês reaberto.');
        this.carregar(this.competencia());
      },
      error: (falha: HttpErrorResponse) => {
        this.processando.set(false);
        this.erro.set(falha.error?.mensagem ?? 'Não consegui reabrir.');
      },
    });
  }

  private mostrar(texto: string): void {
    this.mensagem.set(texto);
    setTimeout(() => {
      if (this.mensagem() === texto) this.mensagem.set(null);
    }, 5000);
  }

  // ======================================================= apoio para o HTML

  /** A linha pequena embaixo de cada item: "conta fixa · metade", "cartão 3145 · 3/12"... */
  subtitulo(i: ItemFechamento): string {
    const origem = i.origem === 'CONTA_FIXA' ? 'conta fixa' : i.origem === 'CONTA_CORRENTE' ? 'conta corrente' : '';
    return [origem, i.detalhe].filter((parte) => !!parte).join(' · ');
  }
}
