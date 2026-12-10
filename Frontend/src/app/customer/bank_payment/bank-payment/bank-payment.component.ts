import { Component, DestroyRef, inject, signal } from '@angular/core';
import { CurrencyPipe } from '@angular/common';
import { ActivatedRoute, Router, RouterLink } from '@angular/router';
import { takeUntilDestroyed } from '@angular/core/rxjs-interop';
import {
  EMPTY,
  Subject,
  catchError,
  distinctUntilChanged,
  exhaustMap,
  map,
  merge,
  switchMap,
  timer,
} from 'rxjs';
import { OrdersService } from '../../orders/service/orders.service';
import { BankInfo, Order } from '../../orders/model/order.model';
import { bankQrUrl } from '../helper/bank-qr';

@Component({
  selector: 'app-bank-payment',
  imports: [CurrencyPipe, RouterLink],
  templateUrl: './bank-payment.component.html',
  styleUrl: './bank-payment.component.scss',
})
export class BankPaymentComponent {
  private readonly orders = inject(OrdersService);
  private readonly router = inject(Router);
  private readonly destroyRef = inject(DestroyRef);
  private readonly retry = new Subject<void>();
  readonly order = signal<Order | null>(null);
  readonly info = signal<BankInfo | null>(null);
  readonly error = signal('');
  readonly qrError = signal(false);
  readonly loading = signal(true);
  readonly copied = signal('');
  readonly qrUrl = bankQrUrl;

  constructor() {
    inject(ActivatedRoute)
      .paramMap.pipe(
        map((params) => Number(params.get('id'))),
        distinctUntilChanged(),
        switchMap((id) => {
          this.order.set(null);
          this.info.set(null);
          if (!Number.isSafeInteger(id) || id <= 0) {
            this.error.set('Mã đơn hàng không hợp lệ.');
            this.loading.set(false);
            return EMPTY;
          }
          return merge(timer(0, 10000), this.retry).pipe(
            exhaustMap(() =>
              this.orders.getOrder(id).pipe(
                switchMap((order) => {
                  this.order.set(order);
                  if (order.paymentMethod !== 'BANK_TRANSFER' || order.status !== 'PENDING') {
                    this.info.set(null);
                    void this.router.navigate(['/orders', id], { replaceUrl: true });
                    return EMPTY;
                  }
                  return this.orders.getBankInfo(id);
                }),
                catchError(() => {
                  this.info.set(null);
                  this.loading.set(false);
                  this.error.set('Chưa tải được thông tin thanh toán. Vui lòng thử lại.');
                  return EMPTY;
                }),
              ),
            ),
          );
        }),
        takeUntilDestroyed(this.destroyRef),
      )
      .subscribe((result) => {
        this.info.set(result);
        this.error.set('');
        this.loading.set(false);
      });
  }

  reload(): void {
    this.qrError.set(false);
    this.loading.set(true);
    this.retry.next();
  }

  async copy(value: string): Promise<void> {
    try {
      await navigator.clipboard.writeText(value);
      this.copied.set('Đã sao chép');
    } catch {
      this.copied.set('Không thể sao chép tự động. Vui lòng chọn và sao chép nội dung.');
    }
  }
}
