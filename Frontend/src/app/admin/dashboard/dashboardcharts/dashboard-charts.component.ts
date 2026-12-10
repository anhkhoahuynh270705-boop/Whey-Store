import { Component, input, output, ChangeDetectionStrategy } from '@angular/core';
import { ChartCardComponent } from '../chartcard/chart-card.component';
import { money } from '../helper/dashboard-metrics';
import { DashboardFilterSelection, RevenuePoint, StatusSlice } from '../model/dashboard.model';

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
  selectedDate = input<string | null>(null);
  selectedStatus = input<string | null>(null);
  filterRevision = input(0);
  selectionChange = output<DashboardFilterSelection>();
  loading = input(false);
  error = input(false);
  format(value: number) {
    return this.currency() ? money(value) : value.toLocaleString('vi-VN') + ' đơn';
  }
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
  choose(type: DashboardFilterSelection['type'], value: string) {
    this.selectionChange.emit({ type, value });
  }
  activate(event: KeyboardEvent, type: DashboardFilterSelection['type'], value: string) {
    if (event.key === 'Enter' || event.key === ' ') {
      event.preventDefault();
      this.choose(type, value);
    }
  }
  chooseDonutSlice(event: MouseEvent) {
    const element = event.currentTarget as HTMLElement;
    const bounds = element.getBoundingClientRect();
    const x = event.clientX - bounds.left - bounds.width / 2;
    const y = event.clientY - bounds.top - bounds.height / 2;
    const radius = Math.hypot(x, y);
    if (radius < bounds.width * 0.34) return;
    const rotationOffset = this.selectedDate() || this.selectedStatus() ? 8 : 0;
    const angle = ((Math.atan2(y, x) * 180) / Math.PI + 450 + rotationOffset) % 360;
    let end = 0;
    for (const slice of this.slices()) {
      end += slice.percent * 3.6;
      if (angle <= end) {
        this.choose('status', slice.status);
        return;
      }
    }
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
