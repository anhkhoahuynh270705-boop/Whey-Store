import { Component, ChangeDetectorRef, inject, OnInit } from '@angular/core';
import { RouterLink } from '@angular/router';
import { CommonModule } from '@angular/common';
import { Order, PageResponse } from '../model/order.model';
import { OrdersService } from '../service/orders.service';
import { formatDate, formatPrice } from '../../../shared/helper/format.helper';

@Component({
  selector: 'app-order-list',
  standalone: true,
  imports: [RouterLink, CommonModule],
  templateUrl: './order-list.component.html',
  styleUrl: './order-list.component.scss',
})
export class OrderListComponent implements OnInit {
  readonly formatPrice = formatPrice;
  readonly formatDate = formatDate;
  statusLabel(status: string): string {
    return status === 'AWAITING_DELIVERY' ? 'Chờ nhận hàng' : status;
  }

  data: PageResponse<Order> | null = null;
  loading = true;

  private ordersService = inject(OrdersService);
  protected cdr = inject(ChangeDetectorRef);

  ngOnInit(): void {
    this.ordersService.getOrders().subscribe({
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

  statusBadge(status: string): string {
    const map: Record<string, string> = {
      PENDING: 'badge badge-warning',
      RESERVED: 'badge badge-warning',
      PAID: 'badge badge-primary',
      AWAITING_DELIVERY: 'badge badge-primary',
      COMPLETED: 'badge badge-success',
      CANCELLED: 'badge badge-error',
    };
    return map[status] ?? 'badge badge-muted';
  }

  statusIcon(status: string): string {
    const map: Record<string, string> = {
      PENDING: 'fas fa-clock',
      RESERVED: 'fas fa-hourglass-half',
      PAID: 'fas fa-check',
      AWAITING_DELIVERY: 'fas fa-truck',
      COMPLETED: 'fas fa-check-double',
      CANCELLED: 'fas fa-times',
    };
    return map[status] ?? 'fas fa-question-circle';
  }
}
