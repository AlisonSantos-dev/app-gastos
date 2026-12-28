/*
 * TELA INICIAL: o painel do mês.
 *
 * Cada bloco aparece conforme as PERMISSÕES do perfil (e só chama a API quando o
 * usuário pode: sem a permissão, o backend responderia 403):
 *   - Cadastros (ver/editar): o botão "Sincronizar agora" (busca as compras novas na
 *     Pluggy) e quando foi a última sincronização, com os avisos dos bancos;
 *   - Caixa (ver): quantas compras esperam revisão, com atalho para lá;
 *   - Contestações (ver): quando há contestações abertas;
 *   - Fechamento (ver): quanto cada pessoa deve no mês escolhido, se as faturas
 *     batem com o banco e os alertas do fechamento;
 *   - Meus meses (ver): o último mês fechado da pessoa (quanto falta pagar) e o
 *     atalho para "Meus meses".
 */
import { Component, computed, effect, inject, signal, untracked } from '@angular/core';
import { CurrencyPipe, DatePipe } from '@angular/common';
import { HttpErrorResponse } from '@angular/common/http';
import { RouterLink } from '@angular/router';

import { AuthService } from '../../core/auth/auth.service';
import { AreaMembroService } from '../../servicos/area-membro.service';
import { CaixaService } from '../../servicos/caixa.service';
import { ContestacaoService } from '../../servicos/contestacao.service';
import { FechamentoService } from '../../servicos/fechamento.service';
import { SincronizacaoService } from '../../servicos/sincronizacao.service';
import { CartaoResumo } from '../../shared/componentes/cartao-resumo/cartao-resumo';
import { SeletorMes } from '../../shared/componentes/seletor-mes/seletor-mes';
import { competenciaAtual, rotulo } from '../../shared/competencia';
import { TEXTO_SITUACAO, classeSituacao } from '../../shared/situacao';
import { Fechamento, MesDoMembro, ResumoCaixa, ResumoSync, TotalPessoa, UltimaSync } from '../../shared/modelos';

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
  private readonly sincronizacaoService = inject(SincronizacaoService);
  private readonly contestacaoService = inject(ContestacaoService);
  private readonly areaMembro = inject(AreaMembroService);

  // ---------- o que este perfil pode ver (decide quais blocos e quais chamadas) ----------
  readonly verFechamento = computed(() => this.auth.pode('FECHAMENTO_VER'));
  readonly verCaixa = computed(() => this.auth.pode('CAIXA_VER'));
  readonly verContestacoes = computed(() => this.auth.pode('CONTESTACOES_VER'));
  // Cadastros e sincronização são da família toda: exigem também DADOS_FAMILIA_VER
  readonly verSync = computed(() => this.auth.pode('CADASTROS_VER') && this.auth.veFamilia());
  readonly sincronizarPermitido = computed(() => this.auth.pode('CADASTROS_EDITAR') && this.auth.veFamilia());
  readonly verMeusMeses = computed(() => this.auth.pode('MEUS_MESES_VER'));
  /** O painel de gestão aparece se houver pelo menos um bloco dele para mostrar */
  readonly verPainel = computed(
    () => this.verFechamento() || this.verCaixa() || this.verContestacoes() || this.verSync(),
  );

  // ---------- estado da tela ----------
  readonly competencia = signal(competenciaAtual());
  readonly fechamento = signal<Fechamento | null>(null);
  readonly caixa = signal<ResumoCaixa | null>(null);
  readonly carregando = signal(false);
  readonly erro = signal<string | null>(null);

  // ---------- contestações abertas (admin) e último mês (membro) ----------
  readonly contestacoesAbertas = signal(0);
  readonly ultimoMes = signal<MesDoMembro | null>(null);
  readonly semMeses = signal(false);
  readonly rotulo = rotulo;
  readonly textoSituacao = TEXTO_SITUACAO;
  readonly classeSituacao = classeSituacao;

  // ---------- sincronização ----------
  readonly sincronizando = signal(false);
  readonly resultadoSync = signal<ResumoSync | null>(null);
  readonly erroSync = signal<string | null>(null);
  readonly ultimaSync = signal<UltimaSync | null>(null);

  /** "hoje às 06:30", "ontem às 18:30" ou "12/12 às 06:30" */
  quando(iso: string | null | undefined): string {
    if (!iso) return '';
    const data = new Date(iso);
    const hora = data.toLocaleTimeString('pt-BR', { hour: '2-digit', minute: '2-digit' });
    const hoje = new Date();
    const ontem = new Date();
    ontem.setDate(hoje.getDate() - 1);
    const amanha = new Date();
    amanha.setDate(hoje.getDate() + 1);
    const mesmoDia = (a: Date, b: Date) => a.toDateString() === b.toDateString();
    if (mesmoDia(data, hoje)) return `hoje às ${hora}`;
    if (mesmoDia(data, ontem)) return `ontem às ${hora}`;
    if (mesmoDia(data, amanha)) return `amanhã às ${hora}`;
    return `${data.toLocaleDateString('pt-BR', { day: '2-digit', month: '2-digit' })} às ${hora}`;
  }

  // ---------- valores calculados ----------
  /** As pessoas com valor no mês, da maior para a menor */
  readonly pessoas = computed<TotalPessoa[]>(() =>
    [...(this.fechamento()?.pessoas ?? [])]
      .filter((p) => p.total !== 0)
      .sort((a, b) => b.total - a.total),
  );

  /** Quantas faturas batem / quantas existem */
  readonly faturasOk = computed(() => {
    // Só as fechadas: a aberta ainda não tem o total do banco para conferir
    const lista = (this.fechamento()?.conferencia ?? []).filter((f) => !f.aberta);
    return { batem: lista.filter((f) => f.bate).length, total: lista.length };
  });

  constructor() {
    // Cada chamada só acontece se o perfil pode (sem permissão o backend responde 403).
    // Quando o mês muda no seletor, o effect carrega de novo.
    effect(() => {
      this.competencia();
      if (this.verFechamento() || this.verCaixa()) {
        untracked(() => this.carregar());
      }
    });

    if (this.verContestacoes()) {
      this.contestacaoService.listar('ABERTA').subscribe({ next: (l) => this.contestacoesAbertas.set(l.length) });
    }
    if (this.verSync()) {
      this.carregarUltimaSync();
    }
    if (this.verMeusMeses()) {
      // O primeiro da lista é o mês mais recente
      this.areaMembro.meses().subscribe({
        next: (lista) => {
          this.ultimoMes.set(lista[0] ?? null);
          this.semMeses.set(lista.length === 0);
        },
      });
    }
  }

  /** Busca o resumo do mês e o resumo da caixa (cada um só se o perfil pode ver) */
  carregar(): void {
    if (this.verFechamento()) {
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
    }

    if (this.verCaixa()) {
      this.caixaService.resumo().subscribe({
        next: (resposta) => this.caixa.set(resposta),
        error: () => this.caixa.set(null),
      });
    }
  }

  /** A última sincronização (manual ou automática) e os avisos dos bancos */
  carregarUltimaSync(): void {
    this.sincronizacaoService.ultima().subscribe({
      next: (r) => this.ultimaSync.set(r),
      error: () => this.ultimaSync.set(null),
    });
  }

  /**
   * "Sincronizar agora": busca as novidades na Pluggy e, no fim,
   * recarrega o painel (os totais e a caixa podem ter mudado).
   */
  sincronizar(): void {
    this.sincronizando.set(true);
    this.resultadoSync.set(null);
    this.erroSync.set(null);
    this.sincronizacaoService.sincronizar().subscribe({
      next: (resumo) => {
        this.sincronizando.set(false);
        this.resultadoSync.set(resumo);
        this.carregar();
        this.carregarUltimaSync();
      },
      error: (falha: HttpErrorResponse) => {
        this.sincronizando.set(false);
        this.erroSync.set(
          falha.status === 409
            ? 'Já tem uma sincronização rodando. Espere um pouco e tente de novo.'
            : (falha.error?.mensagem ?? 'A sincronização falhou. Tente de novo em alguns minutos.'),
        );
      },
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
