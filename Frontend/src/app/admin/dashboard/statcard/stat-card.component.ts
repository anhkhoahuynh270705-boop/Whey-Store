import {
  Component,
  ChangeDetectionStrategy,
  input,
  effect,
  signal,
  OnDestroy,
} from '@angular/core';
import { money } from '../helper/dashboard-metrics';

@Component({
  selector: 'app-stat-card',
  standalone: true,
  changeDetection: ChangeDetectionStrategy.OnPush,
  templateUrl: './stat-card.component.html',
  styleUrl: './stat-card.component.scss',
})
export class StatCardComponent implements OnDestroy {
  label = input.required<string>();
  icon = input('fas fa-chart-simple');
  value = input(0);
  description = input('');
  currency = input(false);
  loading = input(false);
  error = input(false);
  trend = input<number | null>(null);
  display = signal(0);
  private frame = 0;
  constructor() {
    effect(() => {
      const target = this.value(),
        loading = this.loading();
      cancelAnimationFrame(this.frame);
      if (loading) return;
      if (window.matchMedia?.('(prefers-reduced-motion: reduce)').matches) {
        this.display.set(target);
        return;
      }
      const start = performance.now();
      const tick = (time: number) => {
        const progress = Math.min((time - start) / 650, 1);
        this.display.set(Math.round(target * (1 - Math.pow(1 - progress, 3))));
        if (progress < 1) this.frame = requestAnimationFrame(tick);
      };
      this.frame = requestAnimationFrame(tick);
    });
  }
  formatted(value: number) {
    return this.currency() ? money(value) : new Intl.NumberFormat('vi-VN').format(value);
  }
  trendText() {
    const trend = this.trend();
    if (this.loading()) return 'Đang cập nhật số liệu';
    if (trend === null || this.error()) return 'Chưa đủ dữ liệu so sánh';
    return `${trend > 0 ? '+' : ''}${trend.toLocaleString('vi-VN', { maximumFractionDigits: 1 })}% so với 7 ngày trước`;
  }
  ngOnDestroy() {
    cancelAnimationFrame(this.frame);
  }
}
