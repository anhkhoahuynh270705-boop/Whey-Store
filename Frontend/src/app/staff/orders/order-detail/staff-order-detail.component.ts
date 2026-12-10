import { Component, ChangeDetectorRef, inject, OnInit } from '@angular/core';
import { ActivatedRoute, Router } from '@angular/router';
import { CommonModule } from '@angular/common';
import { Order } from '../model/order.model';
import { StaffOrdersService } from '../service/orders.service';
import { ToastService } from '../../../shared/toast/service/toast.service';
import {
  statusClass,
  statusColor,
  statusIcon,
  statusLabel,
} from '../../../shared/helper/order-list.helper';
import { formatDate, formatPrice } from '../../../shared/helper/format.helper';

@Component({
  selector: 'app-staff-order-detail',
  standalone: true,
  imports: [CommonModule],
  templateUrl: './staff-order-detail.component.html',
  styleUrl: './staff-order-detail.component.scss',
})
export class StaffOrderDetailComponent implements OnInit {
  readonly statusLabel = statusLabel;
  readonly statusClass = statusClass;
  readonly statusColor = statusColor;
  readonly statusIcon = statusIcon;
  readonly formatPrice = formatPrice;
  readonly formatDate = formatDate;

  order: Order | null = null;
  loading = true;
  processing = false;

  private route = inject(ActivatedRoute);
  private router = inject(Router);
  private ordersService = inject(StaffOrdersService);
  private toast = inject(ToastService);
  protected cdr = inject(ChangeDetectorRef);

  ngOnInit(): void {
    this.loadOrder();
  }

  loadOrder(): void {
    const id = Number(this.route.snapshot.paramMap.get('id'));
    this.loading = true;
    this.ordersService.getOrder(id).subscribe({
      next: (o) => {
        this.order = o;
        this.loading = false;
        this.cdr.markForCheck();
      },
      error: () => {
        this.loading = false;
        this.cdr.markForCheck();
      },
    });
  }

  updateStatus(status: string, note?: string): void {
    if (!this.order || this.processing) return;
    this.processing = true;
    this.ordersService.updateStatus(this.order.id, status, note).subscribe({
      next: (updated) => {
        this.order = updated;
        this.processing = false;
        this.toast.success(`Cập nhật trạng thái đơn thành ${status} thành công!`);
        this.cdr.markForCheck();
      },
      error: () => {
        this.processing = false;
        this.cdr.markForCheck();
      },
    });
  }

  goBack(): void {
    this.router.navigate(['/orders']);
  }
}
