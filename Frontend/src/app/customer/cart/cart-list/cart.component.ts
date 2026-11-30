import { Component, ChangeDetectorRef, DestroyRef, inject } from '@angular/core';
import { Router, RouterLink } from '@angular/router';
import { takeUntilDestroyed } from '@angular/core/rxjs-interop';
import { CommonModule } from '@angular/common';
import { CartService } from '../service/cart.service';
import { CartDto } from '../model/cart.model';
import { Observable } from 'rxjs';
import { liveRefresh } from '../../../shared/helper/live-refresh';
import { ToastService } from '../../../shared/toast/service/toast.service';
import { effectivePrice, formatPrice } from '../../../shared/helper/format.helper';

@Component({
  selector: 'app-cart',
  standalone: true,
  imports: [RouterLink, CommonModule],
  templateUrl: './cart.component.html',
  styleUrl: './cart.component.scss',
})
export class CartComponent {
  readonly formatPrice = formatPrice;
  readonly effectivePrice = effectivePrice;
  cart$: Observable<CartDto | null>;
  private toast = inject(ToastService);
  private router = inject(Router);
  private destroyRef = inject(DestroyRef);
  protected cdr = inject(ChangeDetectorRef);

  constructor(public cartService: CartService) {
    this.cart$ = cartService.cart$;
    liveRefresh()
      .pipe(takeUntilDestroyed(this.destroyRef))
      .subscribe(() => cartService.loadCart());
  }

  update(productId: number, qty: number): void {
    this.cartService.updateItem(productId, qty);
    this.toast.info('Đã cập nhật số lượng sản phẩm');
  }

  remove(productId: number): void {
    this.cartService.removeItem(productId);
    this.toast.info('Đã xóa sản phẩm khỏi giỏ hàng');
  }

  canCheckout(cart: CartDto): boolean {
    return cart.items.every(
      (item) => item.availableQty != null && item.quantity <= item.availableQty,
    );
  }

  goToCheckout(cart: CartDto): void {
    if (!this.canCheckout(cart)) {
      this.toast.warning('Vui lòng kiểm tra tồn kho mới nhất cho các sản phẩm trong giỏ.');
      return;
    }
    void this.router.navigate(['/checkout']);
  }
}
