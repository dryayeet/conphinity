import { Component, inject, signal } from '@angular/core';
import { FormBuilder, ReactiveFormsModule, Validators } from '@angular/forms';
import { Router } from '@angular/router';
import { finalize } from 'rxjs';
import { AuthService } from '../../core/services/auth.service';
import { ToastService } from '../../core/services/toast.service';

type Mode = 'login' | 'register';

@Component({
  selector: 'app-login-register',
  imports: [ReactiveFormsModule],
  template: `
    <section class="card auth">
      <div class="tabs" role="tablist">
        <button type="button" [class.active]="mode() === 'login'" (click)="setMode('login')">Log in</button>
        <button type="button" [class.active]="mode() === 'register'" (click)="setMode('register')">Register</button>
      </div>

      @if (mode() === 'login') {
        <form [formGroup]="loginForm" (ngSubmit)="submitLogin()">
          <label>Email
            <input type="email" formControlName="email" autocomplete="username">
          </label>
          <label>Password
            <input type="password" formControlName="password" autocomplete="current-password">
          </label>
          <button type="submit" [disabled]="loginForm.invalid || submitting()">Log in</button>
        </form>
      } @else {
        <form [formGroup]="registerForm" (ngSubmit)="submitRegister()">
          <label>Full name
            <input formControlName="fullName" autocomplete="name">
          </label>
          <label>Email
            <input type="email" formControlName="email" autocomplete="email">
          </label>
          <label>PAN
            <input formControlName="panNumber" maxlength="10" (input)="onPanInput($event)">
          </label>
          <label>Password (12 to 72 characters)
            <input type="password" formControlName="password" autocomplete="new-password">
          </label>
          <button type="submit" [disabled]="registerForm.invalid || submitting()">Create account</button>
        </form>
      }
    </section>
  `,
})
export class LoginRegisterComponent {
  private readonly fb = inject(FormBuilder);
  private readonly auth = inject(AuthService);
  private readonly router = inject(Router);
  private readonly toast = inject(ToastService);

  readonly mode = signal<Mode>('login');
  readonly submitting = signal(false);

  readonly loginForm = this.fb.nonNullable.group({
    email: ['', [Validators.required, Validators.email]],
    password: ['', [Validators.required]],
  });

  readonly registerForm = this.fb.nonNullable.group({
    fullName: ['', [Validators.required, Validators.maxLength(120)]],
    email: ['', [Validators.required, Validators.email, Validators.maxLength(120)]],
    panNumber: ['', [Validators.required, Validators.pattern(/^[A-Z]{5}[0-9]{4}[A-Z]$/)]],
    password: ['', [Validators.required, Validators.minLength(12), Validators.maxLength(72)]],
  });

  setMode(mode: Mode): void {
    this.mode.set(mode);
  }

  /** PAN must be uppercase on the server, so normalize as the user types. */
  onPanInput(event: Event): void {
    const value = (event.target as HTMLInputElement).value.toUpperCase();
    this.registerForm.controls.panNumber.setValue(value);
  }

  submitLogin(): void {
    if (this.loginForm.invalid || this.submitting()) {
      return;
    }
    this.submitting.set(true);
    this.auth
      .login(this.loginForm.getRawValue())
      .pipe(finalize(() => this.submitting.set(false)))
      .subscribe({
        next: (res) => this.router.navigateByUrl(res.role === 'ADMIN' ? '/admin/accounts' : '/dashboard'),
        error: () => {
          // Already shown as a toast by errorInterceptor.
        },
      });
  }

  submitRegister(): void {
    if (this.registerForm.invalid || this.submitting()) {
      return;
    }
    this.submitting.set(true);
    const raw = this.registerForm.getRawValue();
    this.auth
      .register(raw)
      .pipe(finalize(() => this.submitting.set(false)))
      .subscribe({
        next: () => {
          // Registration does not log the user in, so send them to the login tab.
          this.toast.success('Account created. Please log in.');
          this.loginForm.patchValue({ email: raw.email });
          this.registerForm.reset();
          this.setMode('login');
        },
        error: () => {
          // Already shown as a toast by errorInterceptor.
        },
      });
  }
}
