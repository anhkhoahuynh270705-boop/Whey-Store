import { statusClass, statusLabel, statusIcon } from '../../../shared/helper/order-list.helper';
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
  readonly statusLabel = statusLabel;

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

  readonly statusBadge = statusClass;

  readonly statusIcon = statusIcon;
}
