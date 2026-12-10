import { HttpErrorResponse } from '@angular/common/http';
import {
  ChangeDetectionStrategy,
  Component,
  DestroyRef,
  inject,
  OnInit,
  signal,
} from '@angular/core';
import { takeUntilDestroyed } from '@angular/core/rxjs-interop';
import { EMPTY, catchError, exhaustMap, timer } from 'rxjs';
import { BankTransferReview } from '../model/payment-review.model';
import { StaffPaymentReviewService } from '../service/payment-review.service';
import { ToastService } from '../../../shared/toast/service/toast.service';
import { formatDate, formatPrice } from '../../../shared/helper/format.helper';
import { ConfirmDialogService } from '../../../shared/confirm/service/confirm-dialog.service';

@Component({
  selector: 'app-staff-payment-review',
  standalone: true,
  changeDetection: ChangeDetectionStrategy.OnPush,
  templateUrl: './staff-payment-review.component.html',
  styleUrl: './staff-payment-review.component.scss',
})
export class StaffPaymentReviewComponent implements OnInit {
  private readonly payments = inject(StaffPaymentReviewService);
  private readonly toast = inject(ToastService);
  private readonly confirm = inject(ConfirmDialogService);
  private readonly destroyRef = inject(DestroyRef);

  readonly formatDate = formatDate;
  readonly formatPrice = formatPrice;
  readonly transfers = signal<BankTransferReview[]>([]);
  readonly loading = signal(true);
  readonly loadError = signal(false);
  readonly confirmingOrderId = signal<number | null>(null);
  readonly rejectingOrderId = signal<number | null>(null);
  readonly viewingTransfer = signal<BankTransferReview | null>(null);
  ngOnInit(): void {
    timer(0, 15000)
      .pipe(
        exhaustMap(() => {
          this.loading.set(true);
          this.loadError.set(false);
          return this.payments.getPendingTransfers().pipe(
            catchError(() => {
              this.loading.set(false);
              this.loadError.set(true);
              return EMPTY;
            }),
          );
        }),
        takeUntilDestroyed(this.destroyRef),
      )
      .subscribe((transfers) => {
        this.transfers.set(transfers);
        this.loading.set(false);
      });
  }

  load(): void {
    this.loading.set(true);
    this.loadError.set(false);
    this.payments.getPendingTransfers().subscribe({
      next: (transfers) => {
        this.transfers.set(transfers);
        this.loading.set(false);
      },
      error: () => {
        this.loading.set(false);
        this.loadError.set(true);
      },
    });
  }

  confirmTransfer(transfer: BankTransferReview): void {
    if (this.confirmingOrderId() != null || this.rejectingOrderId() != null) return;
    this.confirmingOrderId.set(transfer.orderId);
    this.payments.confirmTransfer(transfer.orderId).pipe(takeUntilDestroyed(this.destroyRef)).subscribe({
      next: () => {
        this.transfers.update((items) => items.filter((item) => item.orderId !== transfer.orderId));
        this.confirmingOrderId.set(null);
        this.toast.success(`Đã xác nhận thanh toán cho đơn ${transfer.orderNumber}.`);
      },
      error: (error: HttpErrorResponse) => {
        this.confirmingOrderId.set(null);
        const message =
          typeof error.error?.message === 'string'
            ? error.error.message
            : 'Không thể xác nhận thanh toán. Hãy tải lại danh sách và thử lại.';
        this.toast.error(message);
      },
    });
  }

  async rejectTransfer(transfer: BankTransferReview): Promise<void> {
    if (this.confirmingOrderId() != null || this.rejectingOrderId() != null) return;
    const reason = await this.confirm.prompt({
      title: 'Từ chối thanh toán',
      message: `Đơn ${transfer.orderNumber} sẽ chuyển sang trạng thái thanh toán thất bại. Nhập lý do để khách hàng biết cách xử lý.`,
      confirmLabel: 'Từ chối thanh toán',
      cancelLabel: 'Quay lại',
      variant: 'danger',
      inputLabel: 'Lý do từ chối',
      inputPlaceholder: 'Ví dụ: Chưa nhận được tiền hoặc số tiền chuyển khoản không khớp',
      inputType: 'textarea',
    });
    if (reason === null) return;
    const cleanReason = reason.trim();
    if (!cleanReason) {
      this.toast.error('Vui lòng nhập lý do từ chối.');
      return;
    }
    if (cleanReason.length > 500) {
      this.toast.error('Lý do từ chối không được vượt quá 500 ký tự.');
      return;
    }

    this.rejectingOrderId.set(transfer.orderId);
    this.payments.rejectTransfer(transfer.orderId, cleanReason)
      .pipe(takeUntilDestroyed(this.destroyRef))
      .subscribe({
        next: () => {
          this.transfers.update((items) => items.filter((item) => item.orderId !== transfer.orderId));
          this.rejectingOrderId.set(null);
          this.toast.success(`Đã từ chối thanh toán đơn ${transfer.orderNumber}.`);
        },
        error: (error: HttpErrorResponse) => {
          this.rejectingOrderId.set(null);
          const message = typeof error.error?.message === 'string'
            ? error.error.message
            : 'Không thể từ chối thanh toán. Hãy tải lại danh sách và thử lại.';
          this.toast.error(message);
        },
      });
  }
}
