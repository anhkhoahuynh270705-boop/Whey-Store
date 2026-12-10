import { Component, ChangeDetectorRef, DestroyRef, inject, OnInit } from '@angular/core';
import { Router } from '@angular/router';
import { CommonModule } from '@angular/common';
import { ReactiveFormsModule, FormBuilder, Validators } from '@angular/forms';
import { firstValueFrom, timer, exhaustMap, filter, take, timeout } from 'rxjs';
import { takeUntilDestroyed } from '@angular/core/rxjs-interop';
import { VnpayService } from '../../orders/service/vnpay.service';
import { CheckoutAttempt } from '../model/checkout.model';
import { CheckoutService } from '../service/checkout.service';
import { CartService } from '../../cart/service/cart.service';
import { CartDto, CartItem } from '../../cart/model/cart.model';
import { AuthService } from '../../../core/services/auth.service';
import { ToastService } from '../../../shared/toast/service/toast.service';
import { paymentMethods } from '../helper/checkout.helper';
import { effectivePrice, formatPrice } from '../../../shared/helper/format.helper';

@Component({
  selector: 'app-checkout',
  standalone: true,
  imports: [CommonModule, ReactiveFormsModule],
  templateUrl: './checkout.component.html',
  styleUrl: './checkout.component.scss',
})
export class CheckoutComponent implements OnInit {
  private vnpay = inject(VnpayService);
  private fb = inject(FormBuilder);
  private destroyRef = inject(DestroyRef);
  private checkoutService = inject(CheckoutService);
  private cartService = inject(CartService);
  private auth = inject(AuthService);
  private toast = inject(ToastService);
  private router = inject(Router);
  protected cdr = inject(ChangeDetectorRef);
  readonly paymentMethods = paymentMethods;
  readonly formatPrice = formatPrice;
  readonly effectivePrice = effectivePrice;

  cart$ = this.cartService.cart$;
  submitting = false;

  form = this.fb.group({
    fullName: ['', [Validators.required, Validators.pattern(/\S/)]],
    phone: ['', [Validators.required, Validators.pattern(/^0\d{9}$/)]],
    addressLine: ['', [Validators.required, Validators.pattern(/\S/)]],
    ward: [''],
    district: [''],
    city: ['', [Validators.required, Validators.pattern(/\S/)]],
    note: [''],
    paymentMethod: ['COD', Validators.required],
  });

  ngOnInit(): void {
    this.cartService.loadCart();
    this.prefillFromProfile();
    if (this.auth.isLoggedIn && !this.auth.profile()) {
      this.auth
        .loadProfile()
        .pipe(takeUntilDestroyed(this.destroyRef))
        .subscribe(() => this.prefillFromProfile());
    }
    if (this.auth.isLoggedIn) {
      this.auth
        .loadMembership()
        .pipe(takeUntilDestroyed(this.destroyRef))
        .subscribe(() => this.cdr.markForCheck());
    }
  }

  get membership() {
    return this.auth.membership();
  }

  discountAmount(subtotal: number): number {
    const pct = this.membership?.discountPercent ?? 0;
    if (pct <= 0 || subtotal <= 0) return 0;
    return Math.floor((subtotal * pct) / 100);
  }

  finalTotal(subtotal: number): number {
    return Math.max(0, subtotal - this.discountAmount(subtotal));
  }

  pointsToEarn(subtotal: number): number {
    return Math.floor(this.finalTotal(subtotal) / 10000);
  }

  private prefillFromProfile(): void {
    const parsed = this.parseAddress(this.auth.address);
    const values: Record<string, string | undefined> = {
      fullName: this.auth.fullName,
      phone: this.auth.phone,
      addressLine: parsed.addressLine,
      ward: parsed.ward,
      district: parsed.district,
      city: parsed.city,
    };
    const patch: Record<string, string> = {};
    for (const [key, value] of Object.entries(values)) {
      const ctrl = this.form.get(key);
      if (value && ctrl && !ctrl.dirty && !String(ctrl.value ?? '').trim()) {
        patch[key] = value;
      }
    }
    if (Object.keys(patch).length > 0) {
      this.form.patchValue(patch, { emitEvent: false });
      this.cdr.markForCheck();
    }
  }

  private parseAddress(raw?: string): {
    addressLine?: string;
    ward?: string;
    district?: string;
    city?: string;
  } {
    if (!raw?.trim()) return {};
    const parts = raw
      .split(',')
      .map((p) => p.trim())
      .filter(Boolean);
    if (parts.length >= 4) {
      return {
        addressLine: parts.slice(0, parts.length - 3).join(', '),
        ward: parts[parts.length - 3],
        district: parts[parts.length - 2],
        city: parts[parts.length - 1],
      };
    }
    if (parts.length === 3) {
      return { addressLine: parts[0], district: parts[1], city: parts[2] };
    }
    if (parts.length === 2) {
      return { addressLine: parts[0], city: parts[1] };
    }
    return { addressLine: parts[0] };
  }

  async onSubmit(cart: CartDto): Promise<void> {
    if (this.submitting) return;
    if (this.form.invalid) {
      this.form.markAllAsTouched();
      this.toast.error('Vui lòng kiểm tra họ tên, số điện thoại và địa chỉ giao hàng.');
      return;
    }
    if (cart.items.length === 0) {
      this.toast.error('Giỏ hàng đang trống. Vui lòng thêm sản phẩm trước khi đặt hàng.');
      return;
    }
    await this.executeCheckout(cart, this.form.value.paymentMethod!);
  }

  private async executeCheckout(cart: CartDto, paymentMethod: string): Promise<void> {
    this.submitting = true;
    const v = this.form.value;
    const request = {
      cartId: cart.cartOwner,
      shippingAddress: {
        fullName: v.fullName!,
        phone: v.phone!,
        addressLine: v.addressLine!,
        ward: v.ward!,
        district: v.district!,
        city: v.city!,
        note: v.note!,
      },
      paymentMethod,
      items: [...cart.items]
        .sort((a, b) => a.productId - b.productId)
        .map((i) => ({
          productId: i.productId,
          productName: i.name,
          quantity: i.quantity,
          unitPrice: this.effectivePrice(i),
        })),
    };

    try {
      const attempt = await this.checkoutService.submit(cart.cartOwner, request);
      await this.waitForResult(cart.cartOwner, attempt, paymentMethod);
    } catch (err: any) {
      this.toast.error(
        err.error?.message ??
          err.message ??
          'Chưa rõ kết quả. Vui lòng kiểm tra lại, không tạo yêu cầu mới.',
      );
    } finally {
      this.submitting = false;
      this.cdr.markForCheck();
    }
  }

  previous(owner: string): CheckoutAttempt | null {
    return this.checkoutService.previous(owner);
  }

  private async waitForResult(
    owner: string,
    attempt: CheckoutAttempt,
    paymentMethod = 'COD',
  ): Promise<void> {
    if (!attempt.processId) throw new Error('Chưa có mã tiến trình đặt hàng');
    const result = await firstValueFrom(
      timer(0, 1500).pipe(
        exhaustMap(() => this.checkoutService.status(attempt.processId!)),
        filter((status) => status.status !== 'ACTIVE'),
        take(1),
        timeout(60000),
        takeUntilDestroyed(this.destroyRef),
      ),
    );
    if (result.status === 'NEEDS_ATTENTION') {
      throw new Error(
        'Đơn hàng cần được kiểm tra. Vui lòng liên hệ hỗ trợ; không đặt lại để tránh trùng đơn.',
      );
    }
    const firstCompletion = await this.checkoutService.finish(
      owner,
      attempt.key,
      result.status === 'FAILED' ? 'failed' : 'completed',
    );
    if (result.status === 'FAILED') {
      this.toast.error(result.message ?? 'Đặt hàng không thành công');
      return;
    }
    if (firstCompletion) {
      this.cartService.clearCart();
      this.auth.loadMembership().subscribe();
    }

    if (result.paymentMethod === 'VNPAY' || paymentMethod === 'VNPAY') {
      if (result.orderId && result.status === 'WAITING_PAYMENT') {
        try {
          const link = await firstValueFrom(
            this.vnpay.createLink(result.orderId).pipe(takeUntilDestroyed(this.destroyRef)),
          );
          this.vnpay.redirect(link.paymentUrl);
          return;
        } catch (err: any) {
          this.toast.error(
            err.error?.message ||
              'Chưa mở được VNPAY. Bạn có thể tiếp tục thanh toán tại chi tiết đơn hàng.',
          );
        }
      }
    } else if ((result.paymentMethod ?? paymentMethod) === 'COD') {
      this.toast.success('Đặt hàng thành công! Nhân viên sẽ giao hàng và thu tiền tận nơi (COD).');
    } else if ((result.paymentMethod ?? paymentMethod) === 'BANK_TRANSFER') {
      this.toast.success('Đặt hàng thành công. Quét VietQR để thanh toán; cửa hàng sẽ đối soát và cập nhật đơn sau khi nhận được tiền.');
      if (result.orderId) {
        await this.router.navigate(['/orders', result.orderId, 'payment']);
        return;
      }
    } else {
      this.toast.success('Đặt hàng thành công! Vui lòng chuyển khoản theo thông tin đơn hàng.');
    }

    if (result.orderId) {
      await this.router.navigate(['/orders', result.orderId]);
    } else {
      await this.router.navigate(['/orders']);
    }
  }
}
