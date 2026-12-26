import { HttpErrorResponse, HttpHandlerFn, HttpInterceptorFn, HttpRequest } from "@angular/common/http";
import { inject } from "@angular/core";
import { Auth } from "./auth";
import { Router } from "@angular/router";
import { catchError, throwError } from "rxjs";

export const authInterceptor: HttpInterceptorFn = (req: HttpRequest<unknown>, next: HttpHandlerFn) => {

  const auth = inject(Auth);
  const router = inject(Router);

  if (req.headers.has('Authorization'))
    return next(req);

  const authHeader = sessionStorage.getItem("authHeader");

  if (authHeader)
    req = req.clone({ setHeaders: { Authorization: authHeader } })

  return next(req).pipe(
    catchError((error: HttpErrorResponse) => {
      if (error.status === 401) {
        auth.logout();
        router.navigate(["/login"]);
      }

      return throwError(() => error);
    })
  );
}