import { TechnicalIdDirective } from '../../../shared/sensitive/id-visibility/technical-id.directive';
import { Component, ChangeDetectorRef, inject, OnInit } from '@angular/core';
import { CommonModule } from '@angular/common';
import { RouterLink } from '@angular/router';
import { FormControl, ReactiveFormsModule } from '@angular/forms';
import { Order, PageResponse } from '../model/order.model';
import { AdminOrdersService } from '../service/orders.service';
import { statusClass, statusLabel, statusOptions } from '../../../shared/helper/order-list.helper';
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
  readonly formatPrice = formatPrice;
  readonly formatDate = formatDate;

  data: PageResponse<Order> | null = null;
  loading = true;
  statusControl = new FormControl<string>('', { nonNullable: true });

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
    if (!status) return this.data.content;
    return this.data.content.filter((o) => o.status === status);
  }
}