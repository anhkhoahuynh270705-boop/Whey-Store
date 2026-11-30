import { TechnicalIdDirective } from '../../../shared/sensitive/id-visibility/technical-id.directive';
import { Component, ChangeDetectorRef, inject, OnInit } from '@angular/core';
import { ActivatedRoute, Router } from '@angular/router';
import { CommonModule } from '@angular/common';
import { AdminUsersService } from '../service/users.service';
import { ToastService } from '../../../shared/toast/service/toast.service';
import { ConfirmDialogService } from '../../../shared/confirm/service/confirm-dialog.service';
import { UserAccount } from '../model/users.model';
import { formatDate } from '../../../shared/helper/format.helper';

@Component({
  selector: 'app-admin-user-detail',
  standalone: true,
  imports: [TechnicalIdDirective, CommonModule],
  templateUrl: './admin-user-detail.component.html',
  styleUrl: './admin-user-detail.component.scss',
})
export class AdminUserDetailComponent implements OnInit {
  readonly formatDate = formatDate;
  user: UserAccount | null = null;
  loading = true;
  processing = false;

  private route = inject(ActivatedRoute);
  private router = inject(Router);
  private usersService = inject(AdminUsersService);
  private toast = inject(ToastService);
  private confirm = inject(ConfirmDialogService);
  protected cdr = inject(ChangeDetectorRef);

  ngOnInit(): void {
    const id = this.route.snapshot.paramMap.get('id') ?? '';
    this.usersService.getUserById(id).subscribe({
      next: (u) => {
        this.user = u;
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

  goBack(): void {
    this.router.navigate(['/users']);
  }

  goEdit(): void {
    if (this.user) this.router.navigate(['/users', this.user.id, 'edit']);
  }

  toggleStatus(): void {
    if (!this.user || this.processing) return;
    const action = this.user.status === 'ACTIVE' ? 'khóa' : 'kích hoạt';
    this.confirm
      .open({
        title: `Xác nhận ${action} tài khoản`,
        message: `Bạn có chắc muốn ${action} tài khoản "<strong>${this.user.username}</strong>" không?`,
        confirmLabel: action.charAt(0).toUpperCase() + action.slice(1),
        variant: this.user.status === 'ACTIVE' ? 'danger' : 'success',
      })
      .then((confirmed) => {
        if (!confirmed || !this.user) return;
        this.processing = true;
        this.usersService.toggleStatus(this.user.id).subscribe({
          next: (updated) => {
            this.user = updated;
            this.processing = false;
            const label = updated.status === 'ACTIVE' ? 'Kích hoạt' : 'Khóa';
            this.toast.success(`Đã ${label} tài khoản thành công!`);
            this.cdr.markForCheck();
          },
          error: () => {
            this.processing = false;
            this.toast.error('Lỗi khi cập nhật trạng thái!');
            this.cdr.markForCheck();
          },
        });
      });
  }

  deleteUser(): void {
    if (!this.user || this.processing) return;
    this.confirm
      .open({
        title: 'Xóa tài khoản',
        message: `Bạn có chắc muốn xóa vĩnh viễn tài khoản "<strong>${this.user.username}</strong>"? Hành động này không thể hoàn tác.`,
        confirmLabel: 'Xóa vĩnh viễn',
        variant: 'danger',
      })
      .then((confirmed) => {
        if (!confirmed || !this.user) return;
        this.processing = true;
        this.usersService.deleteUser(this.user.id).subscribe({
          next: () => {
            this.toast.success('Đã xóa tài khoản thành công!');
            this.router.navigate(['/users']);
          },
          error: () => {
            this.processing = false;
            this.toast.error('Không thể xóa tài khoản!');
            this.cdr.markForCheck();
          },
        });
      });
  }

  getRoleBadgeClass(role: string): string {
    switch (role) {
      case 'ADMIN':
        return 'role-badge role-admin';
      case 'STAFF':
        return 'role-badge role-staff';
      case 'CUSTOMER':
        return 'role-badge role-customer';
      default:
        return 'role-badge';
    }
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

  getRoleIcon(role: string): string {
    switch (role) {
      case 'ADMIN':
        return 'fas fa-shield-alt';
      case 'STAFF':
        return 'fas fa-user-tie';
      default:
        return 'fas fa-user';
    }
  }
}
