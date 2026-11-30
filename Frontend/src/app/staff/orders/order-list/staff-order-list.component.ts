import { Component, ChangeDetectorRef, inject, OnInit } from '@angular/core';
import { CommonModule } from '@angular/common';
import { RouterLink } from '@angular/router';
import { Order, PageResponse } from '../model/order.model';
import { StaffOrdersService } from '../service/orders.service';
import { statusOptions, statusLabel, statusClass } from '../../../shared/helper/order-list.helper';
import { formatDate, formatPrice } from '../../../shared/helper/format.helper';

@Component({
  selector: 'app-staff-order-list',
  standalone: true,
  imports: [CommonModule, RouterLink],
  templateUrl: './staff-order-list.component.html',
  styleUrl: './staff-order-list.component.scss',
})
export class StaffOrderListComponent implements OnInit {
  readonly statusOptions = statusOptions;
  readonly statusLabel = statusLabel;
  readonly statusClass = statusClass;
  readonly formatPrice = formatPrice;
  readonly formatDate = formatDate;

  data: PageResponse<Order> | null = null;
  loading = true;
  filterStatus = 'AWAITING_DELIVERY';

  private ordersService = inject(StaffOrdersService);
  protected cdr = inject(ChangeDetectorRef);

  ngOnInit(): void {
    this.load();
  }

  load(): void {
    this.loading = true;
    this.ordersService.getAllOrders(0, 100).subscribe({
      next: (d) => {
        this.data = d;
        this.loading = false;
        this.cdr.markForCheck();
      },
      error: () => {
        this.loading = false;
        this.cdr.markForCheck();
      },
    });
  }

  get filtered(): Order[] {
    if (!this.data) return [];
    if (!this.filterStatus) return this.data.content;
    return this.data.content.filter((o) => o.status === this.filterStatus);
  }
}
