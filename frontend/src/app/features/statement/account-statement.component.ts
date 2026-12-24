import { Component, inject, signal } from '@angular/core';
import { ActivatedRoute } from '@angular/router';
import { takeUntilDestroyed } from '@angular/core/rxjs-interop';
import { FormBuilder, ReactiveFormsModule } from '@angular/forms';
import { BehaviorSubject, EMPTY, catchError, switchMap } from 'rxjs';
import { AccountService } from '../../core/services/account.service';
import { StatementQuery, StatementResponse } from '../../core/models/statement.model';
import { LabelPipe, MoneyPipe, formatInZone } from '../../shared/format';

@Component({
  selector: 'app-account-statement',
  imports: [ReactiveFormsModule, LabelPipe, MoneyPipe],
  template: `
    <h1>Statement</h1>

    <form [formGroup]="filters" (ngSubmit)="apply()" class="filters">
      <label>From <input type="date" formControlName="from"></label>
      <label>To <input type="date" formControlName="to"></label>
      <button type="submit">Apply</button>
    </form>

    @if (failed()) {
      <div class="card" role="alert">
        <p>The statement could not be loaded.</p>
        <button type="button" (click)="retry()">Try again</button>
      </div>
    } @else {
      @if (statement(); as s) {
        <section class="card">
          <div class="statement-head">
            <div><span class="note">Account</span><span class="mono">{{ s.accountNumber }}</span></div>
            <div><span class="note">Current balance</span><strong>{{ s.currentBalance | money }}</strong></div>
          </div>
          <div class="table-wrap"><table>
            <thead>
              <tr><th>Date ({{ s.timezone }})</th><th>Type</th><th>Narration</th><th class="num">Amount</th><th class="num">Balance</th></tr>
            </thead>
            <tbody>
              @for (e of s.entries; track e.transactionId) {
                <tr>
                  <td>{{ formatInZone(e.createdAt, s.timezone) }}</td>
                  <td>{{ e.transactionType | label }}</td>
                  <td>{{ e.narration ?? '' }}</td>
                  <td class="num" [class.credit]="e.direction === 'CREDIT'" [class.debit]="e.direction === 'DEBIT'">{{ e.direction === 'CREDIT' ? '+' : '−' }}{{ e.amount | money }}</td>
                  <td class="num">{{ e.runningBalance | money }}</td>
                </tr>
              } @empty {
                <tr><td colspan="5" class="note">No entries for this range.</td></tr>
              }
            </tbody>
          </table></div>
          <div class="pager">
            <button type="button" class="secondary" (click)="page(-1)" [disabled]="s.page === 0">Previous</button>
            <span>Page {{ s.page + 1 }} of {{ pageCount(s) }}</span>
            <button type="button" class="secondary" (click)="page(1)" [disabled]="(s.page + 1) * s.size >= s.totalElements">Next</button>
          </div>
        </section>
      } @else {
        <p class="note" role="status">Loading statement…</p>
      }
    }
  `,
})
export class AccountStatementComponent {
  private readonly fb = inject(FormBuilder);
  private readonly accounts = inject(AccountService);
  private readonly accountId = Number(inject(ActivatedRoute).snapshot.paramMap.get('accountId'));
  private readonly query$ = new BehaviorSubject<StatementQuery>({ page: 0, size: 20 });

  readonly filters = this.fb.nonNullable.group({ from: [''], to: [''] });

  readonly formatInZone = formatInZone;
  readonly statement = signal<StatementResponse | null>(null);
  readonly failed = signal(false);

  constructor() {
    this.query$
      .pipe(
        switchMap((query) =>
          this.accounts.getStatement(this.accountId, query).pipe(
            catchError(() => {
              this.failed.set(true);
              return EMPTY;
            }),
          ),
        ),
        takeUntilDestroyed(),
      )
      .subscribe((statement) => {
        this.failed.set(false);
        this.statement.set(statement);
      });
  }

  retry(): void {
    this.query$.next(this.query$.value);
  }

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
