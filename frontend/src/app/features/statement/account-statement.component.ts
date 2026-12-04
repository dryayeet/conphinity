import { Component, inject } from '@angular/core';
import { ActivatedRoute } from '@angular/router';
import { DatePipe } from '@angular/common';
import { toSignal } from '@angular/core/rxjs-interop';
import { FormBuilder, ReactiveFormsModule } from '@angular/forms';
import { BehaviorSubject, catchError, of, switchMap } from 'rxjs';
import { AccountService } from '../../core/services/account.service';
import { StatementQuery, StatementResponse } from '../../core/models/statement.model';

@Component({
  selector: 'app-account-statement',
  imports: [ReactiveFormsModule, DatePipe],
  template: `
    <h1>Statement</h1>

    @if (statement(); as s) {
      <p class="note">{{ s.accountNumber }}. Current balance {{ s.currentBalance }}. Times shown in {{ s.timezone }}.</p>

      <form [formGroup]="filters" (ngSubmit)="apply()" class="filters">
        <label>From (in {{ s.timezone }}) <input type="date" formControlName="from"></label>
        <label>To <input type="date" formControlName="to"></label>
        <button type="submit">Apply</button>
      </form>

      <table>
        <thead>
          <tr><th>Date</th><th>Type</th><th>Direction</th><th>Amount</th><th>Narration</th><th>Running balance</th></tr>
        </thead>
        <tbody>
          @for (e of s.entries; track e.transactionId) {
            <tr>
              <td>{{ e.createdAt | date: 'medium' : s.timezone }}</td>
              <td>{{ e.transactionType }}</td>
              <td>{{ e.direction }}</td>
              <td class="num">{{ e.amount }}</td>
              <td>{{ e.narration ?? '' }}</td>
              <td class="num">{{ e.runningBalance }}</td>
            </tr>
          } @empty {
            <tr><td colspan="6" class="note">No entries for this range.</td></tr>
          }
        </tbody>
      </table>

      <div class="pager">
        <button type="button" (click)="page(-1)" [disabled]="s.page === 0">Previous</button>
        <span>Page {{ s.page + 1 }} of {{ pageCount(s) }}</span>
        <button type="button" (click)="page(1)" [disabled]="(s.page + 1) * s.size >= s.totalElements">Next</button>
      </div>
    } @else {
      <p>Loading statement…</p>
    }
  `,
})
export class AccountStatementComponent {
  private readonly fb = inject(FormBuilder);
  private readonly accounts = inject(AccountService);
  private readonly accountId = Number(inject(ActivatedRoute).snapshot.paramMap.get('accountId'));
  private readonly query$ = new BehaviorSubject<StatementQuery>({ page: 0, size: 20 });

  readonly filters = this.fb.nonNullable.group({ from: [''], to: [''] });

  readonly statement = toSignal<StatementResponse | null>(
    this.query$.pipe(
      switchMap((query) => this.accounts.getStatement(this.accountId, query).pipe(catchError(() => of(null)))),
    ),
    { initialValue: null },
  );

  apply(): void {
    const { from, to } = this.filters.getRawValue();
    this.query$.next({ page: 0, size: 20, from: from || undefined, to: to || undefined });
  }

  page(delta: number): void {
    const current = this.query$.value;
    this.query$.next({ ...current, page: current.page + delta });
  }

  pageCount(s: StatementResponse): number {
    return Math.max(1, Math.ceil(s.totalElements / s.size));
  }
}
