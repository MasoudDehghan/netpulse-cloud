import { HttpClient } from '@angular/common/http';
import { Injectable, inject } from '@angular/core';
import { Observable } from 'rxjs';
import { ApiUrlService } from '../config/api-url.service';

export interface TelemetryReading {
  deviceId: string;
  cpuPercent: number;
}

export interface TelemetryAccepted {
  eventId: string;
}

/** ADMIN only. A successful response confirms producer acknowledgement, not alert delivery. */
@Injectable({ providedIn: 'root' })
export class TelemetryService {
  private readonly http = inject(HttpClient);
  private readonly url = inject(ApiUrlService).build('/api/v1/telemetry');

  publish(reading: TelemetryReading): Observable<TelemetryAccepted> {
    return this.http.post<TelemetryAccepted>(this.url, reading, { redirect: 'error' });
  }
}
