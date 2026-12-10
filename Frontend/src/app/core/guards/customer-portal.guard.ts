import { inject } from '@angular/core';
import { CanActivateFn, Router } from '@angular/router';
import { AuthService } from '../services/auth.service';

/** Allows guest browsing, but keeps ADMIN/STAFF sessions out of the customer storefront. */
export const customerPortalGuard: CanActivateFn = async (_route, state) => {
  const auth = inject(AuthService);
  const router = inject(Router);

  await auth.waitForInit();

  if (auth.isLoggedIn && !auth.isCustomer()) {
    return router.createUrlTree(['/login'], { queryParams: { returnUrl: state.url } });
  }

  return true;
};

/** Requires a customer account for customer data while preserving the requested URL after login. */
export const customerAuthGuard: CanActivateFn = async (_route, state) => {
  const auth = inject(AuthService);
  const router = inject(Router);

  await auth.waitForInit();

  if (auth.isCustomer()) return true;
  if (!auth.isLoggedIn) {
    await auth.login(`${window.location.origin}${state.url}`);
    return false;
  }

  return router.createUrlTree(['/login'], { queryParams: { returnUrl: state.url } });
};
