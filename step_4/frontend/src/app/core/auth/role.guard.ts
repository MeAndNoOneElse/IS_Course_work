import { inject } from '@angular/core';
import { CanActivateFn, Router } from '@angular/router';

import type { Role } from '@models/enums';

import { AuthService } from './auth.service';
import { SessionService } from './session.service';

export function roleGuard(roles: readonly Role[]): CanActivateFn {
  return async (_route, state) => {
    const auth = inject(AuthService);
    const session = inject(SessionService);
    const router = inject(Router);

    await auth.restoreSession();

    const user = session.user();
    if (!session.isAuthenticated() || !user) {
      return router.createUrlTree(['/login'], { queryParams: { returnUrl: state.url } });
    }

    if (roles.includes(user.role)) {
      return true;
    }

    const clientRoute = roles.includes('CLIENT');
    if (clientRoute && user.role !== 'CLIENT') {
      return router.createUrlTree(['/app']);
    }
    if (!clientRoute && user.role === 'CLIENT') {
      return router.createUrlTree(['/my/bookings']);
    }
    return router.createUrlTree(['/forbidden']);
  };
}
