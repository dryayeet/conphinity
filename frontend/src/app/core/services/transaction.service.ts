import { HttpClient } from '@angular/common/http';
import { Injectable, inject } from '@angular/core';
import { Observable } from 'rxjs';
import { idempotencyContext } from '../interceptors/idempotency.interceptor';
import {
  MoneyMovementRequest,
  TransactionResponse,
  TransferRequest,
  TransferResponse,
} from '../models/transaction.model';

/** The caller owns the idempotency key. It is created once per form submission and reused on retries. */
@Injectable({ providedIn: 'root' })
export class TransactionService {
  private readonly http = inject(HttpClient);

  deposit(accountId: number, body: MoneyMovementRequest, idempotencyKey: string): Observable<TransactionResponse> {
    return this.http.post<TransactionResponse>(
      `/api/v1/accounts/${accountId}/deposits`,
      body,
      { context: idempotencyContext(idempotencyKey) },
    );
  }

  withdraw(accountId: number, body: MoneyMovementRequest, idempotencyKey: string): Observable<TransactionResponse> {
    return this.http.post<TransactionResponse>(
      `/api/v1/accounts/${accountId}/withdrawals`,
      body,
      { context: idempotencyContext(idempotencyKey) },
    );
  }

  transfer(body: TransferRequest, idempotencyKey: string): Observable<TransferResponse> {
    return this.http.post<TransferResponse>('/api/v1/transfers', body, {
      context: idempotencyContext(idempotencyKey),
    });
  }
}
