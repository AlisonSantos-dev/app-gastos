/*
 * CAIXA DE ENTRADA: as compras que precisam da sua revisão.
 *
 * Uma compra está aqui quando ainda não foi revisada e:
 *   - está SEM DONO (ex.: cartão compartilhado), ou
 *   - está SEM NOME (nenhuma regra reconheceu a descrição do banco).
 *
 * Ações:
 *   - Escolher o dono: a compra sai da caixa (e vale para todas as parcelas).
 *   - Confirmar: "está certo assim" (só funciona se já tiver dono).
 *   - Confirmar várias de uma vez (as marcadas).
 *   - Confirmar tudo até uma data (limpeza do histórico antigo).
 */
import { Component, computed, inject, signal } from '@angular/core';
import { CurrencyPipe, DatePipe } from '@angular/common';
import { FormsModule } from '@angular/forms';

import { AuthService } from '../../core/auth/auth.service';
import { CaixaService } from '../../servicos/caixa.service';
import { PessoaService } from '../../servicos/pessoa.service';
import { TransacaoService } from '../../servicos/transacao.service';
import { ChipPessoa } from '../../shared/componentes/chip-pessoa/chip-pessoa';
import { AvisoAlteracao, EditorTransacao } from '../transacoes/editor-transacao/editor-transacao';
import {
  ItemCaixa,
  MotivoPendencia,
  Pessoa,
  ResultadoConfirmacao,
  ResumoCaixa,
  Transacao,
} from '../../shared/modelos';

/** Os filtros (abas) do topo */
interface Filtro {
  motivo: MotivoPendencia | null;
  rotulo: string;
}

const TAMANHO_PAGINA = 50;

@Component({
  selector: 'app-caixa-page',
  imports: [CurrencyPipe, DatePipe, FormsModule, ChipPessoa, EditorTransacao],
  templateUrl: './caixa-page.html',
  styleUrl: './caixa-page.scss',
  // A tecla Esc fecha o editor (em qualquer lugar da página)
  host: { '(document:keydown.escape)': 'fecharEditor()' },
})
export class CaixaPage {
  private readonly auth = inject(AuthService);
  private readonly caixaService = inject(CaixaService);

  /** Sem CAIXA_EDITAR a caixa é só consulta: some o que confirma, escolhe dono ou edita */
  readonly podeEditar = computed(() => this.auth.pode('CAIXA_EDITAR'));
  /** Sem DADOS_FAMILIA_VER, a Caixa mostra só as compras da própria pessoa (e some o "confirmar tudo até a data") */
  readonly veFamilia = this.auth.veFamilia;
  private readonly pessoaService = inject(PessoaService);
  private readonly transacaoService = inject(TransacaoService);

  readonly filtros: Filtro[] = [
    { motivo: null, rotulo: 'Todas' },
    { motivo: 'SEM_DONO', rotulo: 'Sem dono' },
    { motivo: 'SEM_LEGENDA', rotulo: 'Sem nome' },
    { motivo: 'REVISAO_MANUAL', rotulo: 'Revisar de novo' },
  ];

  // ---------- estado da tela ----------
  readonly motivo = signal<MotivoPendencia | null>(null);
  readonly itens = signal<ItemCaixa[]>([]);
  readonly totalElementos = signal(0);
  readonly pagina = signal(0);
  readonly resumo = signal<ResumoCaixa | null>(null);
  readonly pessoas = signal<Pessoa[]>([]);
  readonly carregando = signal(false);
  readonly erro = signal<string | null>(null);

  /** As compras marcadas na caixinha de seleção (pelos ids) */
  readonly selecionados = signal<Set<number>>(new Set());
  /** As compras com uma ação em andamento (para desabilitar os botões delas) */
  readonly ocupados = signal<Set<number>>(new Set());
  /** A mensagem verde (ou amarela) que aparece depois de uma ação */
  readonly mensagem = signal<{ texto: string; tipo: 'ok' | 'aviso' } | null>(null);

  /**
   * O EDITOR NA PRÓPRIA CAIXA (Etapa 37): o mesmo da tela "Cartão de
   * crédito" (nome, categoria, dono, divisão e regra), aberto numa gaveta
   * do lado direito (no celular, a tela inteira). Assim dá para dar o nome
   * de verdade ("Vestido") e criar a regra sem sair da conciliação.
   */
  readonly editando = signal<Transacao | null>(null);
  /** A compra que está abrindo no editor (para o botão mostrar "Abrindo...") */
  readonly abrindo = signal<number | null>(null);

  /** Data do "confirmar tudo até", no formato do <input type="date">: "2026-10-31" */
  dataLimite = '';

  // ---------- valores calculados ----------
  readonly temMais = computed(() => this.itens().length < this.totalElementos());
  readonly todosMarcados = computed(
    () => this.itens().length > 0 && this.itens().every((i) => this.selecionados().has(i.id)),
  );

  constructor() {
    this.pessoaService.listar().subscribe({ next: (lista) => this.pessoas.set(lista) });
    this.recarregar();
  }

  // ======================================================= carregar

  /** Recarrega do zero (depois de uma ação ou ao trocar de filtro) */
  recarregar(): void {
    // Mantém na tela a mesma quantidade que já estava carregada (até 200)
    const quantidade = Math.min(Math.max(this.itens().length, TAMANHO_PAGINA), 200);
    this.carregando.set(true);
    this.erro.set(null);

    this.caixaService.listar(this.motivo(), 0, quantidade).subscribe({
      next: (pagina) => {
        this.itens.set(pagina.conteudo);
        this.totalElementos.set(pagina.totalElementos);
        this.pagina.set(Math.ceil(pagina.conteudo.length / TAMANHO_PAGINA) - 1);
        this.carregando.set(false);
        this.limparSelecao();
      },
      error: () => {
        this.carregando.set(false);
        this.erro.set('Não consegui carregar a caixa.');
      },
    });

    this.caixaService.resumo().subscribe({ next: (r) => this.resumo.set(r) });
  }

  /** Busca a próxima página e junta no fim da lista */
  carregarMais(): void {
    const proxima = this.pagina() + 1;
    this.carregando.set(true);
    this.caixaService.listar(this.motivo(), proxima, TAMANHO_PAGINA).subscribe({
      next: (pagina) => {
        // update(): calcula o novo valor a partir do atual (aqui: lista antiga + nova)
        this.itens.update((atuais) => [...atuais, ...pagina.conteudo]);
        this.pagina.set(proxima);
        this.carregando.set(false);
      },
      error: () => this.carregando.set(false),
    });
  }

  trocarFiltro(motivo: MotivoPendencia | null): void {
    this.motivo.set(motivo);
    this.itens.set([]);
    this.recarregar();
  }

  /** O número que aparece em cada aba */
  contagem(motivo: MotivoPendencia | null): number | null {
    const r = this.resumo();
    if (!r) return null;
    if (motivo === 'SEM_DONO') return r.semDono;
    if (motivo === 'SEM_LEGENDA') return r.semLegenda;
    if (motivo === 'REVISAO_MANUAL') return r.revisaoManual;
    return r.total;
  }

  /** O texto da etiqueta de cada motivo, no card */
  rotuloMotivo(motivo: MotivoPendencia): string {
    if (motivo === 'SEM_DONO') return 'sem dono';
    if (motivo === 'SEM_LEGENDA') return 'sem nome';
    return 'revisar de novo';
  }

  // ======================================================= ações

  /** Escolher o dono (vale para todas as parcelas da compra) */
  definirDono(item: ItemCaixa, pessoaId: number | string): void {
    const id = Number(pessoaId);
    if (!id) return;
    this.executar([item.id], this.caixaService.definirDono(item.id, id), 'Dono definido');
  }

  /** Confirmar uma compra como está */
  confirmar(item: ItemCaixa): void {
    this.executar([item.id], this.caixaService.confirmar([item.id]), 'Confirmada');
  }

  /** Confirmar todas as marcadas */
  confirmarSelecionados(): void {
    const ids = [...this.selecionados()];
    if (ids.length === 0) return;
    this.executar(ids, this.caixaService.confirmar(ids), 'Confirmadas');
  }

  /** Confirmar tudo até a data escolhida (pede confirmação antes) */
  confirmarAte(): void {
    if (!this.dataLimite) return;
    const [ano, mes, dia] = this.dataLimite.split('-');
    const ok = confirm(`Confirmar TODAS as compras da caixa até ${dia}/${mes}/${ano}? Isso não pode ser desfeito.`);
    if (!ok) return;
    this.executar([], this.caixaService.confirmarAte(this.dataLimite), 'Confirmadas');
  }

  /**
   * O "molde" de toda ação: marca as compras como ocupadas, chama a API,
   * mostra a mensagem e recarrega a lista.
   */
  private executar(ids: number[], chamada: ReturnType<CaixaService['confirmar']>, verbo: string): void {
    this.alterarOcupados(ids, true);
    chamada.subscribe({
      next: (resultado: ResultadoConfirmacao) => {
        this.alterarOcupados(ids, false);
        this.mostrarResultado(resultado, verbo);
        this.recarregar();
      },
      error: (falha) => {
        this.alterarOcupados(ids, false);
        this.mostrar(falha?.error?.mensagem ?? 'Não consegui concluir a ação. Tente de novo.', 'aviso');
      },
    });
  }

  private mostrarResultado(resultado: ResultadoConfirmacao, verbo: string): void {
    const n = resultado.confirmadas;
    let texto = `${verbo}: ${n} ${n === 1 ? 'lançamento' : 'lançamentos'}`;
    if (n > 1) texto += ' (contando as parcelas da mesma compra)';
    if (resultado.avisos.length) {
      texto += '. Atenção: ' + resultado.avisos.join(' ');
    }
    this.mostrar(texto, resultado.avisos.length ? 'aviso' : 'ok');
  }

  private mostrar(texto: string, tipo: 'ok' | 'aviso'): void {
    this.mensagem.set({ texto, tipo });
    // some sozinha depois de 6 segundos
    setTimeout(() => {
      if (this.mensagem()?.texto === texto) this.mensagem.set(null);
    }, 6000);
  }

  // ======================================================= seleção

  alternarSelecao(id: number): void {
    // Set é "imutável" aqui: criamos um novo para o signal perceber a mudança
    this.selecionados.update((atual) => {
      const novo = new Set(atual);
      if (novo.has(id)) {
        novo.delete(id);
      } else {
        novo.add(id);
      }
      return novo;
    });
  }

  alternarTodos(): void {
    this.selecionados.set(this.todosMarcados() ? new Set() : new Set(this.itens().map((i) => i.id)));
  }

  private limparSelecao(): void {
    this.selecionados.set(new Set());
  }

  private alterarOcupados(ids: number[], ocupado: boolean): void {
    this.ocupados.update((atual) => {
      const novo = new Set(atual);
      ids.forEach((id) => (ocupado ? novo.add(id) : novo.delete(id)));
      return novo;
    });
  }

  // ======================================================= apoio para o HTML

  // ---------------------------------------------------------------- o editor

  /** Abre o editor com a compra completa (a lista da caixa traz só o resumo) */
  abrirEditor(item: ItemCaixa): void {
    this.abrindo.set(item.id);
    this.transacaoService.buscar(item.id).subscribe({
      next: (t) => {
        this.abrindo.set(null);
        this.editando.set(t);
      },
      error: () => {
        this.abrindo.set(null);
        this.mostrar('Não consegui abrir a compra. Tente de novo.', 'aviso');
      },
    });
  }

  fecharEditor(): void {
    this.editando.set(null);
  }

  /** O editor criou uma pessoa: entra na nossa lista (seletor de dono e próximos editores) */
  aoCriarPessoa(pessoa: Pessoa): void {
    this.pessoas.update((lista) => [...lista, pessoa].sort((a, b) => a.nome.localeCompare(b.nome)));
  }

  /**
   * O editor salvou alguma coisa: mostra a mensagem e recarrega a caixa
   * (a compra pode ter ganhado nome ou dono e sair dela).
   */
  aoAlterar(aviso: AvisoAlteracao): void {
    this.mostrar(aviso.mensagem, 'ok');
    this.recarregar();

    if (!aviso.resultado) {
      // Regra nova: pode ter mudado várias compras. Fecha e mostra a caixa atualizada.
      this.fecharEditor();
      return;
    }
    // O editor continua aberto, com os dados novos da compra
    const atual = this.editando();
    const nova = aviso.resultado.transacoes.find((t) => t.id === atual?.id);
    if (nova) {
      this.editando.set(nova);
    }
  }

  /** A descrição do banco só aparece se for diferente do nome mostrado */
  mostrarDescricaoBanco(item: ItemCaixa): boolean {
    return item.descricaoBanco.trim().toUpperCase() !== item.descricao.trim().toUpperCase();
  }
}
