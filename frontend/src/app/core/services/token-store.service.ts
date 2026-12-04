import { Injectable, computed, signal } from '@angular/core';
import { AuthResponse, Role } from '../models/auth.model';

interface AuthSession {
  accessToken: string;
  role: Role;
  customerId: number | null;
  expiresAt: number;
}

/**
 * Keeps the access token in memory only. It is not written to localStorage or
 * sessionStorage, so script that reads browser storage cannot take it. The cost:
 * a page reload logs the user out, because there is no refresh token yet.
 */
@Injectable({ providedIn: 'root' })
export class TokenStore {
  private readonly session = signal<AuthSession | null>(null);

  readonly role = computed<Role | null>(() => this.session()?.role ?? null);
  readonly customerId = computed<number | null>(() => this.session()?.customerId ?? null);

  set(response: AuthResponse): void {
    this.session.set({
      accessToken: response.accessToken,
      role: response.role,
      customerId: response.customerId,
      expiresAt: Date.now() + response.expiresIn * 1000,
    });
  }

  /** Returns the token only while it is unexpired. Checked at call time, not cached. */
  token(): string | null {
    const s = this.session();
    return s && s.expiresAt > Date.now() ? s.accessToken : null;
  }

  isAuthenticated(): boolean {
    return this.token() !== null;
  }

  clear(): void {
    this.session.set(null);
  }
}
