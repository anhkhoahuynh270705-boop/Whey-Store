import { Component, ChangeDetectorRef, DestroyRef, inject, OnInit } from '@angular/core';
import { takeUntilDestroyed } from '@angular/core/rxjs-interop';
import { AdminDashboardService } from '../service/dashboard.service';
import { AuthService } from '../../../core/services/auth.service';
import { Order } from '../../orders/model/order.model';
import { dashboardMetrics } from '../helper/dashboard-metrics';
import { StatCardComponent } from '../statcard/stat-card.component';
import { DashboardChartsComponent } from '../dashboardcharts/dashboard-charts.component';
import { RecentOrdersTableComponent } from '../recentorderstable/recent-orders-table.component';
import { DashboardFilterSelection } from '../model/dashboard.model';
import { NationwideWheyMapComponent } from '../map/nationwide-whey-map.component';
import { provinceCodeForOrder, provinceName } from '../helper/whey-map-analytics';

@Component({
  selector: 'app-admin-dashboard',
  standalone: true,
  imports: [
    StatCardComponent,
    DashboardChartsComponent,
    RecentOrdersTableComponent,
    NationwideWheyMapComponent,
  ],
  templateUrl: './admin-dashboard.component.html',
  styleUrl: './admin-dashboard.component.scss',
})
export class AdminDashboardComponent implements OnInit {
  private service = inject(AdminDashboardService);
  private auth = inject(AuthService);
  private cdr = inject(ChangeDetectorRef);
  private destroyRef = inject(DestroyRef);
  stats = { products: 0, inventory: 0 };
  inventoryProductIds = new Set<number>();
  allOrders: Order[] = [];
  selectedStatus: string | null = null;
  selectedDate: string | null = null;
  selectedProvince: string | null = null;
  filterRevision = 0;
  metrics = dashboardMetrics([]);
  loading = { orders: true, products: true, inventory: true };
  errors = { orders: false, products: false, inventory: false };
  now = new Date();
  updatedAt: Date | null = null;
  private contextCacheSource: Order[] | null = null;
  private contextCacheStatus: string | null = null;
  private contextCacheDate: string | null = null;
  private contextOrdersCache: Order[] = [];
  private filteredCacheContext: Order[] | null = null;
  private filteredCacheProvince: string | null = null;
  private filteredOrdersCache: Order[] = [];
  private metricsCacheOrders: Order[] | null = null;
  private filteredMetricsCache = dashboardMetrics([]);
  private productsCacheOrders: Order[] | null = null;
  private matchedProductsCache = new Set<number>();
  private recentOrdersCacheSource: Order[] | null = null;
  private recentOrdersCache: Order[] = [];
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
  get contextOrders(): Order[] {
    if (this.contextCacheSource !== this.allOrders || this.contextCacheStatus !== this.selectedStatus || this.contextCacheDate !== this.selectedDate) {
      this.contextCacheSource = this.allOrders;
      this.contextCacheStatus = this.selectedStatus;
      this.contextCacheDate = this.selectedDate;
      this.contextOrdersCache = this.allOrders.filter((order) => {
        const matchesStatus = !this.selectedStatus || order.status === this.selectedStatus;
        const completedDate = order.completedAt ? new Date(order.completedAt).toDateString() : null;
        const matchesDate = !this.selectedDate || completedDate === this.selectedDate;
        return matchesStatus && matchesDate;
      });
    }
    return this.contextOrdersCache;
  }
  get filteredOrders(): Order[] {
    const context = this.contextOrders;
    if (this.filteredCacheContext !== context || this.filteredCacheProvince !== this.selectedProvince) {
      this.filteredCacheContext = context;
      this.filteredCacheProvince = this.selectedProvince;
      this.filteredOrdersCache = context.filter(
        (order) => !this.selectedProvince || provinceCodeForOrder(order) === this.selectedProvince,
      );
    }
    return this.filteredOrdersCache;
  }
  get filteredMetrics() {
    const orders = this.filteredOrders;
    if (this.metricsCacheOrders !== orders) {
      this.metricsCacheOrders = orders;
      this.filteredMetricsCache = dashboardMetrics(orders, this.now);
    }
    return this.filteredMetricsCache;
  }
  get matchedProductIds(): Set<number> {
    const orders = this.filteredOrders;
    if (this.productsCacheOrders !== orders) {
      this.productsCacheOrders = orders;
      this.matchedProductsCache = new Set(
        orders.flatMap((order) => (order.items ?? []).map((item) => item.productId)),
      );
    }
    return this.matchedProductsCache;
  }
  get visibleProductCount(): number {
    return this.hasSelection ? this.matchedProductIds.size : this.stats.products;
  }
  get visibleInventoryCount(): number {
    if (!this.hasSelection) return this.stats.inventory;
    const matchedProducts = this.matchedProductIds;
    return [...this.inventoryProductIds].filter((id) => matchedProducts.has(id)).length;
  }
  get recentOrders(): Order[] {
    const orders = this.filteredOrders;
    if (this.recentOrdersCacheSource !== orders) {
      this.recentOrdersCacheSource = orders;
      this.recentOrdersCache = [...orders]
        .sort((a, b) => Date.parse(b.createdAt) - Date.parse(a.createdAt))
        .slice(0, 5);
    }
    return this.recentOrdersCache;
  }
  get hasSelection(): boolean {
    return !!this.selectedStatus || !!this.selectedDate || !!this.selectedProvince;
  }
  get selectionLabel(): string {
    const selections: string[] = [];
    if (this.selectedStatus) {
      selections.push(
        this.metrics.statuses.find((slice) => slice.status === this.selectedStatus)?.label ??
          this.selectedStatus,
      );
    }
    if (this.selectedDate) {
      selections.push(
        new Date(this.selectedDate).toLocaleDateString('vi-VN', {
          day: '2-digit',
          month: '2-digit',
          year: 'numeric',
        }),
      );
    }
    if (this.selectedProvince) selections.push(provinceName(this.selectedProvince));
    return selections.join(' · ');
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
          this.allOrders = orders;
          this.metrics = dashboardMetrics(orders, this.now);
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
          this.inventoryProductIds = new Set(items.map((item) => item.productId));
          this.done('inventory');
        },
        error: () => this.done('inventory', true),
      });
  }
  selectDashboardData(selection: DashboardFilterSelection): void {
    if (selection.type === 'status') {
      this.selectedStatus = this.selectedStatus === selection.value ? null : selection.value;
    } else if (selection.type === 'date') {
      this.selectedDate = this.selectedDate === selection.value ? null : selection.value;
    } else {
      this.selectedProvince = this.selectedProvince === selection.value ? null : selection.value;
    }
    this.filterRevision++;
    this.cdr.markForCheck();
  }
  selectDashboardProvince(code: string): void {
    this.selectDashboardData({ type: 'province', value: code });
  }
  clearDashboardSelection(): void {
    this.selectedStatus = null;
    this.selectedDate = null;
    this.selectedProvince = null;
    this.filterRevision++;
    this.cdr.markForCheck();
  }
  private done(key: keyof typeof this.loading, error = false) {
    this.loading[key] = false;
    this.errors[key] = error;
    if (!this.busy && !this.hasErrors) this.updatedAt = new Date();
    this.cdr.markForCheck();
  }
}
