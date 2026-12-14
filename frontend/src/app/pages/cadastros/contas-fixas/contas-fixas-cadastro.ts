/*
 * CADASTRO DE CONTAS FIXAS: o que vence todo mês (luz, água, internet, financiamento...).
 *
 *   - Grupo: junta as contas de uma casa ("Nossa casa", "Casa dos pais").
 *   - Valor esperado: deixe vazio para conta de valor variável (Copel, água).
 *   - Chave de pagamento: um pedaço do texto do pagamento no extrato (ex.: SANEPAR).
 *     É com ela que o app acha o pagamento sozinho depois do sync.
 *   - Quem paga: uma pessoa OU uma divisão salva (ex.: "Pais 50/50").
 *
 * Embaixo, "Quem vê cada grupo": os membros que podem ver as contas de um grupo
 * na área deles (ex.: a Gabi vê "Nossa casa", mesmo sendo você quem paga).
 */
import { Component, computed, inject, signal } from '@angular/core';
import { CurrencyPipe } from '@angular/common';
import { FormsModule } from '@angular/forms';
import { HttpErrorResponse } from '@angular/common/http';

import { CartaoService } from '../../../servicos/cartao.service';
import { ContaFixaService } from '../../../servicos/conta-fixa.service';
import { DivisaoSalvaService } from '../../../servicos/divisao-salva.service';
import { PessoaService } from '../../../servicos/pessoa.service';
import { competenciaAtual } from '../../../shared/competencia';
import { Conta, ContaFixa, DivisaoSalva, GrupoVisivel, PedidoContaFixa, Pessoa } from '../../../shared/modelos';

function vazio(): PedidoContaFixa {
  return {
    nome: '',
    grupo: null,
    contaId: null,
    diaVencimento: 10,
    valorEsperado: null,
    pessoaId: null,
    divisaoSalvaId: null,
    chavePagamento: null,
    categoria: null,
    inicio: competenciaAtual(),
    fim: null,
  };
}

@Component({
  selector: 'app-contas-fixas-cadastro',
  imports: [FormsModule, CurrencyPipe],
  templateUrl: './contas-fixas-cadastro.html',
})
export class ContasFixasCadastro {
  private readonly contaFixaService = inject(ContaFixaService);
  private readonly pessoaService = inject(PessoaService);
  private readonly divisaoSalvaService = inject(DivisaoSalvaService);
  private readonly cartaoService = inject(CartaoService);

  readonly contasFixas = signal<ContaFixa[]>([]);
  readonly grupos = signal<GrupoVisivel[]>([]);
  readonly pessoas = signal<Pessoa[]>([]);
  readonly divisoes = signal<DivisaoSalva[]>([]);
  readonly contasBancarias = signal<Conta[]>([]);
  readonly mostrarInativas = signal(false);
  readonly erro = signal<string | null>(null);
  readonly mensagem = signal<string | null>(null);
  readonly salvando = signal(false);

  readonly editandoId = signal<number | null>(null);
  form: PedidoContaFixa = vazio();

  /** Os membros que podem receber visibilidade (todo mundo menos o titular) */
  readonly membros = computed(() => this.pessoas().filter((p) => !p.titular));

  /** Os nomes de grupo já usados (sugestões no campo Grupo) */
  readonly nomesDeGrupo = computed(() => [
    ...new Set(this.contasFixas().map((c) => c.grupo).filter((g): g is string => !!g)),
  ]);

  constructor() {
    this.pessoaService.listar().subscribe({ next: (l) => this.pessoas.set(l) });
    this.divisaoSalvaService.listar().subscribe({ next: (l) => this.divisoes.set(l.filter((d) => d.ativa)) });
    this.cartaoService.listarContas().subscribe({ next: (l) => this.contasBancarias.set(l.filter((c) => c.ativa)) });
    this.carregar();
  }

  carregar(): void {
    this.contaFixaService.listar(this.mostrarInativas()).subscribe({
      next: (lista) => this.contasFixas.set(lista),
      error: () => this.erro.set('Não consegui carregar as contas fixas.'),
    });
    this.contaFixaService.grupos().subscribe({ next: (l) => this.grupos.set(l) });
  }

  alternarInativas(): void {
    this.mostrarInativas.update((v) => !v);
    this.carregar();
  }

  nova(): void {
    this.form = vazio();
    this.editandoId.set(0);
    this.erro.set(null);
  }

  editar(c: ContaFixa): void {
    this.form = {
      nome: c.nome,
      grupo: c.grupo,
      contaId: c.contaId,
      diaVencimento: c.diaVencimento,
      valorEsperado: c.valorEsperado,
      pessoaId: c.pessoaId,
      divisaoSalvaId: c.divisaoSalvaId,
      chavePagamento: c.chavePagamento,
      categoria: c.categoria,
      inicio: c.inicio,
      fim: c.fim,
    };
    this.editandoId.set(c.id);
    this.erro.set(null);
    window.scrollTo({ top: 0, behavior: 'smooth' });
  }

  cancelar(): void {
    this.editandoId.set(null);
  }

  salvar(): void {
    const f = this.form;
    if (!f.nome.trim() || !f.inicio) {
      this.erro.set('Nome e início são obrigatórios.');
      return;
    }
    if (f.pessoaId && f.divisaoSalvaId) {
      this.erro.set('Escolha quem paga OU uma divisão, não os dois.');
      return;
    }
    // Texto vazio vira null (o backend entende null como "sem valor")
    const limpo = (t: string | null) => t?.trim() || null;
    const pedido: PedidoContaFixa = {
      ...f,
      nome: f.nome.trim(),
      grupo: limpo(f.grupo),
      chavePagamento: limpo(f.chavePagamento),
      categoria: limpo(f.categoria),
      valorEsperado: f.valorEsperado || null,
      fim: f.fim || null,
    };
    const id = this.editandoId();
    const chamada = id ? this.contaFixaService.atualizar(id, pedido) : this.contaFixaService.criar(pedido);
    this.salvando.set(true);
    chamada.subscribe({
      next: (c) => {
        this.salvando.set(false);
        this.editandoId.set(null);
        this.mostrar(`${c.nome} salva.`);
        this.carregar();
      },
      error: (falha: HttpErrorResponse) => this.falhou(falha),
    });
  }

  desativar(c: ContaFixa): void {
    if (!confirm(`Desativar ${c.nome}? Ela para de entrar nos próximos meses.`)) return;
    this.contaFixaService.desativar(c.id).subscribe({
      next: () => {
        this.mostrar(`${c.nome} desativada.`);
        this.carregar();
      },
      error: (falha: HttpErrorResponse) => this.falhou(falha),
    });
  }

  // ======================================================= visibilidade dos grupos

  podeVer(g: GrupoVisivel, pessoaId: number): boolean {
    return g.podemVer.some((p) => p.pessoaId === pessoaId);
  }

  alternarVisibilidade(g: GrupoVisivel, pessoaId: number): void {
    const atuais = g.podemVer.map((p) => p.pessoaId);
    const novos = atuais.includes(pessoaId) ? atuais.filter((id) => id !== pessoaId) : [...atuais, pessoaId];
    this.contaFixaService.definirVisibilidade(g.grupo, novos).subscribe({
      next: (atualizado) => {
        this.grupos.update((lista) => lista.map((x) => (x.grupo === atualizado.grupo ? atualizado : x)));
        this.mostrar(`Visibilidade de "${g.grupo}" atualizada.`);
      },
      error: (falha: HttpErrorResponse) => this.falhou(falha),
    });
  }

  // ======================================================= apoio

  quemPaga(c: ContaFixa): string {
    return c.divisaoSalva ?? c.pessoa ?? '—';
  }

  private falhou(falha: HttpErrorResponse): void {
    this.salvando.set(false);
    this.erro.set(falha.error?.mensagem ?? 'Não consegui salvar.');
  }

  private mostrar(texto: string): void {
    this.mensagem.set(texto);
    setTimeout(() => this.mensagem() === texto && this.mensagem.set(null), 4000);
  }
}
