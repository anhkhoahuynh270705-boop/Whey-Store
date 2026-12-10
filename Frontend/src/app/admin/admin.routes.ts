import { Routes } from '@angular/router';
import { roleGuard } from '../core/guards/role.guard';

export const adminRoutes: Routes = [
  {
    path: 'login',
    data: { roles: ['ADMIN'], homePath: '/dashboard', portalName: 'quản trị' },
    loadComponent: () => import('../customer/auth/auth.component').then((m) => m.AuthComponent),
  },
  {
    path: '',
    canActivate: [roleGuard('ADMIN')],
    data: { loginPath: '/login' },
    children: [
      {
        path: 'dashboard',
        loadComponent: () =>
          import('./dashboard/admin-dashboard/admin-dashboard.component').then(
            (m) => m.AdminDashboardComponent,
          ),
      },

      // Products CRUD
      {
        path: 'products',
        loadComponent: () =>
          import('./products/product-list/admin-product-list.component').then(
            (m) => m.AdminProductListComponent,
          ),
      },
      {
        path: 'products/create',
        loadComponent: () =>
          import('./products/product-create/admin-product-create.component').then(
            (m) => m.AdminProductCreateComponent,
          ),
      },
      {
        path: 'products/:id/edit',
        loadComponent: () =>
          import('./products/product-edit/admin-product-edit.component').then(
            (m) => m.AdminProductEditComponent,
          ),
      },
      {
        path: 'products/:id',
        loadComponent: () =>
          import('./products/product-detail/admin-product-detail.component').then(
            (m) => m.AdminProductDetailComponent,
          ),
      },

      // - Orders
      {
        path: 'orders',
        loadComponent: () =>
          import('./orders/order-list/admin-order-list.component').then(
            (m) => m.AdminOrderListComponent,
          ),
      },
      {
        path: 'orders/:id',
        loadComponent: () =>
          import('./orders/order-detail/admin-order-detail.component').then(
            (m) => m.AdminOrderDetailComponent,
          ),
      },

      // - Inventory
      {
        path: 'inventory',
        loadComponent: () =>
          import('./inventory/inventory-list/admin-inventory-list.component').then(
            (m) => m.AdminInventoryListComponent,
          ),
      },

      {
        path: 'branches',
        loadComponent: () =>
          import('./branches/branch-list/admin-branch-list.component').then(
            (m) => m.AdminBranchListComponent,
          ),
      },

      {
        path: 'branches/:id/edit',
        loadComponent: () => import('./branches/branch-edit/admin-branch-edit.component').then(m => m.AdminBranchEditComponent),
      },
      {
        path: 'branches/:id',
        loadComponent: () => import('./branches/branch-detail/admin-branch-detail.component').then(m => m.AdminBranchDetailComponent),
      },

      // - Reports
      {
        path: 'reports',
        loadComponent: () =>
          import('./reports-modal/reports/admin-reports.component').then(
            (m) => m.AdminReportsComponent,
          ),
      },

      // - Users CRUD
      {
        path: 'users',
        loadComponent: () =>
          import('./users-modal/users/admin-users.component').then((m) => m.AdminUsersComponent),
      },
      {
        path: 'users/:id/edit',
        loadComponent: () =>
          import('./users-modal/user-edit/admin-user-edit.component').then(
            (m) => m.AdminUserEditComponent,
          ),
      },
      {
        path: 'users/:id',
        loadComponent: () =>
          import('./users-modal/user-detail/admin-user-detail.component').then(
            (m) => m.AdminUserDetailComponent,
          ),
      },

      { path: '', redirectTo: 'dashboard', pathMatch: 'full' },
    ],
  },
  {
    path: 'unauthorized',
    data: { roles: ['ADMIN'], homePath: '/dashboard', loginPath: '/login' },
    loadComponent: () =>
      import('../customer/unauthorized/unauthorized.component').then(
        (m) => m.UnauthorizedComponent,
      ),
  },
  { path: '**', redirectTo: '/dashboard' },
];
