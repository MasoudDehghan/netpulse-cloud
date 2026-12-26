import { ChangeDetectionStrategy, Component, OnInit, inject } from '@angular/core';
import { DeviceFleetStore } from './core/services/device-fleet.store';
import { DeviceStatus } from './core/models/device.model';
import { AuthService } from './core/auth/auth.service';
import { LiveAlertsComponent } from './features/live-alerts/live-alerts.component';

@Component({
  selector: 'np-root',
  standalone: true,
  imports: [LiveAlertsComponent],
  changeDetection: ChangeDetectionStrategy.OnPush,
  templateUrl: './app.component.html',
  styleUrls: ['./app.component.css']
})
export class AppComponent implements OnInit {
  readonly store = inject(DeviceFleetStore);
  readonly auth = inject(AuthService);
  readonly statusFilters: Array<DeviceStatus | 'ALL'> = [
    'ALL',
    'HEALTHY',
    'DEGRADED',
    'UNREACHABLE',
    'PROVISIONING',
    'MAINTENANCE'
  ];

  async ngOnInit(): Promise<void> {
    await this.auth.initialize();
    if (this.auth.authenticated()) this.store.loadFleet('ALL');
  }
}
