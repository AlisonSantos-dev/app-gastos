/*
 * O QUE O APP "LIGA" quando começa.
 * É o equivalente às suas classes @Configuration do Spring.
 */
import { ApplicationConfig, LOCALE_ID, provideBrowserGlobalErrorListeners } from '@angular/core';
import { registerLocaleData } from '@angular/common';
import localePt from '@angular/common/locales/pt';
import { provideHttpClient, withInterceptors } from '@angular/common/http';
import { provideRouter, withComponentInputBinding } from '@angular/router';

import { routes } from './app.routes';
import { authInterceptor } from './core/auth/auth.interceptor';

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

    // Idioma padrão do app: português do Brasil
    { provide: LOCALE_ID, useValue: 'pt-BR' },
  ],
};
