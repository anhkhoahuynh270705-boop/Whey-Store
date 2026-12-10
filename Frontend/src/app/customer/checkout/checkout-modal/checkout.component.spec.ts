import { TestBed } from '@angular/core/testing';
import { Router } from '@angular/router';
import { of } from 'rxjs';
import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest';
import { CheckoutComponent } from './checkout.component';
import { CheckoutService } from '../service/checkout.service';
import { CartService } from '../../cart/service/cart.service';
import { VnpayService } from '../../orders/service/vnpay.service';
import { AuthService } from '../../../core/services/auth.service';
import { ToastService } from '../../../shared/toast/service/toast.service';
import { CartDto } from '../../cart/model/cart.model';

describe('checkout submit form', () => {
  const cart: CartDto = { cartOwner: 'customer', items: [{ productId: 1, name: 'Whey', price: 100000, salePrice: null, quantity: 1, imageUrl: null }], totalAmount: 100000, totalQuantity: 1 };
  const checkout = { submit: vi.fn() };
  const toast = { error: vi.fn(), success: vi.fn() };
  beforeEach(() => {
    vi.resetAllMocks();
    TestBed.configureTestingModule({ providers: [
      { provide: CheckoutService, useValue: checkout },
      { provide: CartService, useValue: { cart$: of(cart), loadCart: vi.fn() } },
      { provide: VnpayService, useValue: {} },
      { provide: AuthService, useValue: { isLoggedIn: false, membership: () => null } },
      { provide: ToastService, useValue: toast },
      { provide: Router, useValue: { navigate: vi.fn() } },
    ] });
  });
  afterEach(() => TestBed.resetTestingModule());
  function setup() {
    const fixture = TestBed.createComponent(CheckoutComponent);
    fixture.detectChanges();
    return fixture;
  }
  it('renders every required address field and explains invalid submission', async () => {
    const fixture = setup();
    expect(fixture.nativeElement.querySelector('[formControlName="city"]')).not.toBeNull();
    expect(fixture.nativeElement.querySelector('.btn-submit').disabled).toBe(false);
    await fixture.componentInstance.onSubmit(cart);
    fixture.detectChanges();
    expect(fixture.componentInstance.form.controls.city.touched).toBe(true);
    expect(fixture.nativeElement.textContent).toContain('Vui lòng nhập tỉnh / thành phố');
    expect(checkout.submit).not.toHaveBeenCalled();
  });
  it('submits valid displayed fields and releases the button after a request error', async () => {
    const fixture = setup();
    const component = fixture.componentInstance;
    component.form.patchValue({ fullName: 'Customer', phone: '0912345678', addressLine: '123 Street', city: 'HCM', ward: 'Ward' });
    checkout.submit.mockRejectedValue(new Error('Test request failure'));
    await component.onSubmit(cart);
    expect(checkout.submit).toHaveBeenCalledWith('customer', expect.objectContaining({ shippingAddress: expect.objectContaining({ city: 'HCM', ward: 'Ward' }), paymentMethod: 'COD' }));
    expect(component.submitting).toBe(false);
  });
  it('does not submit another request while one is pending', async () => {
    const component = setup().componentInstance;
    component.submitting = true;
    await component.onSubmit(cart);
    expect(checkout.submit).not.toHaveBeenCalled();
  });
  it('rejects an empty cart even with a valid form', async () => {
    const component = setup().componentInstance;
    component.form.patchValue({ fullName: 'Customer', phone: '0912345678', addressLine: '123 Street', city: 'HCM' });
    await component.onSubmit({ ...cart, items: [] });
    expect(checkout.submit).not.toHaveBeenCalled();
    expect(toast.error).toHaveBeenCalledWith(expect.stringContaining('Giỏ hàng đang trống'));
  });
});
