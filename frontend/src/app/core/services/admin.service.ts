import { HttpClient } from '@angular/common/http';
import { Injectable, inject } from '@angular/core';
import { Observable } from 'rxjs';
import { Account, AdminAccount, AdminCustomer, UpdateAccountStatusRequest } from '../models/account.model';
import { InterestRunResponse, MonthlyInterestRow, TopAccountRow } from '../models/report.model';

/** Admin endpoints and report queries. Every call here is authorised server-side for ADMIN only. */
@Injectable({ providedIn: 'root' })
export class AdminService {
  private readonly http = inject(HttpClient);

  listCustomers(): Observable<AdminCustomer[]> {
    return this.http.get<AdminCustomer[]>('/api/v1/admin/customers');
  }

  listAccounts(filter: { status?: string; accountType?: string }): Observable<AdminAccount[]> {
    const params: Record<string, string> = {};
    if (filter.status) {
      params['status'] = filter.status;
    }
    if (filter.accountType) {
      params['accountType'] = filter.accountType;
    }
    return this.http.get<AdminAccount[]>('/api/v1/admin/accounts', { params });
  }

  changeStatus(accountId: number, body: UpdateAccountStatusRequest): Observable<Account> {
    return this.http.patch<Account>(`/api/v1/admin/accounts/${accountId}/status`, body);
  }

  runInterestJob(billingMonth?: string): Observable<InterestRunResponse> {
    const body = billingMonth ? { billingMonth } : {};
    return this.http.post<InterestRunResponse>('/api/v1/admin/jobs/monthly-interest', body);
  }

  monthlyInterest(month?: string): Observable<MonthlyInterestRow[]> {
    const params: Record<string, string> = {};
    if (month) {
      params['month'] = month;
    }
    return this.http.get<MonthlyInterestRow[]>('/api/v1/reports/monthly-interest', { params });
  }

  topAccounts(limit: number): Observable<TopAccountRow[]> {
    return this.http.get<TopAccountRow[]>('/api/v1/reports/top-accounts', {
      params: { limit: String(limit) },
    });
  }
}
