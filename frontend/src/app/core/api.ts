/*
 * Endereço da API (o backend Spring).
 *
 * - Desenvolvendo (ng serve): o backend roda à parte, em localhost:8080.
 * - Produção (ng build, dentro do Caddy): o app e a API ficam no MESMO
 *   endereço, e o Caddy repassa o /api para o backend. Por isso basta
 *   "/api": funciona em http://localhost, na VPS e em qualquer domínio,
 *   sem mudar nada aqui.
 */
import { isDevMode } from '@angular/core';

export const API_URL = isDevMode() ? 'http://localhost:8080/api' : '/api';
