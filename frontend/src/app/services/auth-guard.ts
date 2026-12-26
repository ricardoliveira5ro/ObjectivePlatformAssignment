import { inject } from "@angular/core";
import { ActivatedRouteSnapshot, CanActivateFn, Router, RouterStateSnapshot } from "@angular/router";
import { Auth } from "./auth";

export const authGuard = (requiresAuth: boolean, redirectUrl: string): CanActivateFn => {

  return (_route: ActivatedRouteSnapshot, state: RouterStateSnapshot) => {
    const router = inject(Router);
    const auth = inject(Auth);

    if (auth.isLoggedIn() === requiresAuth)
      return true;

    const queryParams = requiresAuth ? { returnUrl: state.url } : {};
    
    return router.createUrlTree([redirectUrl], { queryParams });
  }
}

export const requiresAuth = (redirectUrl = "/login") => authGuard(true, redirectUrl);
export const requiresNoAuth = (redirectUrl = "/explore") => authGuard(false, redirectUrl);