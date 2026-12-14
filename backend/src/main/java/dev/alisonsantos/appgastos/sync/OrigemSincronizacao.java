package dev.alisonsantos.appgastos.sync;

/**
 * Quem disparou a sincronização.
 *
 * MANUAL:   o botão "Sincronizar agora" (ou um POST /api/sync no Postman).
 * AGENDADA: o agendamento automático do próprio app (de manhã e no fim da tarde).
 */
public enum OrigemSincronizacao {
    MANUAL,
    AGENDADA
}
