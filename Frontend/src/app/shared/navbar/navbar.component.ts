import { Component, ChangeDetectorRef, ElementRef, HostListener, inject } from '@angular/core';
import { Router, RouterLink, RouterLinkActive } from '@angular/router';
import { CommonModule } from '@angular/common';
import { FormBuilder, ReactiveFormsModule, Validators } from '@angular/forms';
import { AuthService } from '../../core/services/auth.service';
import { CartService } from '../../customer/cart/service/cart.service';
import { NotificationService } from '../../core/services/notification.service';
import { NotificationItem } from '../../core/models/notification.model';
import { ToastService } from '../toast/service/toast.service';

@Component({
  selector: 'app-navbar',
  standalone: true,
  imports: [RouterLink, RouterLinkActive, CommonModule, ReactiveFormsModule],
  templateUrl: './navbar.component.html',
  styleUrl: './navbar.component.scss',
})
export class NavbarComponent {
  mobileOpen = false;
  scrolled = false;
  profileOpen = false;
  editingProfile = false;
  savingProfile = false;
  savingAvatar = false;
  sendingEmailCode = false;
  verifyingEmailCode = false;
  showEmailCodeForm = false;
  emailVerificationCode = '';
  protected cdr = inject(ChangeDetectorRef);
  private elementRef = inject(ElementRef);
  private router = inject(Router);
  private fb = inject(FormBuilder);
  private toast = inject(ToastService);

  profileForm = this.fb.group({
    fullName: ['', [Validators.required, Validators.minLength(2)]],
    email: ['', [Validators.required, Validators.email]],
    phone: [''],
    address: [''],
  });

  constructor(
    public auth: AuthService,
    public cart: CartService,
    public notificationService: NotificationService,
  ) {}

  get cartCount(): number {
    return this.cart.totalQuantity;
  }

  get displayName(): string {
    return this.auth.fullName || this.auth.username || 'Khách hàng';
  }

  get avatarInitial(): string {
    const name = this.displayName.trim();
    return name ? name.charAt(0).toUpperCase() : 'U';
  }

  get roleLabels(): string[] {
    const map: Record<string, string> = {
      CUSTOMER: 'Khách hàng',
      STAFF: 'Nhân viên',
      ADMIN: 'Quản trị viên',
    };
    const filtered = this.auth.roles.filter((r) => r in map).map((r) => map[r]);
    return filtered.length > 0 ? filtered : ['Khách hàng'];
  }

  toggleMobile(): void {
    this.mobileOpen = !this.mobileOpen;
  }

  toggleProfileDrawer(event: MouseEvent): void {
    event.stopPropagation();
    this.notificationService.closeDropdown();
    this.profileOpen = !this.profileOpen;
    if (this.profileOpen) {
      this.editingProfile = false;
      if (!this.auth.profile()) {
        this.auth.loadProfile().subscribe(() => this.cdr.markForCheck());
      }
      this.auth.loadMembership().subscribe(() => this.cdr.markForCheck());
    }
  }

  closeProfileDrawer(): void {
    this.profileOpen = false;
    this.editingProfile = false;
  }

  startEditProfile(): void {
    this.profileForm.patchValue({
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
    if (!file || this.savingAvatar) return;
    if (!file.type.startsWith('image/')) {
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
          .subscribe({
            next: () => {
              this.savingAvatar = false;
              this.toast.success('Cập nhật ảnh đại diện thành công!');
              this.cdr.markForCheck();
            },
            error: () => {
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
    if (this.profileForm.invalid || this.savingProfile) {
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
      .subscribe({
        next: () => {
          this.savingProfile = false;
          this.editingProfile = false;
          this.toast.success('Cập nhật thông tin tài khoản thành công!');
          this.cdr.markForCheck();
        },
        error: () => {
          this.savingProfile = false;
          this.cdr.markForCheck();
        },
      });
  }

  sendEmailVerificationCode(): void {
    if (this.sendingEmailCode || this.auth.emailVerified) return;
    this.sendingEmailCode = true;
    this.auth.sendEmailVerificationCode().subscribe({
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
    this.auth.verifyEmailCode(code).subscribe({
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

  navigateFromProfile(path: string): void {
    this.profileOpen = false;
    this.mobileOpen = false;
    this.router.navigateByUrl(path);
  }

  toggleNotifications(event: MouseEvent): void {
    event.stopPropagation();
    this.profileOpen = false;
    this.notificationService.toggleDropdown();
  }

  onNotificationClick(item: NotificationItem): void {
    if (!item.read) {
      this.notificationService.markAsRead(item.id);
    }
    this.notificationService.closeDropdown();
    if (item.linkUrl) {
      this.router.navigateByUrl(item.linkUrl);
    }
  }

  markAllNotificationsRead(event: MouseEvent): void {
    event.stopPropagation();
    this.notificationService.markAllAsRead();
  }

  @HostListener('document:click', ['$event'])
  onDocumentClick(event: MouseEvent): void {
    if (!this.elementRef.nativeElement.contains(event.target)) {
      this.notificationService.closeDropdown();
    }
  }

  @HostListener('document:keydown.escape')
  onEscapeKey(): void {
    this.profileOpen = false;
    this.notificationService.closeDropdown();
  }

  @HostListener('window:scroll')
  onScroll(): void {
    this.scrolled = window.scrollY > 20;
  }
}
