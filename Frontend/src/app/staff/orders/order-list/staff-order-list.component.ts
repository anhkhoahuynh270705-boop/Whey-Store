import { Component, ChangeDetectorRef, inject, OnInit } from '@angular/core';
import { CommonModule } from '@angular/common';
import { FormControl, ReactiveFormsModule } from '@angular/forms';
import { RouterLink } from '@angular/router';
import { Order, PageResponse } from '../model/order.model';
import { StaffOrdersService } from '../service/orders.service';
import {
  statusOptions,
  statusLabel,
  statusClass,
  statusIcon,
} from '../../../shared/helper/order-list.helper';
import { formatDate, formatPrice } from '../../../shared/helper/format.helper';

@Component({
  selector: 'app-staff-order-list',
  standalone: true,
  imports: [CommonModule, RouterLink, ReactiveFormsModule],
  templateUrl: './staff-order-list.component.html',
  styleUrl: './staff-order-list.component.scss',
})
export class StaffOrderListComponent implements OnInit {
  readonly statusOptions = statusOptions;
  readonly statusLabel = statusLabel;
  readonly statusClass = statusClass;
  readonly statusIcon = statusIcon;
  readonly formatPrice = formatPrice;
  readonly formatDate = formatDate;

  data: PageResponse<Order> | null = null;
  loading = true;
  filterStatus = 'AWAITING_DELIVERY';
  searchControl = new FormControl('', { nonNullable: true });
  fromDateControl = new FormControl('', { nonNullable: true });
  toDateControl = new FormControl('', { nonNullable: true });
  minAmountControl = new FormControl<number | null>(null);
  maxAmountControl = new FormControl<number | null>(null);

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
    const q = this.searchControl.value.trim().toLocaleLowerCase('vi');
    const from = this.fromDateControl.value ? new Date(`${this.fromDateControl.value}T00:00:00`).getTime() : null;
    const to = this.toDateControl.value ? new Date(`${this.toDateControl.value}T23:59:59.999`).getTime() : null;
    const min = this.minAmountControl.value;
    const max = this.maxAmountControl.value;
    return this.data.content.filter((o) => {
      const searchable = [o.orderNumber, o.userId, o.shippingAddress, o.paymentMethod]
        .join(' ')
        .toLocaleLowerCase('vi');
      const created = new Date(o.createdAt).getTime();
      return (!this.filterStatus || o.status === this.filterStatus) && (!q || searchable.includes(q)) &&
        (from == null || created >= from) && (to == null || created <= to) &&
        (min == null || Number(o.totalAmount) >= min) && (max == null || Number(o.totalAmount) <= max);
    });
  }

  resetFilters(): void {
    this.filterStatus = '';
    this.searchControl.setValue('');
    this.fromDateControl.setValue('');
    this.toDateControl.setValue('');
    this.minAmountControl.setValue(null);
    this.maxAmountControl.setValue(null);
  }
}
