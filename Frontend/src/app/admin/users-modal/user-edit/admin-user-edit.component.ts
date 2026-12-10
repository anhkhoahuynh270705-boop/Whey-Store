import { Component, ChangeDetectorRef, inject, OnInit } from '@angular/core';
import { ActivatedRoute, Router } from '@angular/router';
import { CommonModule } from '@angular/common';
import { FormBuilder, ReactiveFormsModule, Validators } from '@angular/forms';
import { AdminUsersService } from '../service/users.service';
import { ToastService } from '../../../shared/toast/service/toast.service';
import { UserAccount } from '../model/users.model';

@Component({
  selector: 'app-admin-user-edit',
  standalone: true,
  imports: [CommonModule, ReactiveFormsModule],
  templateUrl: './admin-user-edit.component.html',
  styleUrl: './admin-user-edit.component.scss',
})
export class AdminUserEditComponent implements OnInit {
  user: UserAccount | null = null;
  loading = true;
  saving = false;
  showPasswordModal = false;
  showPassword = false;
  showConfirmPassword = false;

  private route = inject(ActivatedRoute);
  private router = inject(Router);
  private usersService = inject(AdminUsersService);
  private toast = inject(ToastService);
  private fb = inject(FormBuilder);
  protected cdr = inject(ChangeDetectorRef);

  editForm = this.fb.nonNullable.group({
    fullName: ['', [Validators.required, Validators.minLength(2)]],
    email: ['', [Validators.required, Validators.email]],
    phone: [''],
    address: ['', Validators.maxLength(1000)],
    role: ['STAFF' as 'ADMIN' | 'STAFF' | 'CUSTOMER', Validators.required],
  });

  passwordForm = this.fb.nonNullable.group(
    {
      newPassword: ['', [Validators.required, Validators.minLength(6)]],
      confirmPassword: ['', Validators.required],
    },
    { validators: this.passwordMatchValidator },
  );

  ngOnInit(): void {
    const id = this.route.snapshot.paramMap.get('id') ?? '';
    this.usersService.getUserById(id).subscribe({
      next: (u) => {
        this.user = u;
        this.editForm.patchValue({
          fullName: u.fullName,
          email: u.email,
          phone: u.phoneNumber ?? u.phone ?? '',
          address: u.address ?? '',
          role: u.role,
        });
        this.loading = false;
        this.cdr.markForCheck();
      },
      error: () => {
        this.loading = false;
        this.toast.error('Không thể tải thông tin người dùng!');
        this.cdr.markForCheck();
      },
    });
  }

  private passwordMatchValidator(group: { get: (k: string) => { value: string } | null }) {
    const pw = group.get('newPassword')?.value ?? '';
    const cpw = group.get('confirmPassword')?.value ?? '';
    return pw && cpw && pw !== cpw ? { mismatch: true } : null;
  }

  save(): void {
    if (this.saving) return;
    if (this.editForm.invalid) {
      this.editForm.markAllAsTouched();
      this.toast.warning('Vui lòng kiểm tra lại các thông tin bắt buộc!');
      return;
    }
    if (!this.user) return;
    this.saving = true;
    const v = this.editForm.getRawValue();
    this.usersService
      .updateUser(this.user.id, {
        fullName: v.fullName.trim(),
        email: v.email.trim(),
        phone: v.phone?.trim() || undefined,
        role: v.role,
        address: v.address.trim(),
      })
      .subscribe({
        next: (updated) => {
          this.user = updated;
          this.saving = false;
          this.toast.success('Đã cập nhật thông tin tài khoản thành công!');
          this.router.navigate(['/users', this.user!.id]);
        },
        error: (error) => {
          this.saving = false;
          this.toast.error(typeof error.error?.message === 'string' ? error.error.message : 'Không thể cập nhật tài khoản!');
          this.cdr.markForCheck();
        },
      });
  }

  openPasswordModal(): void {
    this.passwordForm.reset();
    this.showPassword = false;
    this.showConfirmPassword = false;
    this.showPasswordModal = true;
  }

  closePasswordModal(): void {
    this.showPasswordModal = false;
  }

  submitPasswordChange(): void {
    if (this.passwordForm.invalid) {
      this.passwordForm.markAllAsTouched();
      if (this.passwordForm.errors?.['mismatch']) {
        this.toast.warning('Mật khẩu xác nhận không khớp!');
      } else {
        this.toast.warning('Vui lòng nhập mật khẩu hợp lệ (tối thiểu 6 ký tự)!');
      }
      return;
    }
    if (!this.user) return;
    const { newPassword } = this.passwordForm.getRawValue();
    this.usersService.changePassword(this.user.id, newPassword).subscribe({
      next: () => {
        this.toast.success('Đã đổi mật khẩu thành công!');
        this.showPasswordModal = false;
      },
      error: () => {
        this.toast.error('Không thể đổi mật khẩu!');
      },
    });
  }

  goBack(): void {
    if (this.user) this.router.navigate(['/users', this.user.id]);
    else this.router.navigate(['/users']);
  }

  getRoleLabel(role: string): string {
    switch (role) {
      case 'ADMIN':
        return 'Quản trị viên';
      case 'STAFF':
        return 'Nhân viên';
      case 'CUSTOMER':
        return 'Khách hàng';
      default:
        return role;
    }
  }

  hasError(field: string, error: string): boolean {
    const ctrl = this.editForm.get(field);
    return !!(ctrl && ctrl.touched && ctrl.hasError(error));
  }

  hasPasswordError(field: string, error: string): boolean {
    const ctrl = this.passwordForm.get(field);
    return !!(ctrl && ctrl.touched && ctrl.hasError(error));
  }
}
