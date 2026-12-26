import { inject } from '@angular/core';
import { CanActivateFn, Router } from '@angular/router';
import { AuthService } from '../services/auth.service';

export const roleGuard = (requiredRole: string): CanActivateFn => {
  return () => {
    const authService = inject(AuthService);
    const router = inject(Router);
    if (!authService.isAuthenticated()) {
      authService.login();
      return false;
    }
    if (!authService.hasRole(requiredRole)) {
      router.navigate(['/']);
      return false;
    }
    return true;
  };
};
