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
  selector: 'app-admin-layout',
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
  templateUrl: './admin-layout.component.html',
  styleUrl: './admin-layout.component.scss',
})
export class AdminLayoutComponent {
  auth = inject(AuthService);
  protected cdr = inject(ChangeDetectorRef);
  navigation = responsiveNavigation();
  sidebarOpen = this.navigation.open;

  get userInitial(): string {
    const name = this.auth.fullName ?? this.auth.username;
    return name ? name[0].toUpperCase() : 'A';
  }

  logout(): void {
    this.auth.logout(`${window.location.origin}/login`);
  }

  nav = [
    { label: 'Dashboard', icon: 'fa fa-chart-line', path: '/dashboard' },
    { label: 'Sản phẩm', icon: 'fa fa-box-open', path: '/products' },
    { label: 'Đơn hàng', icon: 'fa fa-shopping-cart', path: '/orders' },
    { label: 'Tồn kho', icon: 'fa fa-warehouse', path: '/inventory' },
    { label: 'Chi nhánh', icon: 'fa fa-shop', path: '/branches' },
    { label: 'Báo cáo', icon: 'fa fa-chart-bar', path: '/reports' },
    { label: 'Người dùng', icon: 'fa fa-users', path: '/users' },
  ];
}
