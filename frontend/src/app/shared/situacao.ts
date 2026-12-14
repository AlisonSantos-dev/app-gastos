/*
 * Os textos e as cores de cada situação de pagamento,
 * usados no Início do membro e em "Meus meses".
 */
import { SituacaoRecebimento } from './modelos';

export const TEXTO_SITUACAO: Record<SituacaoRecebimento, string> = {
  MES_NAO_PUBLICADO: 'mês não publicado',
  SEM_DEBITO: 'nada a pagar',
  PENDENTE: 'pendente',
  PARCIAL: 'pagou parte',
  QUITADO: 'quitado',
};

/** Classe CSS de cada situação (as cores estão no styles.scss) */
export function classeSituacao(situacao: string): string {
  return 'situacao-' + situacao.toLowerCase();
}
