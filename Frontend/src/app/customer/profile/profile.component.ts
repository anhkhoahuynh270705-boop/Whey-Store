import { Component, ChangeDetectorRef, DestroyRef, HostListener, inject } from '@angular/core';
import { CommonModule } from '@angular/common';
import { RouterLink } from '@angular/router';
import { FormBuilder, ReactiveFormsModule, Validators } from '@angular/forms';
import { takeUntilDestroyed } from '@angular/core/rxjs-interop';
import { AuthService } from '../../core/services/auth.service';
import { ToastService } from '../../shared/toast/service/toast.service';
import { ConfirmDialogService } from '../../shared/confirm/service/confirm-dialog.service';
import { OrdersService } from '../orders/service/orders.service';
import { Order } from '../orders/model/order.model';
import { statusClass, statusLabel } from '../../shared/helper/order-list.helper';

@Component({
  selector: 'app-customer-profile',
  standalone: true,
  imports: [CommonModule, RouterLink, ReactiveFormsModule],
  templateUrl: './profile.component.html',
  styleUrl: './profile.component.scss',
})
export class CustomerProfileComponent {
  get membershipTarget(): number {
    const member = this.auth.membership();
    return Math.max(0, member?.lifetimePoints ?? 0) + Math.max(0, member?.pointsToNextTier ?? 0);
  }

  get membershipProgress(): number {
    const member = this.auth.membership();
    if (!member) return 0;
    if (!member.nextTier) return 100;
    return this.membershipTarget > 0
      ? Math.min(100, Math.max(0, member.lifetimePoints / this.membershipTarget * 100))
      : 0;
  }
  readonly auth = inject(AuthService);
  private readonly fb = inject(FormBuilder);
  private readonly toast = inject(ToastService);
  private readonly confirm = inject(ConfirmDialogService);
  private readonly ordersService = inject(OrdersService);
  private readonly destroyRef = inject(DestroyRef);
  private readonly cdr = inject(ChangeDetectorRef);
  readonly statusClass = statusClass;
  readonly statusLabel = statusLabel;
  editingProfile = false;
  savingProfile = false;
  savingAvatar = false;
  sendingEmailCode = false;
  verifyingEmailCode = false;
  showEmailCodeForm = false;
  emailVerificationCode = '';
  loading = true;
  loadError = false;
  ordersLoading = true;
  ordersError = false;
  orders: Order[] = [];
  totalOrders = 0;
  profileForm = this.fb.nonNullable.group({
    fullName: ['', [Validators.required, Validators.pattern(/\S.*\S/), Validators.maxLength(100)]],
    email: ['', [Validators.required, Validators.email, Validators.maxLength(254)]],
    phone: ['', [Validators.pattern(/^\+?(?=(?:[^0-9]*[0-9]){9,15}[^0-9]*$)[0-9 ()-]{9,20}$/)]],
    address: ['', Validators.maxLength(500)],
  });
  constructor() {
    this.load();
    this.loadOrders();
  }
  get displayName(): string {
    return this.auth.fullName || this.auth.username || 'Khách hàng';
  }
  get avatarInitial(): string {
    return this.displayName.trim().charAt(0).toUpperCase();
  }
  get completion(): number {
    return (
      [this.auth.fullName, this.auth.email, this.auth.phone, this.auth.address].filter(
        (value) => !!value?.trim(),
      ).length * 25
    );
  }
  load(): void {
    this.loading = true;
    this.loadError = false;
    this.auth
      .loadProfile()
      .pipe(takeUntilDestroyed(this.destroyRef))
      .subscribe((profile) => {
        this.loading = false;
        this.loadError = !profile;
        this.cdr.markForCheck();
      });
    this.auth
      .loadMembership()
      .pipe(takeUntilDestroyed(this.destroyRef))
      .subscribe(() => this.cdr.markForCheck());
  }
  loadOrders(): void {
    this.ordersLoading = true;
    this.ordersError = false;
    this.ordersService
      .getOrders(0, 3, 'createdAt,desc')
      .pipe(takeUntilDestroyed(this.destroyRef))
      .subscribe({
        next: (page) => {
          this.orders = page.content;
          this.totalOrders = page.totalElements;
          this.ordersLoading = false;
          this.cdr.markForCheck();
        },
        error: () => {
          this.ordersLoading = false;
          this.ordersError = true;
          this.cdr.markForCheck();
        },
      });
  }
  canLeave(): boolean | Promise<boolean> {
    if (this.savingProfile || this.savingAvatar) return false;
    if (!this.editingProfile || !this.profileForm.dirty) return true;
    return this.confirm.open({
      title: 'Rời trang tài khoản?',
      message: 'Bạn có thay đổi chưa lưu. Rời trang sẽ bỏ các thay đổi này.',
      confirmLabel: 'Rời trang',
      cancelLabel: 'Tiếp tục chỉnh sửa',
      variant: 'warning',
    });
  }
  async logout(): Promise<void> {
    if (await this.canLeave()) this.auth.logout();
  }
  @HostListener('window:beforeunload', ['$event'])
  beforeUnload(event: BeforeUnloadEvent): void {
    if (
      this.savingProfile ||
      this.savingAvatar ||
      (this.editingProfile && this.profileForm.dirty)
    ) {
      event.preventDefault();
      event.returnValue = '';
    }
  }
  startEditProfile(): void {
    this.profileForm.reset({
      fullName: this.auth.fullName ?? '',
      email: this.auth.email ?? '',
      phone: this.auth.phone ?? '',
      address: this.auth.address ?? '',
    });
    this.editingProfile = true;
  }

  onAvatarFileSelected(event: Event): void {
    const input = event.target as HTMLInputElement;
    const file = input.files?.[0];
    input.value = '';
    if (!file || this.savingAvatar || this.savingProfile) return;
    if (file.size > 5 * 1024 * 1024) {
      this.toast.error('Vui lòng chọn ảnh tối đa 5 MB');
      return;
    }
    if (!['image/jpeg', 'image/png', 'image/webp'].includes(file.type)) {
      this.toast.error('Vui lòng chọn tệp hình ảnh hợp lệ');
      return;
    }

    this.savingAvatar = true;
    const reader = new FileReader();
    reader.onerror = () => {
      this.savingAvatar = false;
      this.toast.error('Không thể đọc tệp ảnh');
      this.cdr.markForCheck();
    };
    reader.onload = () => {
      const img = new Image();
      img.onerror = () => {
        this.savingAvatar = false;
        this.toast.error('Không thể xử lý tệp ảnh');
        this.cdr.markForCheck();
      };
      img.onload = () => {
        const maxSide = 256;
        const scale = Math.min(1, maxSide / Math.max(img.width, img.height));
        const w = Math.max(1, Math.round(img.width * scale));
        const h = Math.max(1, Math.round(img.height * scale));
        const canvas = document.createElement('canvas');
        canvas.width = w;
        canvas.height = h;
        const ctx = canvas.getContext('2d');
        const dataUrl = ctx
          ? (ctx.drawImage(img, 0, 0, w, h), canvas.toDataURL('image/jpeg', 0.85))
          : (reader.result as string);

        this.auth
          .updateProfile({
            fullName: this.auth.fullName ?? this.displayName,
            email: this.auth.email ?? '',
            phone: this.auth.phone ?? '',
            address: this.auth.address ?? '',
            avatarUrl: dataUrl,
          })
          .pipe(takeUntilDestroyed(this.destroyRef))
          .subscribe({
            next: () => {
              this.savingAvatar = false;
              this.toast.success('Cập nhật ảnh đại diện thành công!');
              this.cdr.markForCheck();
            },
            error: (error) => {
              this.toast.error(
                error?.error?.message || 'Không thể cập nhật tài khoản. Vui lòng thử lại.',
              );
              this.savingAvatar = false;
              this.cdr.markForCheck();
            },
          });
      };
      img.src = reader.result as string;
    };
    reader.readAsDataURL(file);
  }

  cancelEditProfile(): void {
    this.editingProfile = false;
  }

  saveProfile(): void {
    if (this.profileForm.invalid || this.savingProfile || this.savingAvatar) {
      this.profileForm.markAllAsTouched();
      return;
    }
    this.savingProfile = true;
    const v = this.profileForm.value;
    this.auth
      .updateProfile({
        fullName: (v.fullName ?? '').trim(),
        email: (v.email ?? '').trim(),
        phone: (v.phone ?? '').trim(),
        address: (v.address ?? '').trim(),
      })
      .pipe(takeUntilDestroyed(this.destroyRef))
      .subscribe({
        next: () => {
          this.savingProfile = false;
          this.editingProfile = false;
          this.profileForm.markAsPristine();
          this.showEmailCodeForm = false;
          this.emailVerificationCode = '';
          this.toast.success('Cập nhật thông tin tài khoản thành công!');
          this.cdr.markForCheck();
        },
        error: (error) => {
          this.toast.error(
            error?.error?.message || 'Không thể cập nhật tài khoản. Vui lòng thử lại.',
          );
          this.savingProfile = false;
          this.cdr.markForCheck();
        },
      });
  }

  sendEmailVerificationCode(): void {
    if (this.sendingEmailCode || this.auth.emailVerified) return;
    this.sendingEmailCode = true;
    this.auth
      .sendEmailVerificationCode()
      .pipe(takeUntilDestroyed(this.destroyRef))
      .subscribe({
        next: (response) => {
          this.sendingEmailCode = false;
          this.showEmailCodeForm = true;
          this.toast.success(response.message || 'Mã xác thực đã được gửi đến email của bạn');
          this.cdr.markForCheck();
        },
        error: (error) => {
          this.sendingEmailCode = false;
          this.toast.error(error?.error?.message || 'Không thể gửi mã xác thực. Vui lòng thử lại.');
          this.cdr.markForCheck();
        },
      });
  }

  onVerificationCodeInput(event: Event): void {
    const input = event.target as HTMLInputElement;
    this.emailVerificationCode = input.value.replace(/\D/g, '').slice(0, 6);
    input.value = this.emailVerificationCode;
  }

  verifyEmailCode(): void {
    const code = this.emailVerificationCode.trim();
    if (this.verifyingEmailCode || !/^\d{6}$/.test(code)) {
      this.toast.error('Vui lòng nhập mã xác thực gồm 6 chữ số');
      return;
    }
    this.verifyingEmailCode = true;
    this.auth
      .verifyEmailCode(code)
      .pipe(takeUntilDestroyed(this.destroyRef))
      .subscribe({
        next: (response) => {
          this.verifyingEmailCode = false;
          this.showEmailCodeForm = false;
          this.emailVerificationCode = '';
          this.toast.success(response.message || 'Email đã được xác thực thành công');
          this.cdr.markForCheck();
        },
        error: (error) => {
          this.verifyingEmailCode = false;
          this.toast.error(error?.error?.message || 'Mã xác thực không hợp lệ hoặc đã hết hạn');
          this.cdr.markForCheck();
        },
      });
  }
}
