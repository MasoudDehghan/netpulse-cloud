import { Injectable, effect, inject, signal } from '@angular/core';
import { AuthService } from '../auth/auth.service';
import { ApiUrlService } from '../config/api-url.service';

export interface LiveAlert {
  eventId: string;
  deviceId: string;
  cpuPercent: number;
  recordedAt: string;
}



/** Authenticated fetch is used because browser EventSource cannot set a bearer header. */
@Injectable({ providedIn: 'root' })
export class LiveAlertsService {
  private readonly auth = inject(AuthService);
  private readonly streamUrl = inject(ApiUrlService).build('/api/v1/alerts/stream');
  readonly alerts = signal<LiveAlert[]>([]);
  readonly status = signal<'disconnected' | 'connecting' | 'connected'>('disconnected');

  constructor() {
    effect(onCleanup => {
      if (!this.auth.authenticated()) {
        this.status.set('disconnected');
        this.alerts.set([]);
        return;
      }
      const controller = new AbortController();
      onCleanup(() => controller.abort());
      void this.connectLoop(controller.signal);
    });
  }

  private async connectLoop(signal: AbortSignal): Promise<void> {
    while (!signal.aborted) {
      this.status.set('connecting');
      try {
        const token = this.auth.accessToken();
        if (!token) throw new Error('Access token unavailable');
        const response = await fetch(this.streamUrl, {
          headers: { Authorization: `Bearer ${token}`, Accept: 'text/event-stream' },
          signal,
          cache: 'no-store',
          redirect: 'error'
        });
        if (!response.ok || !response.body) throw new Error('Alert stream unavailable');
        this.status.set('connected');
        const reader = response.body.getReader();
        const decoder = new TextDecoder();
        let buffer = '';
        try {
          while (!signal.aborted) {
            const chunk = await reader.read();
            if (chunk.done) break;
            buffer += decoder.decode(chunk.value, { stream: true });
            // Our server uses one JSON data line per event. Bound memory if a peer misbehaves.
            if (buffer.length > 65536) throw new Error('Alert event too large');
            const lines = buffer.split('\n');
            buffer = lines.pop() ?? '';
            for (const raw of lines) {
              const line = raw.replace(/\r$/, '');
              if (!line.startsWith('data:')) continue;
              try {
                const value: unknown = JSON.parse(line.slice(5).trim());
                if (isLiveAlert(value)) this.alerts.update(items => [value, ...items].slice(0, 20));
              } catch { /* Ignore the initial ready message or malformed notifications. */ }
            }
          }
        } finally { reader.releaseLock(); }
      } catch {
        // A disconnect is normal (stream has a short server-side lifetime).
      }
      if (!signal.aborted) {
        this.status.set('disconnected');
        await new Promise<void>(resolve => {
          const timer = setTimeout(done, 3000);
          function done(): void { clearTimeout(timer); signal.removeEventListener('abort', done); resolve(); }
          signal.addEventListener('abort', done, { once: true });
          if (signal.aborted) done();
        });
      }
    }
  }
}

function isLiveAlert(value: unknown): value is LiveAlert {
  if (typeof value !== 'object' || value === null) return false;
  const v = value as Record<string, unknown>;
  return typeof v['eventId'] === 'string' && typeof v['deviceId'] === 'string'
    && typeof v['cpuPercent'] === 'number' && typeof v['recordedAt'] === 'string';
}
