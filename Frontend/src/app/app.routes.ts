import { Routes } from '@angular/router';
import { customerAuthGuard, customerPortalGuard } from './core/guards/customer-portal.guard';

export const routes: Routes = [
  {
    path: '',
    redirectTo: 'home',
    pathMatch: 'full',
  },
  {
    path: 'home',
    canActivate: [customerPortalGuard],
    loadComponent: () =>
      import('./customer/home-modal/home/home.component').then((m) => m.HomeComponent),
  },
  {
    path: 'products',
    canActivate: [customerPortalGuard],
    loadComponent: () =>
      import('./customer/products/product-list/product-list.component').then(
        (m) => m.ProductListComponent,
      ),
  },
  {
    path: 'products/:slug',
    canActivate: [customerPortalGuard],
    loadComponent: () =>
      import('./customer/products/product-detail/product-detail.component').then(
        (m) => m.ProductDetailComponent,
      ),
  },
  {
    path: 'cart',
    canActivate: [customerPortalGuard],
    loadComponent: () =>
      import('./customer/cart/cart-list/cart.component').then((m) => m.CartComponent),
  },
  {
    path: 'login',
    data: { roles: ['CUSTOMER'], homePath: '/home', portalName: 'khách hàng' },
    loadComponent: () =>
      import('./customer/auth/auth.component').then((m) => m.AuthComponent),
  },
  {
    path: 'register',
    canActivate: [customerPortalGuard],
    loadComponent: () =>
      import('./customer/auth/auth.component').then((m) => m.AuthComponent),
  },
  {
    path: 'checkout',
    canActivate: [customerAuthGuard],
    loadComponent: () =>
      import('./customer/checkout/checkout-modal/checkout.component').then(
        (m) => m.CheckoutComponent,
      ),
  },
  {
    path: 'profile',
    canActivate: [customerAuthGuard],
    canDeactivate: [(component: import('./customer/profile/profile.component').CustomerProfileComponent) => component.canLeave()],
    loadComponent: () => import('./customer/profile/profile.component').then(m => m.CustomerProfileComponent),
  },
  {
    path: 'orders',
    canActivate: [customerAuthGuard],
    loadComponent: () =>
      import('./customer/orders/order-list/order-list.component').then(
        (m) => m.OrderListComponent,
      ),
  },
  {
    path: 'orders/:id/payment',
    canActivate: [customerAuthGuard],
    loadComponent: () => import('./customer/bank_payment/bank-payment/bank-payment.component').then(m => m.BankPaymentComponent),
  },
  {
    path: 'orders/:id',
    canActivate: [customerAuthGuard],
    loadComponent: () =>
      import('./customer/orders/order-detail/order-detail.component').then(
        (m) => m.OrderDetailComponent,
      ),
  },
  {
    path: 'unauthorized',
    canActivate: [customerPortalGuard],
    data: { roles: ['CUSTOMER'], homePath: '/home', loginPath: '/login' },
    loadComponent: () =>
      import('./customer/unauthorized/unauthorized.component').then(
        (m) => m.UnauthorizedComponent,
      ),
  },
  { path: '**', redirectTo: 'home' },
];
