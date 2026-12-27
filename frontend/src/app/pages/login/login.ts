import { Component, inject, signal } from '@angular/core';
import { form, FormField, FormRoot } from '@angular/forms/signals';
import { Auth } from '../../services/auth/auth';
import { ActivatedRoute, Router } from '@angular/router';
import { HttpErrorResponse } from '@angular/common/http';

@Component({
  imports: [FormRoot, FormField],
  selector: 'app-login',
  styleUrl: './login.css',
  templateUrl: './login.html',
})
export class Login {

  private readonly auth = inject(Auth);
  private readonly activeRoute = inject(ActivatedRoute);
  private readonly router = inject(Router);

  readonly errorMessage = signal(''); 

  private readonly loginModel = signal({ username: '', password: '' });
  readonly loginForm = form(this.loginModel, {
    submission: {
      action: async () => {
        this.errorMessage.set('');
        const { username, password } = this.loginModel();

        try {
          await this.auth.getCurrentUser(username, password);
        } catch (error) {
          const message = error instanceof HttpErrorResponse && error.status === 401 ?
            'Invalid Credentials' : 'Internal Server Error';
          
          this.errorMessage.set(message);

          return;
        }

        const returnUrl = this.activeRoute.snapshot.queryParamMap.get('returnUrl');
        await this.router.navigateByUrl(returnUrl ?? '/explore')
      }
    }
  })
}
