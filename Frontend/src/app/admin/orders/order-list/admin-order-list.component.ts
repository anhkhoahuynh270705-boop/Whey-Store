import { TechnicalIdDirective } from '../../../shared/sensitive/id-visibility/technical-id.directive';
import { Component, ChangeDetectorRef, inject, OnInit } from '@angular/core';
import { CommonModule } from '@angular/common';
import { RouterLink } from '@angular/router';
import { FormControl, ReactiveFormsModule } from '@angular/forms';
import { Order, PageResponse } from '../model/order.model';
import { AdminOrdersService } from '../service/orders.service';
import {
  statusClass,
  statusIcon,
  statusLabel,
  statusOptions,
} from '../../../shared/helper/order-list.helper';
import { formatDate, formatPrice } from '../../../shared/helper/format.helper';

@Component({
  selector: 'app-admin-order-list',
  standalone: true,
  imports: [TechnicalIdDirective, CommonModule, RouterLink, ReactiveFormsModule],
  templateUrl: './admin-order-list.component.html',
  styleUrl: './admin-order-list.component.scss',
})
export class AdminOrderListComponent implements OnInit {
  readonly statusOptions = statusOptions;
  readonly statusLabel = statusLabel;
  readonly statusClass = statusClass;
  readonly statusIcon = statusIcon;
  readonly formatPrice = formatPrice;
  readonly formatDate = formatDate;

  data: PageResponse<Order> | null = null;
  loading = true;
  statusControl = new FormControl<string>('', { nonNullable: true });
  searchControl = new FormControl('', { nonNullable: true });
  fromDateControl = new FormControl('', { nonNullable: true });
  toDateControl = new FormControl('', { nonNullable: true });
  minAmountControl = new FormControl<number | null>(null);
  maxAmountControl = new FormControl<number | null>(null);

  private ordersService = inject(AdminOrdersService);
  protected cdr = inject(ChangeDetectorRef);

  ngOnInit(): void {
    this.load();
  }

  load(): void {
    this.loading = true;
    this.ordersService.getAllOrders(0, 50).subscribe({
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
    const status = this.statusControl.value;
    const q = this.searchControl.value.trim().toLocaleLowerCase('vi');
    const from = this.fromDateControl.value
      ? new Date(`${this.fromDateControl.value}T00:00:00`).getTime()
      : null;
    const to = this.toDateControl.value
      ? new Date(`${this.toDateControl.value}T23:59:59.999`).getTime()
      : null;
    const min = this.minAmountControl.value;
    const max = this.maxAmountControl.value;
    return this.data.content.filter((o) => {
      const searchable = [o.orderNumber, o.userId, o.shippingAddress, o.paymentMethod]
        .join(' ')
        .toLocaleLowerCase('vi');
      const created = new Date(o.createdAt).getTime();
      return (
        (!status || o.status === status) &&
        (!q || searchable.includes(q)) &&
        (from == null || created >= from) &&
        (to == null || created <= to) &&
        (min == null || Number(o.totalAmount) >= min) &&
        (max == null || Number(o.totalAmount) <= max)
      );
    });
  }

  resetFilters(): void {
    this.statusControl.setValue('');
    this.searchControl.setValue('');
    this.fromDateControl.setValue('');
    this.toDateControl.setValue('');
    this.minAmountControl.setValue(null);
    this.maxAmountControl.setValue(null);
  }
}
