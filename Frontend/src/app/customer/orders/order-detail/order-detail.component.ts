import { Component, ChangeDetectorRef, DestroyRef, inject, OnInit } from '@angular/core';
import { takeUntilDestroyed } from '@angular/core/rxjs-interop';
import { timer, exhaustMap, switchMap, takeWhile, catchError, EMPTY } from 'rxjs';
import { VnpayService } from '../service/vnpay.service';
import { ActivatedRoute, Router, RouterLink } from '@angular/router';
import { CommonModule } from '@angular/common';
import { BankInfo, Order } from '../model/order.model';
import { bankQrUrl } from '../../bank_payment/helper/bank-qr';
import { OrdersService } from '../service/orders.service';
import { ToastService } from '../../../shared/toast/service/toast.service';
import { ConfirmDialogService } from '../../../shared/confirm/service/confirm-dialog.service';
import { ProductsService } from '../../products/service/products.service';
import { NotificationService } from '../../../core/services/notification.service';
import {
  PAYMENT_LABEL,
  PROGRESS_STEPS,
  STATUS_COLOR,
  STATUS_ICON,
  STATUS_LABEL,
} from '../helper/order.helper';
import { downloadBlob, formatDate, formatPrice } from '../../../shared/helper/format.helper';

@Component({
  selector: 'app-order-detail',
  standalone: true,
  imports: [CommonModule, RouterLink],
  templateUrl: './order-detail.component.html',
  styleUrl: './order-detail.component.scss',
})
export class OrderDetailComponent implements OnInit {
  readonly formatPrice = formatPrice;
  readonly formatDate = formatDate;
  order: Order | null = null;
  bankInfo: BankInfo | null = null;
  loading = true;
  error = false;
  cancelling = false;
  redirectingPayment = false;
  retryingBankTransfer = false;
  paymentStatus = 'PENDING';
  paymentError = '';
  remainingSeconds = 0;
  isExpired = false;
  private countdownTimer: any = null;
  private vnpay = inject(VnpayService);
  private destroyRef = inject(DestroyRef);
  productImages: Record<number, string | null> = {};
  bankInfoError = false;
  qrError = false;

  readonly steps = PROGRESS_STEPS;

  private route = inject(ActivatedRoute);
  private router = inject(Router);
  private ordersService = inject(OrdersService);
  private productsService = inject(ProductsService);
  private toast = inject(ToastService);
  private confirm = inject(ConfirmDialogService);
  private notificationService = inject(NotificationService);
  protected cdr = inject(ChangeDetectorRef);

  ngOnInit(): void {
    const id = Number(this.route.snapshot.paramMap.get('id'));

    const paymentReturn = this.route.snapshot.queryParamMap.get('paymentReturn');
    if (paymentReturn === 'success') {
      this.paymentStatus = 'SUCCESS';
      this.toast.success('Thanh toán đơn hàng thành công qua VNPAY!');
      this.router.navigate([], { relativeTo: this.route, queryParams: {}, replaceUrl: true });
    } else if (paymentReturn === 'failed') {
      this.paymentStatus = 'FAILED';
      this.toast.error('Thanh toán đơn hàng qua VNPAY không thành công.');
      this.router.navigate([], { relativeTo: this.route, queryParams: {}, replaceUrl: true });
    } else if (paymentReturn === 'invalid') {
      this.toast.error('Chữ ký thanh toán không hợp lệ.');
      this.router.navigate([], { relativeTo: this.route, queryParams: {}, replaceUrl: true });
    }

    this.notificationService.paymentSuccess$
      .pipe(takeUntilDestroyed(this.destroyRef))
      .subscribe((ev) => {
        if (!ev.orderId || ev.orderId === id) {
          this.paymentStatus = 'SUCCESS';
          this.ordersService.getOrder(id).subscribe((updated) => {
            this.order = updated;
            this.cdr.markForCheck();
          });
        }
      });

    this.ordersService.getOrder(id).subscribe({
      next: (o) => {
        this.order = o;
        if (o.paymentMethod === 'VNPAY') this.watchPayment(o.id);
        if (
          o.paymentMethod === 'VNPAY' &&
          (o.status === 'PENDING' || o.status === 'PAYMENT_FAILED')
        ) {
          this.initCountdown(o.createdAt);
        }
        this.loadProductImages(o);
        this.loading = false;
        this.cdr.markForCheck();
        if (o.paymentMethod === 'BANK_TRANSFER' && o.status === 'PENDING') {
          this.loadBankInfo(o.id);
          this.watchBankTransfer(o.id);
        }
      },
      error: () => {
        this.loading = false;
        this.error = true;
        this.cdr.markForCheck();
      },
    });
  }

  private loadBankInfo(orderId: number): void {
    this.bankInfo = null;
    this.bankInfoError = false;
    this.qrError = false;
    this.ordersService
      .getBankInfo(orderId)
      .pipe(takeUntilDestroyed(this.destroyRef))
      .subscribe({
        next: (info) => {
          this.bankInfo = info;
          this.cdr.markForCheck();
        },
        error: () => {
          this.bankInfoError = true;
          this.cdr.markForCheck();
        },
      });
  }

  private watchBankTransfer(orderId: number): void {
    timer(10000, 10000)
      .pipe(
        exhaustMap(() => this.ordersService.getOrder(orderId).pipe(catchError(() => EMPTY))),
        takeWhile((updated) => updated.status === 'PENDING', true),
        takeUntilDestroyed(this.destroyRef),
      )
      .subscribe((updated) => {
        this.order = updated;
        if (updated.status !== 'PENDING') this.bankInfo = null;
        this.cdr.markForCheck();
      });
  }

  payWithVnpay(bankCode: '' | 'VNPAYQR' | 'VNBANK' = ''): void {
    if (!this.order || this.redirectingPayment) return;
    this.redirectingPayment = true;
    this.paymentError = '';
    this.vnpay
      .createLink(this.order.id, bankCode)
      .pipe(takeUntilDestroyed(this.destroyRef))
      .subscribe({
        next: (result) => {
          if (this.order && this.order.status === 'PAYMENT_FAILED') {
            this.order.status = 'PENDING';
          }
          this.vnpay.redirect(result.paymentUrl);
        },
        error: (err) => {
          this.redirectingPayment = false;
          this.paymentError = err.error?.message || 'Không thể mở VNPAY. Vui lòng thử lại.';
          this.cdr.markForCheck();
        },
      });
  }

  private initCountdown(createdAtStr: string): void {
    if (this.countdownTimer) {
      clearInterval(this.countdownTimer);
      this.countdownTimer = null;
    }
    const createdTime = new Date(createdAtStr).getTime();
    const expiryTime = createdTime + 10 * 60 * 1000;

    const update = () => {
      const now = Date.now();
      const diff = Math.max(0, Math.floor((expiryTime - now) / 1000));
      this.remainingSeconds = diff;
      if (diff <= 0) {
        this.isExpired = true;
        if (this.countdownTimer) {
          clearInterval(this.countdownTimer);
          this.countdownTimer = null;
        }
        if (this.order && !this.isCancelled && !this.isPaid) {
          this.ordersService.getOrder(this.order.id).subscribe((upd) => {
            this.order = upd;
            this.cdr.markForCheck();
          });
        }
      }
      this.cdr.markForCheck();
    };

    update();
    if (!this.isExpired) {
      this.countdownTimer = setInterval(update, 1000);
      this.destroyRef.onDestroy(() => {
        if (this.countdownTimer) {
          clearInterval(this.countdownTimer);
          this.countdownTimer = null;
        }
      });
    }
  }

  get countdownText(): string {
    const m = Math.floor(this.remainingSeconds / 60);
    const s = this.remainingSeconds % 60;
    return `${m.toString().padStart(2, '0')}:${s.toString().padStart(2, '0')}`;
  }

  get isPaymentFailed(): boolean {
    return this.order?.status === 'PAYMENT_FAILED';
  }

  get canRetryPayment(): boolean {
    return (
      this.isVnPay &&
      (this.isPaymentFailed || this.isPending) &&
      !this.isPaid &&
      !this.isCancelled &&
      !this.isExpired
    );
  }

  get canRetryBankTransfer(): boolean {
    return this.isPaymentFailed && this.order?.paymentMethod === 'BANK_TRANSFER' && !this.retryingBankTransfer;
  }

  get paymentFailureReason(): string | null {
    const history = this.order?.statusHistory ?? [];
    return [...history].reverse().find((item) => item.status === 'PAYMENT_FAILED')?.note || null;
  }

  retryBankTransfer(): void {
    if (!this.order || !this.canRetryBankTransfer) return;
    const orderId = this.order.id;
    this.retryingBankTransfer = true;
    this.ordersService.retryBankTransfer(orderId).pipe(takeUntilDestroyed(this.destroyRef)).subscribe({
      next: () => {
        this.router.navigate(['/orders', orderId, 'payment']);
      },
      error: (err) => {
        this.retryingBankTransfer = false;
        this.toast.error(err.error?.message || 'Không thể mở lại thanh toán. Vui lòng tải lại đơn hàng.');
        this.cdr.markForCheck();
      },
    });
  }

  private watchPayment(orderId: number): void {
    timer(0, 5000)
      .pipe(
        exhaustMap(() =>
          this.vnpay.status(orderId).pipe(
            switchMap((payment) => {
              this.paymentStatus = payment.status;
              this.paymentError = payment.status === 'UNVERIFIED' ? payment.message : '';
              this.cdr.markForCheck();
              return this.ordersService.getOrder(orderId);
            }),
            catchError(() => EMPTY),
          ),
        ),
        takeWhile(
          (order) =>
            (order.status === 'PENDING' || order.status === 'PAYMENT_FAILED') && !this.isExpired,
          true,
        ),
        takeUntilDestroyed(this.destroyRef),
      )
      .subscribe((order) => {
        this.order = order;
        this.cdr.markForCheck();
      });
  }

  private loadProductImages(order: Order): void {
    for (const id of new Set(order.items.map((item) => item.productId))) {
      this.productsService.getProductById(id).subscribe({
        next: (product) => {
          this.productImages[id] =
            product.images?.find((image) => image.isPrimary)?.imageUrl ||
            product.images?.[0]?.imageUrl ||
            null;
          this.cdr.markForCheck();
        },
        error: () => {
          this.productImages[id] = null;
          this.cdr.markForCheck();
        },
      });
    }
  }

  retryBankInfo(): void {
    if (this.order) this.loadBankInfo(this.order.id);
  }

  get qrUrl(): string | null {
    return this.bankInfo ? bankQrUrl(this.bankInfo) : null;
  }

  // Status helpers

  statusLabel(s: string): string {
    if (s === 'PAYMENT_FAILED') return 'Thanh toán thất bại';
    if (this.isVnPay && !this.isPaid && ['PAID', 'AWAITING_DELIVERY', 'COMPLETED'].includes(s))
      return 'Chưa xác nhận thanh toán';
    if (s === 'PENDING' && this.order?.paymentMethod !== 'COD') return 'Chờ thanh toán';
    return STATUS_LABEL[s] ?? s;
  }
  statusColor(s: string): string {
    if (this.isVnPay && !this.isPaid && !['CANCELLED', 'PAYMENT_FAILED'].includes(s)) return STATUS_COLOR['PENDING'];
    return STATUS_COLOR[s] ?? '#7F8FA6';
  }
  statusIcon(s: string): string {
    if (this.isVnPay && !this.isPaid && !['CANCELLED', 'PAYMENT_FAILED'].includes(s)) return STATUS_ICON['PENDING'];
    return STATUS_ICON[s] ?? 'fas fa-circle';
  }
  paymentLabel(p: string): string {
    return PAYMENT_LABEL[p] ?? p;
  }

  get isCancelled(): boolean {
    return this.order?.status === 'CANCELLED';
  }
  get isCompleted(): boolean {
    return this.order?.status === 'COMPLETED' && (!this.isVnPay || this.isPaid);
  }
  get isPending(): boolean {
    return this.order?.status === 'PENDING';
  }
  get isPaid(): boolean {
    if (this.isVnPay) {
      return (
        this.paymentStatus === 'SUCCESS' ||
        this.order?.status === 'PAID' ||
        this.order?.status === 'AWAITING_DELIVERY' ||
        this.order?.status === 'COMPLETED'
      );
    }
    return (
      this.paymentStatus === 'SUCCESS' ||
      this.order?.status === 'PAID' ||
      (this.order?.status === 'AWAITING_DELIVERY' && !this.isCod) ||
      this.order?.status === 'COMPLETED'
    );
  }
  get isCod(): boolean {
    return this.order?.paymentMethod === 'COD';
  }
  get isVnPay(): boolean {
    return this.order?.paymentMethod === 'VNPAY';
  }
  get isShipping(): boolean {
    return this.order?.status === 'SHIPPING';
  }
  get showBankTransfer(): boolean {
    return this.order?.paymentMethod === 'BANK_TRANSFER' && this.isPending;
  }

  /** Index của trạng thái hiện tại trong thanh tiến trình (0-based). */
  get currentStepIndex(): number {
    if (!this.order || (this.isVnPay && !this.isPaid)) return 0;
    if (this.order.status === 'PAYMENT_FAILED') return 0;
    if (this.order.status === 'AWAITING_DELIVERY') return 1;
    const idx = PROGRESS_STEPS.findIndex((s) => s.key === this.order!.status);
    return idx >= 0 ? idx : 0;
  }

  stepState(stepIdx: number): 'done' | 'active' | 'pending' {
    const cur = this.currentStepIndex;
    if (stepIdx < cur) return 'done';
    if (stepIdx === cur) return 'active';
    return 'pending';
  }

  // - Price helpers

  get subtotal(): number {
    return this.order?.items.reduce((s, i) => s + i.subtotal, 0) ?? 0;
  }

  get shippingFee(): number {
    return 30000;
  }

  get discount(): number {
    const diff = this.subtotal + this.shippingFee - (this.order?.totalAmount ?? 0);
    return diff > 0 ? diff : 0;
  }

  // - Shipping address

  get parsedAddress(): { fullName?: string; phone?: string; full: string } {
    if (!this.order?.shippingAddress) return { full: '—' };
    try {
      const a = JSON.parse(this.order.shippingAddress);
      const parts = [a.addressLine, a.ward, a.district, a.city].filter(Boolean);
      return { fullName: a.fullName, phone: a.phone, full: parts.join(', ') };
    } catch {
      return { full: this.order.shippingAddress };
    }
  }

  // - Actions

  copyOrderNumber(): void {
    if (!this.order) return;
    navigator.clipboard
      .writeText(this.order.orderNumber)
      .then(() => this.toast.success('Đã sao chép mã đơn hàng'))
      .catch(() => this.toast.error('Không thể sao chép'));
  }

  copyText(text: string, label = 'Đã sao chép'): void {
    navigator.clipboard
      .writeText(text)
      .then(() => this.toast.success(label))
      .catch(() => {});
  }

  async cancelOrder(): Promise<void> {
    if (!this.order) return;
    const confirmed = await this.confirm.open({
      title: 'Hủy đơn hàng',
      message: `Bạn chắc chắn muốn hủy đơn #${this.order.orderNumber}? Hành động này không thể hoàn tác.`,
      confirmLabel: 'Hủy đơn',
      cancelLabel: 'Giữ lại',
      variant: 'danger',
    });
    if (!confirmed) return;
    this.cancelling = true;
    this.ordersService.cancelOrder(this.order.id).subscribe({
      next: (updated) => {
        this.order = updated;
        this.cancelling = false;
        this.toast.success('Đã hủy đơn hàng thành công');
        this.cdr.markForCheck();
      },
      error: () => {
        this.cancelling = false;
        this.toast.error('Không thể hủy đơn. Vui lòng thử lại.');
        this.cdr.markForCheck();
      },
    });
  }

  reorder(): void {
    this.router.navigate(['/products']);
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
        this.toast.error('Không thể tải hóa đơn');
        this.cdr.markForCheck();
      },
    });
  }
}
