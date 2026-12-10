import { orderStatusColor } from '../../../shared/helper/status-presentation';
import { Component, input, ChangeDetectionStrategy } from '@angular/core';
import { STATUS_META } from '../helper/dashboard-metrics';

@Component({
  selector: 'app-status-badge',
  standalone: true,
  changeDetection: ChangeDetectionStrategy.OnPush,
  templateUrl: './status-badge.component.html',
  styleUrl: './status-badge.component.scss',
})
export class StatusBadgeComponent {
  status = input.required<string>();
  readonly statusColor = orderStatusColor;
  get meta() {
    return STATUS_META[this.status()] ?? { label: this.status(), tone: 'muted' };
  }
}
