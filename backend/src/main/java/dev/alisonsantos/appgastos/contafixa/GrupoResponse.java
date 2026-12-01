package dev.alisonsantos.appgastos.contafixa;

import java.util.List;

/**
 * Um grupo de contas fixas e quem pode vê-lo.
 *
 * @param contas         quantas contas fixas ativas o grupo tem
 * @param podemVer       as pessoas que veem o grupo inteiro (além de quem paga cada conta)
 */
public record GrupoResponse(String grupo, long contas, List<PessoaQueVe> podemVer) {

    public record PessoaQueVe(Long pessoaId, String pessoa) {
    }
}
