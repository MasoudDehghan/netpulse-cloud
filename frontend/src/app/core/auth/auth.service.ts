import { Injectable, inject, signal } from '@angular/core';
import { OAuthService } from 'angular-oauth2-oidc';

/** Local development configuration only. Never put a client secret in an SPA. */
@Injectable({ providedIn: 'root' })
export class AuthService {
  private readonly oauth = inject(OAuthService);
  readonly ready = signal(false);
  readonly authenticated = signal(false);
  readonly error = signal<string | null>(null);

  async initialize(): Promise<void> {
    this.oauth.configure({
      issuer: 'http://localhost:8180/realms/netpulse',
      clientId: 'netpulse-ui',
      responseType: 'code',
      redirectUri: window.location.origin + '/',
      postLogoutRedirectUri: window.location.origin + '/',
      scope: 'openid profile',
      requireHttps: false, // localhost only; production must use HTTPS
      strictDiscoveryDocumentValidation: true,
      showDebugInformation: false
    });
    this.oauth.events.subscribe(event => {
      if (event.type === 'token_received' || event.type === 'token_refreshed') {
        this.authenticated.set(this.oauth.hasValidAccessToken());
      }
      if (event.type === 'session_terminated' || event.type === 'session_error' || event.type === 'token_refresh_error') {
        this.authenticated.set(false);
      }
    });
    try {
      await this.oauth.loadDiscoveryDocumentAndTryLogin();
      this.authenticated.set(this.oauth.hasValidAccessToken());
      this.oauth.setupAutomaticSilentRefresh();
    } catch {
      this.error.set('Cannot initialize sign-in. Check that local Keycloak is running on port 8180.');
    } finally {
      this.ready.set(true);
    }
  }

  login(): void { this.oauth.initCodeFlow(); }
  logout(): void { this.oauth.logOut(); }
  accessToken(): string | null {
    return this.oauth.hasValidAccessToken() ? this.oauth.getAccessToken() : null;
  }
}
