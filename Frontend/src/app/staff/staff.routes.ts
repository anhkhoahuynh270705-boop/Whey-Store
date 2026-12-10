import { Routes } from '@angular/router';
import { roleGuard } from '../core/guards/role.guard';

export const staffRoutes: Routes = [
  {
    path: 'login',
    data: { roles: ['STAFF', 'ADMIN'], homePath: '/dashboard', portalName: 'nhân viên' },
    loadComponent: () => import('../customer/auth/auth.component').then((m) => m.AuthComponent),
  },
  {
    path: '',
    canActivate: [roleGuard('STAFF', 'ADMIN')],
    data: { loginPath: '/login' },
    children: [
      {
        path: 'dashboard',
        loadComponent: () => import('./dashboard/staff-dashboard/staff-dashboard.component').then(m => m.StaffDashboardComponent),
      },
      {
        path: 'orders',
        loadComponent: () => import('./orders/order-list/staff-order-list.component').then(m => m.StaffOrderListComponent),
      },
      {
        path: 'orders/:id',
        loadComponent: () => import('./orders/order-detail/staff-order-detail.component').then(m => m.StaffOrderDetailComponent),
      },
      {
        path: 'payments',
        loadComponent: () => import('./payments/payment-review/staff-payment-review.component').then(m => m.StaffPaymentReviewComponent),
      },
      {
        path: 'inventory',
        loadComponent: () => import('./inventory/inventory-list/staff-inventory-list.component').then(m => m.StaffInventoryListComponent),
      },
      {
        path: 'customers',
        loadComponent: () => import('./customers/customer-list/staff-customer-list.component').then(m => m.StaffCustomerListComponent),
      },
      { path: '', redirectTo: 'dashboard', pathMatch: 'full' },
    ],
  },
  {
    path: 'unauthorized',
    data: { roles: ['STAFF', 'ADMIN'], homePath: '/dashboard', loginPath: '/login' },
    loadComponent: () => import('../customer/unauthorized/unauthorized.component').then(m => m.UnauthorizedComponent),
  },
  { path: '**', redirectTo: '/dashboard' },
];

