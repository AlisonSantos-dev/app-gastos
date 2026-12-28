/*
 * O QUE O APP "LIGA" quando começa.
 * É o equivalente às suas classes @Configuration do Spring.
 */
import {
  ApplicationConfig,
  LOCALE_ID,
  inject,
  isDevMode,
  provideAppInitializer,
  provideBrowserGlobalErrorListeners,
} from '@angular/core';
import { registerLocaleData } from '@angular/common';
import localePt from '@angular/common/locales/pt';
import { provideHttpClient, withInterceptors } from '@angular/common/http';
import { provideRouter, withComponentInputBinding } from '@angular/router';
import { provideServiceWorker } from '@angular/service-worker';

import { routes } from './app.routes';
import { authInterceptor } from './core/auth/auth.interceptor';
import { AuthService } from './core/auth/auth.service';

// Ensina o Angular a formatar datas e valores no padrão brasileiro (R$ 1.234,56)
registerLocaleData(localePt);

export const appConfig: ApplicationConfig = {
  providers: [
    // Mostra no console do navegador os erros que ninguém tratou
    provideBrowserGlobalErrorListeners(),

    // As rotas (qual URL abre qual tela), definidas em app.routes.ts
    provideRouter(routes, withComponentInputBinding()),

    // O cliente HTTP (para chamar a API).
    // O interceptor coloca o token em toda chamada, como a aba Authorization do Postman.
    provideHttpClient(withInterceptors([authInterceptor])),

    // Antes da primeira rota, confere com o backend o que o usuário pode (as permissões vêm do
    // banco): assim os porteiros de rota decidem com a lista certa, mesmo numa sessão antiga.
    provideAppInitializer(() => inject(AuthService).carregarPermissoes()),

    // Idioma padrão do app: português do Brasil
    { provide: LOCALE_ID, useValue: 'pt-BR' },

    /*
     * PWA (Etapa 27): o "service worker" é um ajudante que o navegador roda
     * em segundo plano. Ele guarda os arquivos do app (HTML, JS, CSS, ícones)
     * para o app abrir rápido e poder ser INSTALADO no celular e no PC.
     *
     * Só liga na versão de produção (ng build). No "ng serve" (isDevMode)
     * ele fica desligado, para não atrapalhar o desenvolvimento com cache.
     * Os DADOS (a API) não são guardados: sempre vêm atualizados do backend.
     */
    provideServiceWorker('ngsw-worker.js', {
      enabled: !isDevMode(),
      registrationStrategy: 'registerWhenStable:30000',
    }),
  ],
};
