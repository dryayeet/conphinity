import { Component, inject, output, signal } from '@angular/core';
import { takeUntilDestroyed } from '@angular/core/rxjs-interop';
import { FormBuilder, ReactiveFormsModule, Validators } from '@angular/forms';
import { finalize } from 'rxjs';
import { Account, AccountType } from '../../core/models/account.model';
import { AccountService } from '../../core/services/account.service';
import { isUnknownOutcome } from '../../core/interceptors/idempotency.interceptor';

@Component({
  selector: 'app-open-account-modal',
  host: { '(document:keydown.escape)': 'cancelled.emit()' },
  imports: [ReactiveFormsModule],
  template: `
    <div class="overlay">
      <section class="card modal" role="dialog" aria-modal="true" aria-label="Open an account">
        <h2>Open an account</h2>
        <form [formGroup]="form" (ngSubmit)="submit()">
          <label>Account type
            <select formControlName="accountType">
              <option value="SAVINGS">Savings (earns interest)</option>
              <option value="CURRENT">Current</option>
            </select>
          </label>
          <p class="note">The account opens with a zero balance. Add money from Transactions.</p>
          <div class="actions">
            <button type="button" class="secondary" (click)="cancelled.emit()">Cancel</button>
            <button type="submit" [disabled]="form.invalid || submitting()">Open account</button>
          </div>
        </form>
      </section>
    </div>
  `,
})
export class OpenAccountModalComponent {
  private readonly fb = inject(FormBuilder);
  private readonly accounts = inject(AccountService);

  readonly opened = output<Account>();
  readonly cancelled = output<void>();
  readonly submitting = signal(false);

  /** One key per submission. Reused on retry after an unknown outcome, cleared otherwise. */
  private pendingKey: string | null = null;

  readonly form = this.fb.nonNullable.group({
    accountType: ['SAVINGS' as AccountType, [Validators.required]],
  });

  constructor() {
    this.form.valueChanges.pipe(takeUntilDestroyed()).subscribe(() => {
      this.pendingKey = null;
    });
  }

  submit(): void {
    if (this.form.invalid || this.submitting()) {
      return;
    }
    const key = this.pendingKey ?? crypto.randomUUID();
    this.pendingKey = key;
    this.submitting.set(true);

    this.accounts
      .openAccount({ accountType: this.form.getRawValue().accountType }, key)
      .pipe(finalize(() => this.submitting.set(false)))
      .subscribe({
        next: (account) => {
          this.pendingKey = null;
          this.opened.emit(account);
        },
        error: (err: unknown) => {
          if (!isUnknownOutcome(err)) {
            this.pendingKey = null;
          }
        },
      });
  }
}
