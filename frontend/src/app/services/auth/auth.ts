import { HttpClient } from '@angular/common/http';
import { inject, Service, signal } from '@angular/core';
import { firstValueFrom } from 'rxjs';
import { User } from '../../models/user';

@Service()
export class Auth {

  private http = inject(HttpClient);
  readonly user = signal<User | null>(JSON.parse(sessionStorage.getItem("user") ?? "null"))

  async getCurrentUser(username: string, password: string): Promise<User> {
    const authHeader = "Basic " + btoa(username + ":" + password);
    const user = await firstValueFrom(this.http.get<User>('/api/auth/me', 
      { headers: { Authorization: authHeader } }));

    this.user.set(user);

    sessionStorage.setItem("user", JSON.stringify(user));
    sessionStorage.setItem("authHeader", authHeader);

    return user;
  }

  logout(): void {
    sessionStorage.removeItem("user");
    sessionStorage.removeItem("authHeader");
    this.user.set(null);
  }

  isLoggedIn(): boolean {
    return this.user() !== null;
  }
}
