import { Injectable } from '@angular/core';

/** Builds backend API URLs from public, trusted deployment configuration. */
@Injectable({ providedIn: 'root' })
export class ApiUrlService {
  private readonly backendOrigin = this.readBackendOrigin();

  /** Only root-relative API paths are accepted; URL normalization cannot escape /api/. */
  build(path: string): string {
    if (!path.startsWith('/api/') || path.includes('\\')) {
      throw new Error('API path must start with /api/');
    }
    const url = new URL(path, this.backendOrigin);
    if (url.origin !== this.backendOrigin || !url.pathname.startsWith('/api/') || url.hash) {
      throw new Error('API path must remain within the configured backend /api/');
    }
    return url.toString();
  }

  /** Existing same-origin /api/ requests can still use the Angular dev proxy. */
  isTrustedApiUrl(url: URL): boolean {
    return !url.username && !url.password && url.pathname.startsWith('/api/') &&
      (url.origin === this.backendOrigin || url.origin === window.location.origin);
  }

  private readBackendOrigin(): string {
    return "http://localhost:8080";
  }
}
