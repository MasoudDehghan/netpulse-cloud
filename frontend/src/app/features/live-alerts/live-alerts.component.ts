import { ChangeDetectionStrategy, Component, inject } from '@angular/core';
import { LiveAlertsService } from '../../core/alerts/live-alerts.service';

@Component({
  selector: 'np-live-alerts',
  standalone: true,
  changeDetection: ChangeDetectionStrategy.OnPush,
  templateUrl: './live-alerts.component.html',
  styleUrls: ['./live-alerts.component.css']
})
export class LiveAlertsComponent {
  readonly live = inject(LiveAlertsService);
  readonly alerts = this.live.alerts;
  readonly status = this.live.status;
}
