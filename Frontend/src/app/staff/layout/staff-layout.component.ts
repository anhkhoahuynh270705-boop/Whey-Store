import { IdVisibilityToggleComponent } from '../../shared/sensitive/id-visibility/id-visibility-toggle.component';
import { Component, ChangeDetectorRef, inject } from '@angular/core';
import { RouterOutlet, RouterLink, RouterLinkActive } from '@angular/router';
import { CommonModule } from '@angular/common';
import { PageTransitionDirective } from '../../core/routing/page-transition.directive';
import { responsiveNavigation } from '../../shared/helper/responsive-navigation';
import { AuthService } from '../../core/services/auth.service';
import { ToastComponent } from '../../shared/toast/toast-modal/toast.component';
import { ConfirmDialogComponent } from '../../shared/confirm/confirm-dialog/confirm-dialog.component';

@Component({
  selector: 'app-staff-layout',
  standalone: true,
  imports: [
    IdVisibilityToggleComponent,
    RouterOutlet,
    PageTransitionDirective,
    RouterLink,
    RouterLinkActive,
    CommonModule,
    ToastComponent,
    ConfirmDialogComponent,
  ],
  templateUrl: './staff-layout.component.html',
  styleUrl: './staff-layout.component.scss',
})
export class StaffLayoutComponent {
  auth = inject(AuthService);
  protected cdr = inject(ChangeDetectorRef);
  navigation = responsiveNavigation();
  sidebarOpen = this.navigation.open;

  get displayName(): string {
    return this.auth.fullName?.trim() || this.auth.username?.trim() || 'Nhân viên';
  }

  get avatarInitial(): string {
    return this.displayName.charAt(0).toUpperCase();
  }

  logout(): void {
    this.auth.logout(`${window.location.origin}/login`);
  }

  nav = [
    { label: 'Dashboard', icon: 'fa fa-tachometer-alt', path: '/dashboard' },
    { label: 'Đơn hàng', icon: 'fa fa-clipboard-list', path: '/orders' },
    { label: 'Duyệt thanh toán', icon: 'fa fa-money-check-dollar', path: '/payments' },
    { label: 'Tồn kho', icon: 'fa fa-boxes', path: '/inventory' },
    { label: 'Khách hàng', icon: 'fa fa-user', path: '/customers' },
  ];
}
