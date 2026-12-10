import { TestBed } from '@angular/core/testing';
import { provideRouter } from '@angular/router';
import { of, Subject, throwError } from 'rxjs';
import { signal } from '@angular/core';
import { describe, it, expect, beforeEach, vi } from 'vitest';
import { CustomerProfileComponent } from './profile.component';
import { AuthService } from '../../core/services/auth.service';
import { OrdersService } from '../orders/service/orders.service';
import { ToastService } from '../../shared/toast/service/toast.service';
import { ConfirmDialogService } from '../../shared/confirm/service/confirm-dialog.service';

describe('Customer profile', () => {
  const user = {fullName: 'Nguyen An', email: 'an@example.com', phone: '0912345678', address: 'Ha Noi'};
  let auth: any;
  let confirm: any;
  let orders: any;
  beforeEach(() => {
    auth = {...user, username: 'an', emailVerified: false, membership: signal(null),
      loadProfile: vi.fn(() => of(user)), loadMembership: vi.fn(() => of(null)),
      updateProfile: vi.fn(() => of(user)), sendEmailVerificationCode: vi.fn(() => of({})),
      verifyEmailCode: vi.fn(() => of({})), logout: vi.fn()};
    confirm = {open: vi.fn(() => Promise.resolve(false))};
    orders = {getOrders: vi.fn(() => of({content: [], totalElements: 0}))};
    TestBed.configureTestingModule({imports: [CustomerProfileComponent], providers: [provideRouter([]),
      {provide: AuthService, useValue: auth}, {provide: OrdersService, useValue: orders},
      {provide: ToastService, useValue: {success: vi.fn(), error: vi.fn()}},
      {provide: ConfirmDialogService, useValue: confirm}]});
  });
  function create() { const fixture = TestBed.createComponent(CustomerProfileComponent); fixture.detectChanges(); return fixture; }
  it('loads newest orders and opens an editable profile', () => {
    const fixture = create();
    expect(orders.getOrders).toHaveBeenCalledWith(0, 3, 'createdAt,desc');
    const edit = Array.from(fixture.nativeElement.querySelectorAll('button')) as HTMLButtonElement[];
    edit.find(button => button.textContent?.includes('Ch\u1ec9nh s\u1eeda'))!.click(); fixture.detectChanges();
    expect(fixture.nativeElement.querySelector('#profile-name').value).toBe(user.fullName);
  });
  it('rejects whitespace name and invalid phone without calling update', () => {
    const component = create().componentInstance; component.startEditProfile();
    component.profileForm.patchValue({fullName: '   ', phone: '---------'});
    component.saveProfile(); expect(auth.updateProfile).not.toHaveBeenCalled();
  });
  it('prevents duplicate saves and preserves edits after server error', () => {
    const pending = new Subject(); auth.updateProfile.mockReturnValue(pending);
    const component = create().componentInstance; component.startEditProfile();
    component.profileForm.patchValue({address: '  New address  '}); component.profileForm.markAsDirty();
    component.saveProfile(); component.saveProfile();
    expect(auth.updateProfile).toHaveBeenCalledTimes(1);
    expect(auth.updateProfile).toHaveBeenCalledWith({...user, address: 'New address'});
    expect(component.canLeave()).toBe(false);
    pending.error({error: {message: 'Update failed'}});
    expect(component.savingProfile).toBe(false); expect(component.editingProfile).toBe(true);
    expect(component.profileForm.controls.address.value).toBe('  New address  ');
  });
  it('asks before leaving unsaved edits and does not log out if cancelled', async () => {
    const component = create().componentInstance; component.startEditProfile(); component.profileForm.markAsDirty();
    await component.logout(); expect(confirm.open).toHaveBeenCalled(); expect(auth.logout).not.toHaveBeenCalled();
  });
  it('validates verification code and clears it after success', () => {
    const component = create().componentInstance;
    component.emailVerificationCode = '12'; component.verifyEmailCode(); expect(auth.verifyEmailCode).not.toHaveBeenCalled();
    component.emailVerificationCode = '123456'; component.verifyEmailCode();
    expect(auth.verifyEmailCode).toHaveBeenCalledWith('123456'); expect(component.emailVerificationCode).toBe('');
  });
  it('offers retry for failed orders independently of profile', () => {
    orders.getOrders.mockReturnValue(throwError(() => new Error('offline')));
    const fixture = create(); expect(fixture.componentInstance.ordersError).toBe(true);
    expect(fixture.nativeElement.textContent).toContain('Kh\u00f4ng t\u1ea3i \u0111\u01b0\u1ee3c \u0111\u01a1n h\u00e0ng');
    expect(fixture.nativeElement.textContent).toContain(user.fullName);
  });
});
