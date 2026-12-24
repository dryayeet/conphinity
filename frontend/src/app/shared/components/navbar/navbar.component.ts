import { Component, inject } from '@angular/core';
import { Router, RouterLink, RouterLinkActive } from '@angular/router';
import { AuthService } from '../../../core/services/auth.service';
import { TokenStore } from '../../../core/services/token-store.service';

@Component({
  selector: 'app-navbar',
  imports: [RouterLink, RouterLinkActive],
  template: `
    <nav class="navbar">
      <span class="brand">Conphinity</span>
      @if (tokens.isAuthenticated()) {
        @if (tokens.role() === 'CUSTOMER') {
          <a routerLink="/dashboard" routerLinkActive="active" ariaCurrentWhenActive="page">Dashboard</a>
          <a routerLink="/transactions" routerLinkActive="active" ariaCurrentWhenActive="page">Transactions</a>
        }
        @if (tokens.role() === 'ADMIN') {
          <a routerLink="/admin/accounts" routerLinkActive="active" ariaCurrentWhenActive="page">Accounts</a>
          <a routerLink="/admin/reports" routerLinkActive="active" ariaCurrentWhenActive="page">Reports</a>
        }
        <button type="button" (click)="logout()">Log out</button>
      }
    </nav>
  `,
})
export class NavbarComponent {
  readonly tokens = inject(TokenStore);
  private readonly auth = inject(AuthService);
  private readonly router = inject(Router);

  logout(): void {
    const goToLogin = () => this.router.navigateByUrl('/login');
    this.auth.logout().subscribe({ complete: goToLogin, error: goToLogin });
  }
}
