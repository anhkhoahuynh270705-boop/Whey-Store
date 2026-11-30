import { Component, input, ChangeDetectionStrategy } from '@angular/core';
@Component({
  selector: 'app-chart-card',
  standalone: true,
  changeDetection: ChangeDetectionStrategy.OnPush,
  templateUrl: 'chart-card.component.html',
  styleUrl: './chart-card.component.scss',
})
export class ChartCardComponent {
  title = input.required<string>();
  subtitle = input('');
  period = input('7 ngày');
}
