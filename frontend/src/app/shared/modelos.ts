/*
 * OS FORMATOS DOS DADOS que vêm da API.
 *
 * Cada interface aqui é o "espelho" de um record do backend.
 * Os nomes dos campos são IGUAIS aos do Java, porque o JSON chega com eles.
 * Valores em dinheiro (BigDecimal no Java) chegam como number.
 * Datas chegam como texto: "2026-12-09" ou "2026-11-28T14:30:00Z".
 */

// ---------------------------------------------------------------- comuns

/** PaginaResponse<T> do backend: uma "página" de uma lista grande */
export interface Pagina<T> {
  conteudo: T[];
  pagina: number;          // começa em 0
  tamanho: number;
  totalElementos: number;
  totalPaginas: number;
}

/** PessoaResponse */
export interface Pessoa {
  id: number;
  nome: string;
  tipo: string;
  cor: string | null;      // ex.: "#60A5FA"
  nomeNoExtrato: string | null;
  ativo: boolean;
  titular: boolean;
}

/** Versão curta de uma pessoa (PessoaResumo, dentro do ItemCaixaResponse) */
export interface PessoaResumo {
  id: number;
  nome: string;
  cor: string | null;
}

// ---------------------------------------------------------------- caixa

export type MotivoPendencia = 'SEM_DONO' | 'SEM_LEGENDA';

/** ItemCaixaResponse: um gasto que precisa da sua revisão */
export interface ItemCaixa {
  id: number;
  data: string;
  descricao: string;
  descricaoBanco: string;
  valor: number;
  conta: string;
  cartao: string | null;           // últimos 4 dígitos
  parcela: string | null;          // ex.: "2/12"
  categoria: string | null;
  motivos: MotivoPendencia[];
  pessoa: PessoaResumo | null;     // o dono atual
  origemPessoa: string | null;     // CARTAO, REGRA, MANUAL...
  candidatos: PessoaResumo[];      // em cartão compartilhado: quem costuma usar
  sugestao: PessoaResumo | null;   // em cartão compartilhado: o dono padrão
}

/** ResumoCaixaResponse */
export interface ResumoCaixa {
  total: number;
  semDono: number;
  semLegenda: number;
}

/** ResultadoConfirmacao */
export interface ResultadoConfirmacao {
  confirmadas: number;
  avisos: string[];
}

// ---------------------------------------------------------------- fechamento

/** TotalPessoa */
export interface TotalPessoa {
  pessoaId: number | null;
  pessoa: string;
  cor: string | null;
  total: number;
  cartoes: number;
  contaCorrente: number;
  contasFixas: number;
  itens: number;
}

/** ConferenciaFatura: a soma do app bate com a fatura do banco? */
export interface ConferenciaFatura {
  faturaId: number;
  cartao: string;
  vencimento: string;
  totalOficial: number;
  somaApp: number;
  diferenca: number;
  bate: boolean;
}

/** Alerta */
export interface Alerta {
  tipo: 'SEM_DONO' | 'CONTA_SEM_VALOR' | 'CONTA_PENDENTE' | 'FATURA_NAO_BATE' | 'FATURA_AUSENTE';
  mensagem: string;
  bloqueante: boolean;
}

/** FechamentoResponse: o resumo de um mês */
export interface Fechamento {
  competencia: string;            // "2026-12"
  status: string;                 // PREVIA ou PUBLICADO
  publicadoEm: string | null;
  totalGeral: number;
  pessoas: TotalPessoa[];
  semDono: TotalPessoa | null;
  conferencia: ConferenciaFatura[];
  alertas: Alerta[];
}
