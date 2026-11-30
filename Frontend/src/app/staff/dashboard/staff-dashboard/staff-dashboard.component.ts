import { Component, ChangeDetectorRef, DestroyRef, inject, OnInit } from '@angular/core';
import { takeUntilDestroyed } from '@angular/core/rxjs-interop';
import { StaffDashboardService } from '../service/dashboard.service';
import { AuthService } from '../../../core/services/auth.service';
import { Order } from '../../orders/model/order.model';
import { DashboardChartsComponent } from '../../../admin/dashboard/dashboardcharts/dashboard-charts.component';
import { dashboardMetrics } from '../../../admin/dashboard/helper/dashboard-metrics';
import { StatCardComponent } from '../../../admin/dashboard/statcard/stat-card.component';
import { RecentOrdersTableComponent } from '../../../admin/dashboard/recentorderstable/recent-orders-table.component';

@Component({
  selector: 'app-staff-dashboard',
  standalone: true,
  imports: [StatCardComponent, RecentOrdersTableComponent, DashboardChartsComponent],
  templateUrl: './staff-dashboard.component.html',
  styleUrl: './staff-dashboard.component.scss',
})
export class StaffDashboardComponent implements OnInit {
  private service = inject(StaffDashboardService);
  private auth = inject(AuthService);
  private cdr = inject(ChangeDetectorRef);
  private destroyRef = inject(DestroyRef);
  stats = { pending: 0, ready: 0, completed: 0, inventory: 0 };
  pendingOrders: Order[] = [];
  metrics = dashboardMetrics([]);
  orderCount = 0;
  weekOrders = 0;
  loading = { orders: true, inventory: true };
  errors = { orders: false, inventory: false };
  today = new Date().toLocaleDateString('vi-VN', {
    weekday: 'long',
    day: '2-digit',
    month: '2-digit',
    year: 'numeric',
  });
  get name() {
    return this.auth.fullName?.trim() || this.auth.username || 'Nhân viên';
  }
  get busy() {
    return this.loading.orders || this.loading.inventory;
  }
  ngOnInit() {
    this.load();
  }
  load() {
    this.loading = { orders: true, inventory: true };
    this.errors = { orders: false, inventory: false };
    this.service
      .getDashboardOrders()
      .pipe(takeUntilDestroyed(this.destroyRef))
      .subscribe({
        next: (orders) => {
          this.metrics = dashboardMetrics(orders);
          this.orderCount = orders.length;
          this.metrics.days = this.metrics.days.map((day) => ({
            ...day,
            value: orders.filter((order) => {
              const date = new Date(order.createdAt);
              const local = new Date(date.getFullYear(), date.getMonth(), date.getDate());
              const target = new Date(day.date);
              return (
                local.getTime() ===
                new Date(target.getFullYear(), target.getMonth(), target.getDate()).getTime()
              );
            }).length,
          }));
          this.weekOrders = this.metrics.days.reduce((sum, day) => sum + day.value, 0);
          this.stats.pending = orders.filter((o) =>
            ['PENDING', 'RESERVED'].includes(o.status),
          ).length;
          this.stats.ready = orders.filter((o) =>
            ['AWAITING_DELIVERY', 'PAID'].includes(o.status),
          ).length;
          this.stats.completed = orders.filter((o) => o.status === 'COMPLETED').length;
          this.pendingOrders = orders
            .filter((o) => ['AWAITING_DELIVERY', 'PAID'].includes(o.status))
            .sort((a, b) => Date.parse(a.createdAt) - Date.parse(b.createdAt))
            .slice(0, 8);
          this.done('orders');
        },
        error: () => this.done('orders', true),
      });
    this.service
      .getInventory()
      .pipe(takeUntilDestroyed(this.destroyRef))
      .subscribe({
        next: (items) => {
          this.stats.inventory = items.length;
          this.done('inventory');
        },
        error: () => this.done('inventory', true),
      });
  }
  private done(key: 'orders' | 'inventory', error = false) {
    this.loading[key] = false;
    this.errors[key] = error;
    this.cdr.markForCheck();
  }
}
