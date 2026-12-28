/*
 * EDITOR DE TRANSAÇÃO: o painel que abre do lado quando você clica numa compra.
 *
 * É um componente "filho": quem usa ele é a tela de Transações (o "pai").
 * A conversa entre os dois acontece assim:
 *
 *   PAI -> FILHO: input()   o pai entrega a transação e a lista de pessoas
 *   FILHO -> PAI: output()  o filho avisa "alterei", "quero fechar" ou "criei uma pessoa"
 *
 * No HTML do pai fica assim:
 *   <app-editor-transacao [transacao]="t" [pessoas]="pessoas()"
 *                         (alterou)="aoAlterar($event)" (fechar)="fecharEditor()" />
 *
 * O painel tem:
 *   - "Já usados antes": atalhos com nomes que você já deu a esta descrição do banco.
 *   - UM formulário só: nome, categoria, observação e o destino (um dono OU a divisão
 *     entre pessoas: igual, por valor ou por %). Quem grava é o rodapé fixo, com
 *     "Salvar e confirmar" e "Só salvar": uma requisição só, numa transação do banco.
 *   - Regra (recolhida): "sempre que aparecer esta descrição, faça isto". Tem o próprio botão.
 */
import { Component, computed, effect, inject, input, output, signal, untracked } from '@angular/core';
import { CurrencyPipe, DatePipe } from '@angular/common';
import { FormsModule } from '@angular/forms';
import { HttpErrorResponse } from '@angular/common/http';

import { AuthService } from '../../../core/auth/auth.service';
import { DivisaoSalvaService } from '../../../servicos/divisao-salva.service';
import { PessoaService } from '../../../servicos/pessoa.service';
import { RegraService } from '../../../servicos/regra.service';
import { TransacaoService } from '../../../servicos/transacao.service';
import {
  DivisaoSalva,
  EdicaoTransacao,
  ModoDivisao,
  PedidoSalvar,
  Pessoa,
  ResultadoEdicao,
  SugestaoNome,
  Transacao,
} from '../../../shared/modelos';

/** Uma linha da divisão no formulário (uma por pessoa) */
interface LinhaDivisao {
  pessoaId: number;
  nome: string;
  marcada: boolean;
  valor: number | null;
  percentual: number | null;
}

/** O que o filho manda para o pai quando algo muda */
export interface AvisoAlteracao {
  mensagem: string;
  resultado: ResultadoEdicao | null; // null = recarregar a lista inteira (ex.: regra nova)
}

/** "Dl *Hostingercombr 1/12" vira "Dl *Hostingercombr" (a regra vale para todas as parcelas) */
function semNumeroDaParcela(descricao: string): string {
  return descricao.replace(/\s*\d{1,2}\s*\/\s*\d{1,2}\s*$/, '').trim();
}

@Component({
  selector: 'app-editor-transacao',
  imports: [FormsModule, CurrencyPipe, DatePipe],
  templateUrl: './editor-transacao.html',
  styleUrl: './editor-transacao.scss',
})
export class EditorTransacao {
  private readonly auth = inject(AuthService);
  private readonly transacaoService = inject(TransacaoService);
  private readonly regraService = inject(RegraService);
  private readonly divisaoSalvaService = inject(DivisaoSalvaService);
  private readonly pessoaService = inject(PessoaService);

  // ---------- o que vem do pai ----------
  readonly transacao = input.required<Transacao>();
  readonly pessoas = input.required<Pessoa[]>();
  /** Aberto pela Caixa de entrada? (aí o "Salvar e confirmar" é o botão principal e fecha a gaveta) */
  readonly naCaixa = input(false);

  // ---------- o que vai para o pai ----------
  readonly alterou = output<AvisoAlteracao>();
  readonly fechar = output<void>();
  /** Avisa o pai que uma pessoa nova foi criada aqui, para ele atualizar a lista dele */
  readonly pessoaCriada = output<Pessoa>();

  // ---------- estado ----------
  readonly salvando = signal(false);
  readonly erro = signal<string | null>(null);
  readonly divisoesSalvas = signal<DivisaoSalva[]>([]);
  readonly novaPessoaAberta = signal(false);
  readonly criandoPessoa = signal(false);
  readonly sugestoes = signal<SugestaoNome[]>([]);
  readonly regraAberta = signal(false);
  /** Criar regra e criar pessoa mexem no cadastro (valem para todo mundo): só com CADASTROS_EDITAR */
  // Criar regra e "+ Nova pessoa" mexem nos cadastros da família toda: exigem CADASTROS_EDITAR e DADOS_FAMILIA_VER
  readonly podeCadastrar = computed(() => this.auth.pode('CADASTROS_EDITAR') && this.auth.veFamilia());

  /** A compra é parcelada? (aí aparece a opção "aplicar em todas as parcelas") */
  readonly parcelada = computed(() => !!this.transacao().parcela);
  readonly dividida = computed(() => this.transacao().divisao.length > 0);
  /** O botão "Salvar e confirmar" aparece na Caixa e, fora dela, só se a compra ainda não foi revisada */
  readonly mostrarConfirmar = computed(() => this.naCaixa() || !this.transacao().revisada);

  // ---------- campos do formulário (ligados com [(ngModel)]) ----------
  // 1. Dados
  nome = '';
  categoria = '';
  donoId: number | null = null;
  contaNosGastos = true;
  observacao = '';
  propagar = true;

  // 2. Destino: um dono OU a divisão
  destinoTipo: 'DONO' | 'DIVISAO' = 'DONO';
  modo: ModoDivisao = 'IGUAL';
  linhas: LinhaDivisao[] = [];
  novaPessoaNome = '';
  /** Como a divisão estava ao abrir: serve para saber se o destino mudou */
  private assinaturaInicial = '';

  // 3. Regra
  regraChave = '';
  regraNome = '';
  regraDonoId: number | null = null;
  regraSoNesteCartao = false;

  constructor() {
    this.divisaoSalvaService.listar().subscribe({
      next: (lista) => this.divisoesSalvas.set(lista.filter((d) => d.ativa)),
    });

    /*
     * effect(): roda de novo sempre que um signal lido aqui dentro muda.
     * Aqui: quando o pai troca a transação (você clicou em outra compra),
     * o formulário é preenchido de novo com os dados dela.
     *
     * O untracked() é de propósito: sem ele, criar uma pessoa nova (que muda
     * a lista de pessoas) refaria o formulário e apagaria o que você digitou.
     * É como ler um valor sem se "inscrever" nele.
     */
    effect(() => {
      const t = this.transacao();
      untracked(() => {
        this.preencher(t, this.pessoas());
        this.carregarSugestoes(t.id);
      });
    });

    /*
     * Quando a lista de pessoas ganha alguém, só acrescenta a linha dela
     * na divisão (desmarcada), sem mexer no resto do formulário.
     */
    effect(() => {
      const pessoas = this.pessoas();
      untracked(() => {
        const faltando = pessoas.filter((p) => !this.linhas.some((l) => l.pessoaId === p.id));
        if (faltando.length > 0) {
          this.linhas = [...this.linhas, ...faltando.map((p) => this.linhaVazia(p))];
        }
      });
    });
  }

  private linhaVazia(p: Pessoa, marcada = false): LinhaDivisao {
    return { pessoaId: p.id, nome: p.nome, marcada, valor: null, percentual: null };
  }

  private preencher(t: Transacao, pessoas: Pessoa[]): void {
    this.erro.set(null);
    // O backend manda o id do dono (pessoaId): é por ele que achamos a pessoa
    const dono = pessoas.find((p) => p.id === t.pessoaId) ?? null;

    this.nome = t.descricao;
    this.categoria = t.categoria ?? '';
    this.donoId = dono?.id ?? null;
    this.contaNosGastos = t.contaNosGastos;
    this.observacao = t.observacao ?? '';
    this.propagar = true;

    // Compra já dividida abre em PERCENTUAL (as partes guardam o %): com "Igual" o
    // formulário pareceria mudado e uma divisão 60/40 viraria 50/50 ao salvar.
    this.destinoTipo = t.divisao.length > 0 ? 'DIVISAO' : 'DONO';
    this.modo = t.divisao.length > 0 ? 'PERCENTUAL' : 'IGUAL';
    this.linhas = pessoas.map((p) => {
      const parte = t.divisao.find((d) => d.pessoaId === p.id);
      return {
        pessoaId: p.id,
        nome: p.nome,
        marcada: !!parte,
        valor: parte?.valor ?? null,
        percentual: parte?.percentual ?? null,
      };
    });
    this.assinaturaInicial = this.assinaturaDivisao();
    this.regraAberta.set(false);

    this.regraChave = semNumeroDaParcela(t.descricaoBanco);
    this.regraNome = t.descricao !== t.descricaoBanco ? t.descricao : '';
    this.regraDonoId = null;
    this.regraSoNesteCartao = false;
  }

  // ======================================================= já usados antes

  private carregarSugestoes(id: number): void {
    this.sugestoes.set([]);
    this.transacaoService.sugestoes(id).subscribe({
      // Se você já abriu outra compra, a resposta velha é descartada
      next: (lista) => {
        if (this.transacao().id === id) this.sugestoes.set(lista);
      },
      error: () => undefined, // os atalhos são um extra: sem eles o editor funciona igual
    });
  }

  /** Um toque no atalho preenche o formulário (nome, categoria e destino). Não salva sozinho. */
  usarSugestao(s: SugestaoNome): void {
    this.erro.set(null);
    this.nome = s.nome;
    this.categoria = s.categoria ?? '';

    if (s.destino?.tipo === 'DONO' && s.destino.pessoaId) {
      this.destinoTipo = 'DONO';
      this.donoId = s.destino.pessoaId;
    } else if (s.destino?.tipo === 'DIVISAO' && s.destino.partes) {
      const partes = s.destino.partes;
      this.destinoTipo = 'DIVISAO';
      this.modo = 'PERCENTUAL'; // sempre em %: o valor muda de um mês para o outro
      this.linhas = this.linhas.map((l) => {
        const parte = partes.find((p) => p.pessoaId === l.pessoaId);
        return { ...l, marcada: !!parte, percentual: parte?.percentual ?? null, valor: null };
      });
    }
  }

  /** Resumo curto do destino do atalho, ex.: "Marlene + Nelson" */
  resumoDestino(s: SugestaoNome): string {
    if (s.destino?.tipo === 'DONO') return s.destino.pessoaNome ?? '';
    return s.destino?.partes?.map((p) => p.nome).join(' + ') ?? '';
  }

  // ======================================================= salvar (um só)

  /**
   * O salvar único: monta o pedido SÓ com o que mudou e manda tudo numa requisição.
   * O backend grava numa transação só: se uma parte falhar, nada é gravado.
   */
  salvar(confirmar: boolean): void {
    const t = this.transacao();
    const pedido: PedidoSalvar = { propagarParcelas: this.propagar, confirmar };

    if (this.nome.trim() && this.nome.trim() !== t.descricao) pedido.descricao = this.nome.trim();
    if (this.categoria.trim() !== (t.categoria ?? '')) pedido.categoria = this.categoria.trim();
    if (this.observacao !== (t.observacao ?? '')) pedido.observacao = this.observacao;
    if (this.contaNosGastos !== t.contaNosGastos) pedido.contaNosGastos = this.contaNosGastos;

    if (this.destinoTipo === 'DONO') {
      if (!this.donoId && this.dividida()) {
        this.erro.set('Escolha o dono, ou mantenha "Dividir" para continuar com a divisão.');
        return;
      }
      if (this.donoId && this.donoId !== t.pessoaId) {
        pedido.destino = { tipo: 'DONO', pessoaId: this.donoId };
      }
    } else if (!this.dividida() || this.assinaturaDivisao() !== this.assinaturaInicial) {
      const marcadas = this.linhas.filter((l) => l.marcada);
      if (marcadas.length < 2) {
        this.erro.set('Marque pelo menos 2 pessoas para dividir.');
        return;
      }
      pedido.destino = {
        tipo: 'DIVISAO',
        modo: this.modo,
        partes: marcadas.map((l) => ({
          pessoaId: l.pessoaId,
          ...(this.modo === 'VALOR' ? { valor: l.valor ?? 0 } : {}),
          ...(this.modo === 'PERCENTUAL' ? { percentual: l.percentual ?? 0 } : {}),
        })),
      };
    }

    const mudouAlgo = Object.keys(pedido).some((k) => !['propagarParcelas', 'confirmar'].includes(k));
    if (!mudouAlgo && !confirmar) {
      this.erro.set('Você ainda não mudou nada. Altere um campo para salvar.');
      return;
    }

    // Na Caixa, depois de confirmar a gaveta fecha: a compra já saiu da fila
    const fecharDepois = confirmar && this.naCaixa();
    this.executar(
      this.transacaoService.salvar(t.id, pedido),
      confirmar ? (mudouAlgo ? 'Salvo e confirmado' : 'Confirmado') : 'Alterações salvas',
      fecharDepois ? () => this.fechar.emit() : undefined,
    );
  }

  /** O que identifica a divisão do formulário: serve para saber se ela mudou desde que abriu */
  private assinaturaDivisao(): string {
    const partes = this.linhas
      .filter((l) => l.marcada)
      .map((l) => `${l.pessoaId}:${this.modo === 'VALOR' ? l.valor : this.modo === 'PERCENTUAL' ? l.percentual : ''}`);
    return `${this.modo}|${partes.join(',')}`;
  }

  /** Volta a usar o nome que veio do banco (ou o da regra) */
  restaurarNome(): void {
    this.editar({ restaurarDescricao: true, propagarParcelas: this.propagar }, 'Nome restaurado');
  }

  /** Volta a escolher o dono automaticamente (pelo cartão ou pela regra) */
  restaurarDono(): void {
    this.editar({ restaurarPessoa: true, propagarParcelas: this.propagar }, 'Dono automático restaurado');
  }

  /** Desfaz o Confirmar da caixa (o backend aplica em todas as parcelas da compra) */
  voltarParaCaixa(): void {
    this.executar(this.transacaoService.voltarParaCaixa(this.transacao().id), 'Compra voltou para a caixa');
  }

  private editar(pedido: EdicaoTransacao, verbo: string): void {
    this.executar(this.transacaoService.editar(this.transacao().id, pedido), verbo);
  }

  // ======================================================= divisão (parte do destino)

  /** Preenche a divisão a partir de um molde salvo (ex.: "Pais 50/50") */
  usarDivisaoSalva(id: string): void {
    const molde = this.divisoesSalvas().find((d) => d.id === Number(id));
    if (!molde) return;
    this.modo = molde.modo === 'IGUAL' ? 'IGUAL' : 'PERCENTUAL';
    this.linhas = this.linhas.map((l) => {
      const parte = molde.partes.find((p) => p.pessoaId === l.pessoaId);
      return { ...l, marcada: !!parte, percentual: parte?.percentual ?? null, valor: null };
    });
  }

  /** Quanto falta para fechar o valor (modo VALOR) ou os 100% (modo PERCENTUAL) */
  restante(): number {
    const marcadas = this.linhas.filter((l) => l.marcada);
    if (this.modo === 'VALOR') {
      const soma = marcadas.reduce((s, l) => s + (l.valor ?? 0), 0);
      return Math.round((Math.abs(this.transacao().valor) - soma) * 100) / 100;
    }
    if (this.modo === 'PERCENTUAL') {
      const soma = marcadas.reduce((s, l) => s + (l.percentual ?? 0), 0);
      return Math.round((100 - soma) * 100) / 100;
    }
    return 0;
  }

  /** Abre o campo de nome para criar uma pessoa sem sair do editor */
  abrirNovaPessoa(): void {
    this.erro.set(null);
    this.novaPessoaNome = '';
    this.novaPessoaAberta.set(true);
  }

  cancelarNovaPessoa(): void {
    this.novaPessoaAberta.set(false);
    this.novaPessoaNome = '';
  }

  /**
   * Cria a pessoa pela API de pessoas e já deixa ela marcada na divisão.
   * O pai é avisado (pessoaCriada) para a lista dele também ter a pessoa.
   */
  criarPessoa(): void {
    const nome = this.novaPessoaNome.trim();
    if (!nome) {
      this.erro.set('Informe o nome da pessoa.');
      return;
    }
    this.criandoPessoa.set(true);
    this.erro.set(null);
    this.pessoaService
      .criar({ nome, tipo: 'PESSOA', cor: null, nomeNoExtrato: null, ativo: true, titular: false })
      .subscribe({
        next: (pessoa) => {
          this.criandoPessoa.set(false);
          // A linha entra já marcada; o segundo effect do construtor não duplica (ela já existe)
          this.linhas = [...this.linhas, this.linhaVazia(pessoa, true)];
          this.pessoaCriada.emit(pessoa);
          this.cancelarNovaPessoa();
        },
        error: (falha: HttpErrorResponse) => {
          this.criandoPessoa.set(false);
          this.erro.set(falha.error?.mensagem ?? 'Não consegui criar a pessoa. Tente de novo.');
        },
      });
  }

  // ======================================================= regra (recolhida)

  criarRegra(): void {
    if (!this.regraChave.trim()) {
      this.erro.set('Informe o texto que a descrição do banco deve conter.');
      return;
    }
    if (!this.regraNome.trim() && !this.regraDonoId) {
      this.erro.set('A regra precisa dar um nome ou um dono (ou os dois).');
      return;
    }
    const t = this.transacao();
    this.salvando.set(true);
    this.erro.set(null);
    this.regraService
      .criar({
        tipoChave: 'DESCRICAO_CONTEM',
        valorChave: this.regraChave.trim(),
        descricao: this.regraNome.trim() || undefined,
        pessoaId: this.regraDonoId ?? undefined,
        cartaoFinal: this.regraSoNesteCartao && t.cartao ? t.cartao : undefined,
      })
      .subscribe({
        next: (regra) => {
          this.salvando.set(false);
          this.alterou.emit({
            mensagem: `Regra criada e aplicada em ${regra.usos} ${regra.usos === 1 ? 'compra' : 'compras'}.`,
            resultado: null,
          });
        },
        error: (falha: HttpErrorResponse) => this.falhou(falha),
      });
  }

  // ======================================================= apoio

  /** O "molde" das ações: chama a API, avisa o pai ou mostra o erro */
  private executar(chamada: ReturnType<TransacaoService['editar']>, verbo: string, depois?: () => void): void {
    this.salvando.set(true);
    this.erro.set(null);
    chamada.subscribe({
      next: (resultado) => {
        this.salvando.set(false);
        const n = resultado.quantidade;
        this.alterou.emit({
          mensagem: `${verbo}${n > 1 ? ` em ${n} lançamentos (parcelas da mesma compra)` : ''}.`,
          resultado,
        });
        depois?.();
      },
      error: (falha: HttpErrorResponse) => this.falhou(falha),
    });
  }

  private falhou(falha: HttpErrorResponse): void {
    this.salvando.set(false);
    this.erro.set(falha.error?.mensagem ?? 'Não consegui salvar. Tente de novo.');
  }
}
