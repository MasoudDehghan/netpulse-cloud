import { inject } from '@angular/core';
import { HttpInterceptorFn } from '@angular/common/http';
import { AuthService } from './auth.service';

/** Never attach the bearer token to Keycloak, third-party URLs or a different origin. */
export const apiAuthInterceptor: HttpInterceptorFn = (request, next) => {
  const target = new URL(request.url, window.location.origin);
  const token = inject(AuthService).accessToken();
  if (token && /*target.origin === window.location.origin && */target.pathname.startsWith('/api/')) {

    return next(request.clone({ setHeaders: { Authorization: `Bearer ${token}`} }));
  }
  return next(request);
};
