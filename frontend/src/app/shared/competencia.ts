/*
 * Ajudantes para a "competência": o mês do fechamento, no formato "2026-12".
 *
 * Lembrete da regra do app: a competência é o mês em que a FATURA VENCE.
 * Ex.: competência 2026-12 = faturas que vencem em dezembro (compras de novembro).
 *
 * São só funções soltas (sem classe), como métodos static de uma classe utilitária no Java.
 */

const MESES = [
  'janeiro', 'fevereiro', 'março', 'abril', 'maio', 'junho',
  'julho', 'agosto', 'setembro', 'outubro', 'novembro', 'dezembro',
];

/** O mês de hoje, no formato "2026-12" */
export function competenciaAtual(): string {
  const hoje = new Date();
  return formatar(hoje.getFullYear(), hoje.getMonth() + 1);
}

/** Soma (ou subtrai) meses: deslocar("2026-12", 1) = "2027-01" */
export function deslocar(competencia: string, meses: number): string {
  const [ano, mes] = competencia.split('-').map(Number);
  const data = new Date(ano, mes - 1 + meses, 1);
  return formatar(data.getFullYear(), data.getMonth() + 1);
}

/** Texto para a tela: "2026-12" vira "Dezembro de 2026" */
export function rotulo(competencia: string): string {
  const [ano, mes] = competencia.split('-').map(Number);
  const nome = MESES[mes - 1];
  return `${nome.charAt(0).toUpperCase()}${nome.slice(1)} de ${ano}`;
}

function formatar(ano: number, mes: number): string {
  return `${ano}-${String(mes).padStart(2, '0')}`;
}

const MESES_CURTOS = ['jan', 'fev', 'mar', 'abr', 'mai', 'jun', 'jul', 'ago', 'set', 'out', 'nov', 'dez'];

/** Texto curto para os gráficos: "2027-01" vira "jan" (ou "jan/27", com o ano) */
export function rotuloCurto(competencia: string, comAno = false): string {
  const [ano, mes] = competencia.split('-').map(Number);
  const nome = MESES_CURTOS[mes - 1];
  return comAno ? `${nome}/${String(ano).slice(2)}` : nome;
}
