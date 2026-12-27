import { Component, inject } from '@angular/core';
import { RouterOutlet, RouterLinkActive, RouterLink, Router } from '@angular/router';
import { Auth } from './services/auth/auth';

@Component({
  imports: [RouterOutlet, RouterLink, RouterLinkActive],
  selector: 'app-root',
  styleUrl: './app.css',
  templateUrl: './app.html',
})
export class App {

  private readonly router = inject(Router);
  readonly auth = inject(Auth);

  logout(): void {
    this.auth.logout();
    this.login();
  }

  login(): void {
    this.router.navigateByUrl('/login');
  }
}
