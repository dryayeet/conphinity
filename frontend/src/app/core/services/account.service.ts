import { HttpClient } from '@angular/common/http';
import { Injectable, inject } from '@angular/core';
import { Observable } from 'rxjs';
import { Account, CustomerProfile, OpenAccountRequest } from '../models/account.model';
import { StatementQuery, StatementResponse } from '../models/statement.model';
import { idempotencyContext } from '../interceptors/idempotency.interceptor';

@Injectable({ providedIn: 'root' })
export class AccountService {
  private readonly http = inject(HttpClient);

  /** Idempotent. The caller passes a key that is reused across retries of one submission. */
  openAccount(request: OpenAccountRequest, idempotencyKey: string): Observable<Account> {
    return this.http.post<Account>('/api/v1/accounts', request, {
      context: idempotencyContext(idempotencyKey),
    });
  }

  getAccount(accountId: number): Observable<Account> {
    return this.http.get<Account>(`/api/v1/accounts/${accountId}`);
  }

  getCustomer(customerId: number): Observable<CustomerProfile> {
    return this.http.get<CustomerProfile>(`/api/v1/customers/${customerId}`);
  }

  getStatement(accountId: number, query: StatementQuery): Observable<StatementResponse> {
    const params: Record<string, string> = {
      page: String(query.page),
      size: String(query.size),
    };
    if (query.from) {
      params['fromDate'] = query.from;
    }
    if (query.to) {
      params['toDate'] = query.to;
    }
    return this.http.get<StatementResponse>(`/api/v1/accounts/${accountId}/statement`, { params });
  }
}
