import { HttpClient } from '@angular/common/http';
import { Injectable, inject } from '@angular/core';
import { Observable, finalize, tap } from 'rxjs';
import {
  AuthResponse,
  LoginRequest,
  RegisterRequest,
  RegisterResponse,
  UserMeResponse,
} from '../models/auth.model';
import { TokenStore } from './token-store.service';

@Injectable({ providedIn: 'root' })
export class AuthService {
  private readonly http = inject(HttpClient);
  private readonly tokens = inject(TokenStore);
  private readonly base = '/api/v1/auth';

  login(request: LoginRequest): Observable<AuthResponse> {
    return this.http
      .post<AuthResponse>(`${this.base}/login`, request)
      .pipe(tap((response) => this.tokens.set(response)));
  }

  register(request: RegisterRequest): Observable<RegisterResponse> {
    return this.http.post<RegisterResponse>(`${this.base}/register`, request);
  }

  /** The local token is cleared whether or not the server call succeeds. */
  logout(): Observable<void> {
    return this.http
      .post<void>(`${this.base}/logout`, null)
      .pipe(finalize(() => this.tokens.clear()));
  }

  me(): Observable<UserMeResponse> {
    return this.http.get<UserMeResponse>(`${this.base}/me`);
  }
}
