import { TestBed } from '@angular/core/testing';
import { ActivatedRoute, convertToParamMap, Router } from '@angular/router';
import { BehaviorSubject, of, throwError } from 'rxjs';
import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest';
import { ProductDetailComponent } from './product-detail.component';
import { ProductsService } from '../service/products.service';
import { CartService } from '../../cart/service/cart.service';
import { ToastService } from '../../../shared/toast/service/toast.service';

describe('Customer stock synchronization', () => {
  let service: any;
  let cart: any;
  let route: BehaviorSubject<ReturnType<typeof convertToParamMap>>;
  beforeEach(() => {
    vi.useFakeTimers();
    vi.spyOn(document, 'hidden', 'get').mockReturnValue(false);
    route = new BehaviorSubject(convertToParamMap({ slug: 'whey' }));
    service = {
      getProductBySlug: vi.fn(slug => of({ id: slug === 'whey' ? 1 : 2, name: slug, images: [], price: 100, status: 'ACTIVE' })),
      getStock: vi.fn(() => of({ availableQty: 8 })),
    };
    cart = { addItem: vi.fn() };
    TestBed.configureTestingModule({ imports: [ProductDetailComponent], providers: [
      { provide: ActivatedRoute, useValue: { paramMap: route } },
      { provide: Router, useValue: { navigate: vi.fn() } },
      { provide: ProductsService, useValue: service },
      { provide: CartService, useValue: cart },
      { provide: ToastService, useValue: { success: vi.fn() } },
    ] }).overrideComponent(ProductDetailComponent, { set: { template: '' } });
  });
  afterEach(() => { TestBed.resetTestingModule(); vi.restoreAllMocks(); vi.useRealTimers(); });

  it('updates stock, clamps quantity and rejects manually entered excess', () => {
    const f = TestBed.createComponent(ProductDetailComponent);
    f.detectChanges(); vi.advanceTimersByTime(0);
    f.componentInstance.addToCartForm.patchValue({ quantity: 7 });
    service.getStock.mockReturnValue(of({ availableQty: 2 }));
    vi.advanceTimersByTime(10000);
    expect(f.componentInstance.availableQty).toBe(2);
    expect(f.componentInstance.addToCartForm.value.quantity).toBe(2);
    f.componentInstance.addToCartForm.patchValue({ quantity: 20 });
    f.componentInstance.addToCart();
    expect(cart.addItem).not.toHaveBeenCalled();
  });

  it('never claims in-stock on failure and recovers on the next refresh', () => {
    service.getStock.mockReturnValue(throwError(() => new Error('offline')));
    const f = TestBed.createComponent(ProductDetailComponent);
    f.detectChanges(); vi.advanceTimersByTime(0);
    expect(f.componentInstance.availableQty).toBeNull();
    expect(f.componentInstance.stockLabel).toBe('Chưa xác nhận được tồn kho');
    f.componentInstance.addToCart(); expect(cart.addItem).not.toHaveBeenCalled();
    service.getStock.mockReturnValue(of({ availableQty: 0 }));
    window.dispatchEvent(new Event('focus'));
    expect(f.componentInstance.outOfStock).toBe(true);
  });

  it('changes product subscriptions and stops polling on destroy', () => {
    const f = TestBed.createComponent(ProductDetailComponent);
    f.detectChanges(); vi.advanceTimersByTime(0);
    route.next(convertToParamMap({ slug: 'creatine' }));
    vi.advanceTimersByTime(0);
    expect(service.getStock).toHaveBeenLastCalledWith(2);
    const count = service.getStock.mock.calls.length;
    f.destroy(); vi.advanceTimersByTime(20000);
    expect(service.getStock).toHaveBeenCalledTimes(count);
  });
});
