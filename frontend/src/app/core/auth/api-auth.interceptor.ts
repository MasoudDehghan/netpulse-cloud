import { inject } from '@angular/core';
import { HttpInterceptorFn } from '@angular/common/http';
import { AuthService } from './auth.service';
import { ApiUrlService } from '../config/api-url.service';

/** Send bearer tokens only to /api/ on the configured backend or same-origin proxy. */
export const apiAuthInterceptor: HttpInterceptorFn = (request, next) => {
  const target = new URL(request.url, window.location.origin);
  if (!target.pathname.startsWith('/api/')) return next(request);
  const urls = inject(ApiUrlService);
  if (!urls.isTrustedApiUrl(target)) return next(request);
  const token = inject(AuthService).accessToken();
  if (token) {
    return next(request.clone({ setHeaders: { Authorization: `Bearer ${token}` } }));
  }
  return next(request);
};
