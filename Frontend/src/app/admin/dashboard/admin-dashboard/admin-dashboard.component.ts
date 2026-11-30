import { Component, ChangeDetectorRef, DestroyRef, inject, OnInit } from '@angular/core';
import { takeUntilDestroyed } from '@angular/core/rxjs-interop';
import { AdminDashboardService } from '../service/dashboard.service';
import { AuthService } from '../../../core/services/auth.service';
import { Order } from '../../orders/model/order.model';
import { dashboardMetrics } from '../helper/dashboard-metrics';
import { StatCardComponent } from '../statcard/stat-card.component';
import { DashboardChartsComponent } from '../dashboardcharts/dashboard-charts.component';
import { RecentOrdersTableComponent } from '../recentorderstable/recent-orders-table.component';

@Component({
  selector: 'app-admin-dashboard',
  standalone: true,
  imports: [StatCardComponent, DashboardChartsComponent, RecentOrdersTableComponent],
  templateUrl: './admin-dashboard.component.html',
  styleUrl: './admin-dashboard.component.scss',
})
export class AdminDashboardComponent implements OnInit {
  private service = inject(AdminDashboardService);
  private auth = inject(AuthService);
  private cdr = inject(ChangeDetectorRef);
  private destroyRef = inject(DestroyRef);
  stats = { orders: 0, products: 0, inventory: 0, revenue: 0 };
  recentOrders: Order[] = [];
  metrics = dashboardMetrics([]);
  loading = { orders: true, products: true, inventory: true };
  errors = { orders: false, products: false, inventory: false };
  now = new Date();
  updatedAt: Date | null = null;
  get busy() {
    return Object.values(this.loading).some(Boolean);
  }
  get hasErrors() {
    return Object.values(this.errors).some(Boolean);
  }
  get greeting() {
    return this.now.getHours() < 12
      ? 'Chào buổi sáng'
      : this.now.getHours() < 18
        ? 'Chào buổi chiều'
        : 'Chào buổi tối';
  }
  get name() {
    return this.auth.fullName?.trim() || this.auth.username || 'Admin';
  }
  get today() {
    return this.now.toLocaleDateString('vi-VN', {
      weekday: 'long',
      day: '2-digit',
      month: '2-digit',
      year: 'numeric',
    });
  }
  get lastUpdated() {
    return (
      this.updatedAt?.toLocaleTimeString('vi-VN', { hour: '2-digit', minute: '2-digit' }) ?? '—'
    );
  }
  ngOnInit() {
    this.load();
  }
  load() {
    this.now = new Date();
    this.loading = { orders: true, products: true, inventory: true };
    this.errors = { orders: false, products: false, inventory: false };
    this.service
      .getDashboardOrders()
      .pipe(takeUntilDestroyed(this.destroyRef))
      .subscribe({
        next: (orders) => {
          this.metrics = dashboardMetrics(orders, this.now);
          this.stats.orders = orders.length;
          this.stats.revenue = this.metrics.revenue;
          this.recentOrders = [...orders]
            .sort((a, b) => Date.parse(b.createdAt) - Date.parse(a.createdAt))
            .slice(0, 5);
          this.done('orders');
        },
        error: () => this.done('orders', true),
      });
    this.service
      .getProductCount()
      .pipe(takeUntilDestroyed(this.destroyRef))
      .subscribe({
        next: (page) => {
          this.stats.products = page.totalElements;
          this.done('products');
        },
        error: () => this.done('products', true),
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
  private done(key: keyof typeof this.loading, error = false) {
    this.loading[key] = false;
    this.errors[key] = error;
    if (!this.busy && !this.hasErrors) this.updatedAt = new Date();
    this.cdr.markForCheck();
  }
}
