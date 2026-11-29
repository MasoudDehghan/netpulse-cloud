import { OAuthStorage, provideOAuthClient } from 'angular-oauth2-oidc';
import { apiAuthInterceptor } from './core/auth/api-auth.interceptor';
import { provideHttpClient, withFetch, withInterceptors } from '@angular/common/http';
import { ApplicationConfig, provideZoneChangeDetection } from '@angular/core';

export const appConfig: ApplicationConfig = {
  providers: [
    provideZoneChangeDetection({ eventCoalescing: true }),
    provideHttpClient(withFetch(), withInterceptors([apiAuthInterceptor])),
    provideOAuthClient(),
    { provide: OAuthStorage, useFactory: () => sessionStorage }
  ]
};
