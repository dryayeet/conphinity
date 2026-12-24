import { Component, computed, inject, signal } from '@angular/core';
import { takeUntilDestroyed, toSignal } from '@angular/core/rxjs-interop';
import { FormBuilder, ReactiveFormsModule, Validators } from '@angular/forms';
import { BehaviorSubject, Observable, catchError, finalize, of, switchMap } from 'rxjs';
import { AccountService } from '../../core/services/account.service';
import { TokenStore } from '../../core/services/token-store.service';
import { TransactionService } from '../../core/services/transaction.service';
import { ToastService } from '../../core/services/toast.service';
import { isUnknownOutcome } from '../../core/interceptors/idempotency.interceptor';
import { MoneyMovementRequest, TransactionResponse, TransferResponse } from '../../core/models/transaction.model';
import { LabelPipe, MoneyPipe, formatMoney } from '../../shared/format';
import { amountWithinBalance } from '../../shared/validators/balance.validator';

type Mode = 'deposit' | 'withdraw' | 'transfer';

const AMOUNT_PATTERN = /^\d{1,15}(\.\d{1,4})?$/;
const ACCOUNT_NUMBER_PATTERN = /^\d{12}$/;
const LABELS: Record<Mode, string> = { deposit: 'Deposit', withdraw: 'Withdrawal', transfer: 'Transfer' };

@Component({
  selector: 'app-transactions',
  imports: [ReactiveFormsModule, LabelPipe, MoneyPipe],
  template: `
    <h1>Transactions</h1>

    @if (failed()) {
      <div class="card" role="alert">
        <p>Your accounts could not be loaded.</p>
        <button type="button" (click)="refresh$.next()">Try again</button>
      </div>
    } @else if (!profile()) {
      <p class="note" role="status">Loading your accounts…</p>
    } @else if (accounts().length === 0) {
      <p class="note">Open an account on the dashboard first.</p>
    } @else {
      <section class="card narrow">
        <div class="tabs">
          <button type="button" [class.active]="mode() === 'deposit'" (click)="setMode('deposit')">Deposit</button>
          <button type="button" [class.active]="mode() === 'withdraw'" (click)="setMode('withdraw')">Withdraw</button>
          <button type="button" [class.active]="mode() === 'transfer'" (click)="setMode('transfer')">Transfer</button>
        </div>

        <form [formGroup]="form" (ngSubmit)="submit()" class="stack">
          <label>{{ mode() === 'transfer' ? 'From account' : 'Account' }}
            <select formControlName="accountId">
              <option value="" disabled>Select an account</option>
              @for (a of accounts(); track a.accountId) {
                <option [value]="a.accountId">{{ a.accountNumber }} ({{ a.accountType | label }}, balance {{ a.balance | money }})</option>
              }
            </select>
          </label>

          @if (mode() === 'transfer') {
            <label>Destination account number (12 digits)
              <input formControlName="destinationAccountNumber" inputmode="numeric" maxlength="12" placeholder="000000000000">
            </label>
            @if (form.controls.destinationAccountNumber.touched && form.controls.destinationAccountNumber.hasError('pattern')) {
              <span class="error">Enter the 12-digit account number.</span>
            }
          }

          <label>Amount
            <input formControlName="amount" inputmode="decimal" placeholder="0.00">
          </label>
          @if (form.controls.amount.touched) {
            @if (form.controls.amount.hasError('notPositive')) {
              <span class="error">Amount must be greater than zero.</span>
            }
            @if (form.controls.amount.hasError('insufficientBalance')) {
              <span class="error">Amount exceeds the available balance.</span>
            }
            @if (form.controls.amount.hasError('pattern')) {
              <span class="error">Use up to 15 digits and 4 decimal places.</span>
            }
          }

          <label>Narration (optional)
            <input formControlName="narration" maxlength="255">
          </label>

          <button type="submit" [disabled]="form.invalid || submitting()">{{ labels[mode()] }}</button>
        </form>
      </section>
    }
  `,
})
export class TransactionsComponent {
  private readonly fb = inject(FormBuilder);
  private readonly tokens = inject(TokenStore);
  private readonly accountService = inject(AccountService);
  private readonly txService = inject(TransactionService);
  private readonly toast = inject(ToastService);
  readonly refresh$ = new BehaviorSubject<void>(undefined);

  readonly labels = LABELS;

  readonly failed = signal(false);

  readonly profile = toSignal(
    this.refresh$.pipe(
      switchMap(() => {
        this.failed.set(false);
        const customerId = this.tokens.customerId();
        return customerId === null
          ? of(null)
          : this.accountService.getCustomer(customerId).pipe(
              catchError(() => {
                this.failed.set(true);
                return of(null);
              }),
            );
      }),
    ),
    { initialValue: null },
  );

  readonly accounts = computed(() => this.profile()?.accounts ?? []);
  readonly mode = signal<Mode>('deposit');
  readonly submitting = signal(false);

  /** One key per submission. Kept across retries after an unknown outcome, cleared otherwise. */
  private pendingKey: string | null = null;

  readonly form = this.fb.nonNullable.group({
    accountId: ['', [Validators.required]],
    destinationAccountNumber: [''],
    amount: [
      '',
      [Validators.required, Validators.pattern(AMOUNT_PATTERN), amountWithinBalance(() => this.selectedBalance())],
    ],
    narration: ['', [Validators.maxLength(255)]],
  });

  constructor() {
    this.form.valueChanges.pipe(takeUntilDestroyed()).subscribe(() => {
      this.pendingKey = null;
    });
    this.form.controls.accountId.valueChanges.pipe(takeUntilDestroyed()).subscribe(() => {
      this.form.controls.amount.updateValueAndValidity();
    });
  }

  setMode(mode: Mode): void {
    this.mode.set(mode);
    this.pendingKey = null;
    const destination = this.form.controls.destinationAccountNumber;
    destination.setValidators(
      mode === 'transfer' ? [Validators.required, Validators.pattern(ACCOUNT_NUMBER_PATTERN)] : [],
    );
    destination.updateValueAndValidity();
    this.form.controls.amount.updateValueAndValidity();
  }

  /** Balance check applies to withdrawals and transfers. Deposits have no upper bound. */
  private selectedBalance(): string | null {
    if (this.mode() === 'deposit') {
      return null;
    }
    const id = Number(this.form.controls.accountId.value);
    return this.accounts().find((a) => a.accountId === id)?.balance ?? null;
  }

  submit(): void {
    if (this.form.invalid || this.submitting()) {
      return;
    }
    const key = this.pendingKey ?? crypto.randomUUID();
    this.pendingKey = key;

    const raw = this.form.getRawValue();
    const sourceId = Number(raw.accountId);
    const money: MoneyMovementRequest = { amount: raw.amount, narration: raw.narration || undefined };
    const request$ = this.dispatch(sourceId, raw.destinationAccountNumber, money, key);

    this.submitting.set(true);
    request$.pipe(finalize(() => this.submitting.set(false))).subscribe({
      next: (result) => {
        this.pendingKey = null;
        const balance = 'sourceBalance' in result ? result.sourceBalance : result.resultingBalance;
        this.toast.success(`${LABELS[this.mode()]} recorded. Balance: ${formatMoney(balance)}`);
        this.form.patchValue({ amount: '', narration: '' });
        this.form.controls.amount.markAsUntouched();
        this.refresh$.next();
      },
      error: (err: unknown) => {
        if (!isUnknownOutcome(err)) {
          this.pendingKey = null;
        }
      },
    });
  }

  private dispatch(
    sourceId: number,
    destinationNumber: string,
    money: MoneyMovementRequest,
    key: string,
  ): Observable<TransactionResponse | TransferResponse> {
    if (this.mode() === 'deposit') {
      return this.txService.deposit(sourceId, money, key);
    }
    if (this.mode() === 'withdraw') {
      return this.txService.withdraw(sourceId, money, key);
    }
    return this.txService.transfer(
      { sourceAccountId: sourceId, destinationAccountNumber: destinationNumber, ...money },
      key,
    );
  }
}
