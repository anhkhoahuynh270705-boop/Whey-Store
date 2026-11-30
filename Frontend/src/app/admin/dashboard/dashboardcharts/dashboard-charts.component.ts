import { Component, input, ChangeDetectionStrategy } from '@angular/core';
import { ChartCardComponent } from '../chartcard/chart-card.component';
import { money } from '../helper/dashboard-metrics';
import { RevenuePoint, StatusSlice } from '../model/dashboard.model';

@Component({
  selector: 'app-dashboard-charts',
  standalone: true,
  imports: [ChartCardComponent],
  changeDetection: ChangeDetectionStrategy.OnPush,
  templateUrl: './dashboard-charts.component.html',
  styleUrl: './dashboard-charts.component.scss',
})
export class DashboardChartsComponent {
  currency = input(true);
  title = input('Doanh thu 7 ngày gần nhất');
  summaryLabel = input('Đơn đã hoàn tất');
  subtitle = input('Theo ngày hoàn tất đơn hàng');
  days = input<RevenuePoint[]>([]);
  slices = input<StatusSlice[]>([]);
  total = input(0);
  count = input(0);
  loading = input(false);
  error = input(false);
  format(value: number) { return this.currency() ? money(value) : value.toLocaleString('vi-VN') + ' đơn'; }
  get max() {
    return Math.max(this.currency() ? 1000 : 2, ...this.days().map((day) => day.value));
  }
  compact(value: number) {
    return new Intl.NumberFormat('vi-VN', { notation: 'compact', maximumFractionDigits: 1 }).format(
      value,
    );
  }
  percent(value: number) {
    return value.toLocaleString('vi-VN', { maximumFractionDigits: 1 });
  }
  get gradient() {
    let offset = 0;
    const stops = this.slices().map((slice) => {
      const start = offset;
      offset += slice.percent;
      return `var(--dash-${slice.tone}) ${start}% ${offset}%`;
    });
    return stops.length ? `conic-gradient(${stops.join(',')})` : 'var(--dash-skeleton)';
  }
  get donutLabel() {
    return (
      this.slices()
        .map((slice) => `${slice.label}: ${slice.count} đơn`)
        .join(', ') || 'Chưa có đơn hàng'
    );
  }
}
