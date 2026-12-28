/*
 * TELA DE RECEBIMENTOS: quem já te pagou e quem ainda deve, mês a mês.
 *
 *   - O "devido" só existe depois que o mês é PUBLICADO no Fechamento.
 *   - Você registra cada pagamento (valor, data, observação).
 *   - Sugestões: Pix recebidos com o nome de alguém (o "nome no extrato"
 *     de cada pessoa). Um clique e vira recebimento.
 */
import { Component, effect, inject, signal, untracked } from '@angular/core';
import { CurrencyPipe, DatePipe } from '@angular/common';
import { FormsModule } from '@angular/forms';
import { HttpErrorResponse } from '@angular/common/http';
import { RouterLink } from '@angular/router';

import { AuthService } from '../../core/auth/auth.service';
import { RecebimentoService } from '../../servicos/recebimento.service';
import { SeletorMes } from '../../shared/componentes/seletor-mes/seletor-mes';
import { competenciaAtual, rotulo } from '../../shared/competencia';
import {
  PainelRecebimentos,
  Recebimento,
  SaldoPessoa,
  SituacaoRecebimento,
  SugestaoRecebimento,
} from '../../shared/modelos';

/** O formulário "registrar pagamento" de uma pessoa */
interface NovoRecebimento {
  valor: number | null;
  data: string;
  observacao: string;
}

const TEXTO_SITUACAO: Record<SituacaoRecebimento, string> = {
  MES_NAO_PUBLICADO: 'mês não publicado',
  SEM_DEBITO: 'nada a pagar',
  PENDENTE: 'pendente',
  PARCIAL: 'pagou parte',
  QUITADO: 'quitado',
};

function hoje(): string {
  const d = new Date();
  return `${d.getFullYear()}-${String(d.getMonth() + 1).padStart(2, '0')}-${String(d.getDate()).padStart(2, '0')}`;
}

@Component({
  selector: 'app-recebimentos-page',
  imports: [CurrencyPipe, DatePipe, FormsModule, RouterLink, SeletorMes],
  templateUrl: './recebimentos-page.html',
  styleUrl: './recebimentos-page.scss',
})
export class RecebimentosPage {
  protected readonly auth = inject(AuthService);
  private readonly recebimentoService = inject(RecebimentoService);

  readonly competencia = signal(competenciaAtual());
  readonly painel = signal<PainelRecebimentos | null>(null);
  readonly sugestoes = signal<SugestaoRecebimento[]>([]);
  readonly carregando = signal(false);
  readonly erro = signal<string | null>(null);
  readonly mensagem = signal<string | null>(null);
  readonly processando = signal(false);

  /** De qual pessoa o formulário "registrar pagamento" está aberto */
  readonly formularioDe = signal<number | null>(null);
  novo: NovoRecebimento = { valor: null, data: hoje(), observacao: '' };

  readonly textoSituacao = TEXTO_SITUACAO;
  readonly rotulo = rotulo; // para usar a função no HTML

  constructor() {
    effect(() => {
      const competencia = this.competencia();
      untracked(() => this.carregar(competencia));
    });
    this.carregarSugestoes();
  }

  carregar(competencia: string): void {
    this.carregando.set(true);
    this.erro.set(null);
    this.formularioDe.set(null);
    this.recebimentoService.painel(competencia).subscribe({
      next: (p) => {
        this.painel.set(p);
        this.carregando.set(false);
      },
      error: () => {
        this.painel.set(null);
        this.carregando.set(false);
        this.erro.set('Não consegui carregar os recebimentos.');
      },
    });
  }

  carregarSugestoes(): void {
    // Os Pix vêm da conta corrente (da família toda): sem DADOS_FAMILIA_VER o backend responde 403
    if (!this.auth.veFamilia()) {
      return;
    }
    this.recebimentoService.sugestoes().subscribe({ next: (lista) => this.sugestoes.set(lista) });
  }

  // ======================================================= registrar

  abrirFormulario(p: SaldoPessoa): void {
    this.formularioDe.set(p.pessoaId);
    // Já vem preenchido com o que falta pagar (se o mês estiver publicado)
    this.novo = { valor: p.saldo && p.saldo > 0 ? p.saldo : null, data: hoje(), observacao: '' };
  }

  registrar(p: SaldoPessoa): void {
    if (!this.novo.valor || this.novo.valor <= 0) {
      this.erro.set('Informe um valor maior que zero.');
      return;
    }
    this.enviar(
      {
        pessoaId: p.pessoaId,
        competencia: this.competencia(),
        valor: this.novo.valor,
        data: this.novo.data || undefined,
        observacao: this.novo.observacao.trim() || undefined,
      },
      `Pagamento de ${p.pessoa} registrado.`,
    );
  }

  /** Transforma uma sugestão (um Pix recebido) em recebimento */
  aceitarSugestao(s: SugestaoRecebimento): void {
    this.enviar(
      { pessoaId: s.pessoaId, competencia: s.competenciaSugerida, transacaoId: s.transacaoId },
      `Pix de ${s.pessoa} registrado em ${rotulo(s.competenciaSugerida)}.`,
    );
  }

  remover(r: Recebimento): void {
    const ok = confirm(`Apagar o recebimento de ${r.pessoa} de ${r.valor.toLocaleString('pt-BR', { style: 'currency', currency: 'BRL' })}?`);
    if (!ok) return;
    this.processando.set(true);
    this.recebimentoService.remover(r.id).subscribe({
      next: () => {
        this.processando.set(false);
        this.mostrar('Recebimento apagado.');
        this.carregar(this.competencia());
        this.carregarSugestoes();
      },
      error: (falha: HttpErrorResponse) => this.falhou(falha),
    });
  }

  private enviar(pedido: Parameters<RecebimentoService['registrar']>[0], texto: string): void {
    this.processando.set(true);
    this.erro.set(null);
    this.recebimentoService.registrar(pedido).subscribe({
      next: () => {
        this.processando.set(false);
        this.formularioDe.set(null);
        this.mostrar(texto);
        this.carregar(this.competencia());
        this.carregarSugestoes();
      },
      error: (falha: HttpErrorResponse) => this.falhou(falha),
    });
  }

  private falhou(falha: HttpErrorResponse): void {
    this.processando.set(false);
    this.erro.set(falha.error?.mensagem ?? 'Não consegui salvar. Tente de novo.');
  }

  private mostrar(texto: string): void {
    this.mensagem.set(texto);
    setTimeout(() => {
      if (this.mensagem() === texto) this.mensagem.set(null);
    }, 5000);
  }
}
