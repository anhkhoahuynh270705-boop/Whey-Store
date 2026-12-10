import { TechnicalIdDirective } from '../../../shared/sensitive/id-visibility/technical-id.directive';
import { Component, ChangeDetectorRef, inject, OnInit } from '@angular/core';
import { ActivatedRoute, Router } from '@angular/router';
import { CommonModule } from '@angular/common';
import { ReactiveFormsModule } from '@angular/forms';
import { Order } from '../model/order.model';
import { AdminOrdersService } from '../service/orders.service';
import { ToastService } from '../../../shared/toast/service/toast.service';
import { ConfirmDialogService } from '../../../shared/confirm/service/confirm-dialog.service';
import {
  statusClass,
  statusColor,
  statusIcon,
  statusLabel,
} from '../../../shared/helper/order-list.helper';
import { downloadBlob, formatDate, formatPrice } from '../../../shared/helper/format.helper';

@Component({
  selector: 'app-admin-order-detail',
  standalone: true,
  imports: [TechnicalIdDirective, CommonModule, ReactiveFormsModule],
  templateUrl: './admin-order-detail.component.html',
  styleUrl: './admin-order-detail.component.scss',
})
export class AdminOrderDetailComponent implements OnInit {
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
  private ordersService = inject(AdminOrdersService);
  private toast = inject(ToastService);
  private confirm = inject(ConfirmDialogService);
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
        this.toast.success(`Cập nhật trạng thái đơn thành "${statusLabel(status)}" thành công!`);
        this.cdr.markForCheck();
      },
      error: () => {
        this.processing = false;
        this.cdr.markForCheck();
      },
    });
  }

  async openCancelModal(): Promise<void> {
    if (!this.order || this.processing) return;
    const reason = await this.confirm.prompt({
      title: 'Xác nhận hủy đơn hàng',
      message: `Bạn có chắc chắn muốn hủy đơn hàng #${this.order.orderNumber}?`,
      confirmLabel: 'Xác nhận hủy',
      cancelLabel: 'Đóng',
      variant: 'danger',
      inputLabel: 'Lý do hủy đơn:',
      inputPlaceholder: 'Nhập lý do hủy (vd: Khách hàng yêu cầu, Hết hàng, Sai thông tin...)',
      inputType: 'textarea',
    });

    if (reason === null) return;
    this.processing = true;
    const note = reason.trim() || 'Admin hủy đơn';
    this.ordersService.updateStatus(this.order.id, 'CANCELLED', note).subscribe({
      next: (updated) => {
        this.order = updated;
        this.processing = false;
        this.toast.success('Đã hủy đơn hàng thành công!');
        this.cdr.markForCheck();
      },
      error: () => {
        this.processing = false;
        this.cdr.markForCheck();
      },
    });
  }

  downloadInvoice(): void {
    if (!this.order) return;
    this.ordersService.downloadInvoice(this.order.id).subscribe({
      next: (blob) => {
        downloadBlob(blob, `invoice-${this.order!.orderNumber}.pdf`);
        this.toast.success('Đã tải hóa đơn thành công!');
        this.cdr.markForCheck();
      },
      error: () => {
        this.cdr.markForCheck();
      },
    });
  }

  goBack(): void {
    this.router.navigate(['/orders']);
  }
}
