/*
 * CADASTRO DE REGRAS: a "legenda" que dá nome e dono às compras sozinha.
 *
 * Cada regra diz: "quando a compra tiver [chave], chame de [nome], o dono é
 * [pessoa] (ou divida com [divisão salva])". Opcionalmente só num cartão,
 * só num período, e com uma prioridade para desempatar.
 *
 * Toda mudança aqui REAPLICA as regras nas compras existentes.
 * Edições manuais (feitas na tela de Transações) continuam valendo mais.
 */
import { Component, computed, inject, signal } from '@angular/core';
import { FormsModule } from '@angular/forms';
import { HttpErrorResponse } from '@angular/common/http';

import { DivisaoSalvaService } from '../../../servicos/divisao-salva.service';
import { PessoaService } from '../../../servicos/pessoa.service';
import { RegraService } from '../../../servicos/regra.service';
import { DivisaoSalva, PedidoRegra, Pessoa, RegraDetalhe, TipoChave } from '../../../shared/modelos';

/** O formulário: igual ao PedidoRegra, mas com campos "vazios" em vez de ausentes */
interface FormRegra {
  tipoChave: TipoChave;
  valorChave: string;
  cartaoFinal: string;
  descricao: string;
  categoria: string;
  pessoaId: number | null;
  divisaoSalvaId: number | null;
  prioridade: number;
  vigenciaInicio: string;
  vigenciaFim: string;
}

function vazio(): FormRegra {
  return {
    tipoChave: 'DESCRICAO_CONTEM',
    valorChave: '',
    cartaoFinal: '',
    descricao: '',
    categoria: '',
    pessoaId: null,
    divisaoSalvaId: null,
    prioridade: 0,
    vigenciaInicio: '',
    vigenciaFim: '',
  };
}

export const TIPOS_CHAVE: { valor: TipoChave; texto: string }[] = [
  { valor: 'DESCRICAO_CONTEM', texto: 'Descrição contém' },
  { valor: 'DESCRICAO_IGUAL', texto: 'Descrição igual' },
  { valor: 'MERCHANT', texto: 'Estabelecimento (merchant)' },
  { valor: 'CNPJ', texto: 'CNPJ' },
  { valor: 'MCC', texto: 'MCC (tipo de comércio)' },
];

@Component({
  selector: 'app-regras-cadastro',
  imports: [FormsModule],
  templateUrl: './regras-cadastro.html',
})
export class RegrasCadastro {
  private readonly regraService = inject(RegraService);
  private readonly pessoaService = inject(PessoaService);
  private readonly divisaoSalvaService = inject(DivisaoSalvaService);

  readonly tipos = TIPOS_CHAVE;
  readonly regras = signal<RegraDetalhe[]>([]);
  readonly pessoas = signal<Pessoa[]>([]);
  readonly divisoes = signal<DivisaoSalva[]>([]);
  readonly mostrarInativas = signal(false);
  readonly busca = signal('');
  readonly erro = signal<string | null>(null);
  readonly mensagem = signal<string | null>(null);
  readonly salvando = signal(false);

  readonly editandoId = signal<number | null>(null); // null fechado, 0 nova
  form: FormRegra = vazio();

  /** Filtra a lista pelo texto digitado na busca (sem ir na API) */
  readonly filtradas = computed(() => {
    const termo = this.busca().trim().toLowerCase();
    if (!termo) return this.regras();
    return this.regras().filter((r) =>
      [r.valorChave, r.descricao, r.pessoa, r.cartaoFinal].some((campo) => campo?.toLowerCase().includes(termo)),
    );
  });

  constructor() {
    this.pessoaService.listar().subscribe({ next: (lista) => this.pessoas.set(lista) });
    this.divisaoSalvaService.listar().subscribe({ next: (lista) => this.divisoes.set(lista.filter((d) => d.ativa)) });
    this.carregar();
  }

  carregar(): void {
    this.regraService.listar(this.mostrarInativas()).subscribe({
      next: (lista) => this.regras.set(lista),
      error: () => this.erro.set('Não consegui carregar as regras.'),
    });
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

  editar(r: RegraDetalhe): void {
    this.form = {
      tipoChave: r.tipoChave,
      valorChave: r.valorChave,
      cartaoFinal: r.cartaoFinal ?? '',
      descricao: r.descricao ?? '',
      categoria: r.categoria ?? '',
      pessoaId: r.pessoaId,
      divisaoSalvaId: r.divisaoSalvaId,
      prioridade: r.prioridade,
      vigenciaInicio: r.vigenciaInicio ?? '',
      vigenciaFim: r.vigenciaFim ?? '',
    };
    this.editandoId.set(r.id);
    this.erro.set(null);
    window.scrollTo({ top: 0, behavior: 'smooth' });
  }

  cancelar(): void {
    this.editandoId.set(null);
  }

  salvar(): void {
    const f = this.form;
    if (!f.valorChave.trim()) {
      this.erro.set('Informe o valor da chave (o texto, CNPJ ou MCC que a regra procura).');
      return;
    }
    if (!f.descricao.trim() && !f.pessoaId && !f.divisaoSalvaId && !f.categoria.trim()) {
      this.erro.set('A regra precisa fazer alguma coisa: dar nome, categoria, dono ou divisão.');
      return;
    }
    // Campos vazios viram "ausentes" (undefined não vai no JSON)
    const pedido: PedidoRegra = {
      tipoChave: f.tipoChave,
      valorChave: f.valorChave.trim(),
      cartaoFinal: f.cartaoFinal.trim() || undefined,
      descricao: f.descricao.trim() || undefined,
      categoria: f.categoria.trim() || undefined,
      pessoaId: f.pessoaId ?? undefined,
      divisaoSalvaId: f.divisaoSalvaId ?? undefined,
      prioridade: f.prioridade || 0,
      vigenciaInicio: f.vigenciaInicio || undefined,
      vigenciaFim: f.vigenciaFim || undefined,
    };
    const id = this.editandoId();
    const chamada = id ? this.regraService.atualizar(id, pedido) : this.regraService.criar(pedido);
    this.salvando.set(true);
    chamada.subscribe({
      next: (r) => {
        this.salvando.set(false);
        this.editandoId.set(null);
        this.mostrar(`Regra salva. Vale para ${r.usos} ${r.usos === 1 ? 'compra' : 'compras'}.`);
        this.carregar();
      },
      error: (falha: HttpErrorResponse) => this.falhou(falha),
    });
  }

  desativar(r: RegraDetalhe): void {
    if (!confirm(`Desativar a regra "${r.valorChave}"? As compras que ela identificava voltam ao nome e dono automáticos.`)) {
      return;
    }
    this.regraService.desativar(r.id).subscribe({
      next: () => {
        this.mostrar('Regra desativada.');
        this.carregar();
      },
      error: (falha: HttpErrorResponse) => this.falhou(falha),
    });
  }

  reativar(r: RegraDetalhe): void {
    this.regraService.reativar(r.id).subscribe({
      next: (regra) => {
        this.mostrar(`Regra reativada. Vale para ${regra.usos} ${regra.usos === 1 ? 'compra' : 'compras'}.`);
        this.carregar();
      },
      error: (falha: HttpErrorResponse) => this.falhou(falha),
    });
  }

  textoTipo(tipo: TipoChave): string {
    return this.tipos.find((t) => t.valor === tipo)?.texto ?? tipo;
  }

  private falhou(falha: HttpErrorResponse): void {
    this.salvando.set(false);
    this.erro.set(falha.error?.mensagem ?? 'Não consegui salvar.');
  }

  private mostrar(texto: string): void {
    this.mensagem.set(texto);
    setTimeout(() => this.mensagem() === texto && this.mensagem.set(null), 5000);
  }
}
