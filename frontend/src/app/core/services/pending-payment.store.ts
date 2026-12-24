import { Injectable, computed, inject, signal } from '@angular/core';
import { TokenStore } from './token-store.service';

export interface Payment {
  /** The idempotency key. Every retry of this payment must reuse it. */
  key: string;
  mode: 'deposit' | 'withdraw' | 'transfer';
  accountId: number;
  destinationAccountNumber: string;
  amount: string;
  narration?: string;
}

const STORAGE_KEY = 'conphinity.pendingPayments';

/**
 * Holds the payment each customer has sent but not had confirmed, so that leaving the page,
 * reloading, or signing in again cannot turn a retry into a second payment.
 * Per tab: sessionStorage is not shared, and closing the tab forgets the payment.
 */
@Injectable({ providedIn: 'root' })
export class PendingPaymentStore {
  private readonly tokens = inject(TokenStore);
  private readonly byCustomer = signal<Record<string, Payment>>(read());

  /** The signed-in customer's unconfirmed payment. */
  readonly current = computed<Payment | null>(() => this.byCustomer()[String(this.tokens.customerId())] ?? null);

  save(customerId: number, payment: Payment): void {
    this.write({ ...this.byCustomer(), [customerId]: payment });
  }

  /** The key must match, so a late reply cannot clear a newer payment. */
  clear(customerId: number, key: string): void {
    const { [customerId]: payment, ...others } = this.byCustomer();
    if (payment?.key === key) {
      this.write(others);
    }
  }

  private write(payments: Record<string, Payment>): void {
    this.byCustomer.set(payments);
    try {
      sessionStorage.setItem(STORAGE_KEY, JSON.stringify(payments));
    } catch {
      // Storage is blocked or full. The payment is still remembered until a reload.
    }
  }
}

function read(): Record<string, Payment> {
  try {
    return JSON.parse(sessionStorage.getItem(STORAGE_KEY) ?? '{}');
  } catch {
    return {};
  }
}
