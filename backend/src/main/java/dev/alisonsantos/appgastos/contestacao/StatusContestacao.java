package dev.alisonsantos.appgastos.contestacao;

/**
 * ABERTA:   esperando o administrador.
 * ACEITA:   a compra realmente não era dela (o admin corrige o dono e republica o mês).
 * RECUSADA: a compra é dela mesmo (o admin explica na resposta).
 */
public enum StatusContestacao {
    ABERTA,
    ACEITA,
    RECUSADA
}
