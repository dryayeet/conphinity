import { Component, OnInit, inject, signal } from '@angular/core';
import { FormsModule } from '@angular/forms';
import { finalize } from 'rxjs';
import { InterestRunResponse, MonthlyInterestRow, TopAccountRow } from '../../core/models/report.model';
import { AdminService } from '../../core/services/admin.service';
import { ToastService } from '../../core/services/toast.service';
import { LabelPipe, MoneyPipe } from '../../shared/format';
import { ConfirmModalComponent } from '../../shared/components/confirm-modal/confirm-modal.component';

/** Last calendar month in Asia/Kolkata, as YYYY-MM. Interest runs only for months that have ended. */
export function lastMonthIst(now: Date = new Date()): string {
  const parts = new Intl.DateTimeFormat('en-CA', {
    timeZone: 'Asia/Kolkata',
    year: 'numeric',
    month: '2-digit',
  }).formatToParts(now);
  const part = (type: string) => Number(parts.find((p) => p.type === type)?.value);
  return new Date(Date.UTC(part('year'), part('month') - 2)).toISOString().slice(0, 7);
}

@Component({
  selector: 'app-admin-reports',
  imports: [FormsModule, LabelPipe, MoneyPipe, ConfirmModalComponent],
  template: `
    <h1>Admin: reports</h1>
    <p class="note">Monthly periods are calendar months in Asia/Kolkata (IST).</p>

    <section class="card">
      <h2>Monthly interest run</h2>
      <div class="filters">
        <label>Billing month
          <input type="month" [max]="lastMonth" [ngModel]="billingMonth()" (ngModelChange)="billingMonth.set($event)">
        </label>
        <button type="button" [disabled]="running() || !billingMonth()" (click)="confirming.set(true)">Run interest job</button>
      </div>
      <p class="note">Pays interest on each account's balance at the end of the month, at most once per month. Running the job again for the same month skips accounts already credited.</p>
      @if (confirming()) {
        <app-confirm-modal heading="Run interest job?" confirmLabel="Run and credit accounts"
                           [busy]="running()" (confirmed)="runJob()" (cancelled)="confirming.set(false)">
          <p>This credits interest for {{ billingMonth() }} to every active savings account. Posted credits cannot be edited or deleted.</p>
        </app-confirm-modal>
      }
      @if (lastRun(); as r) {
        <dl class="summary">
          <dt>Run ID</dt><dd class="mono">{{ r.runId }}</dd>
          <dt>Billing month</dt><dd>{{ r.billingMonth }}</dd>
          <dt>Accounts credited</dt><dd>{{ r.accountsProcessed }}</dd>
          <dt>Total interest credited</dt><dd>{{ r.totalInterestCredited | money }}</dd>
          <dt>Skipped (already processed)</dt><dd>{{ r.skippedAlreadyProcessed }}</dd>
          <dt>Failed (see server log)</dt><dd>{{ r.accountsFailed }}</dd>
        </dl>
      }
    </section>

    <section class="card">
      <h2>Monthly interest report</h2>
      <div class="filters">
        <label>Month (leave empty for all)
          <input type="month" [ngModel]="reportMonth()" (ngModelChange)="reportMonth.set($event); loadMonthly()">
        </label>
      </div>
      <div class="table-wrap"><table>
        <thead>
          <tr><th>Month (IST)</th><th>Account</th><th>Customer</th><th class="num">Rate %</th><th class="num">Interest credited</th><th class="num">Credits</th></tr>
        </thead>
        <tbody>
          @for (row of monthly(); track row.interestMonth + row.accountNumber) {
            <tr>
              <td>{{ row.interestMonth }}</td>
              <td class="mono">{{ row.accountNumber }}</td>
              <td>{{ row.customerName }}</td>
              <td class="num">{{ row.interestRate }}</td>
              <td class="num">{{ row.totalInterestCredited | money }}</td>
              <td class="num">{{ row.creditEvents }}</td>
            </tr>
          } @empty {
            <tr><td colspan="6" class="note">No interest credits for this period.</td></tr>
          }
        </tbody>
      </table></div>
    </section>

    <section class="card">
      <h2>Top accounts by transaction volume</h2>
      <div class="filters">
        <label>Top N (1 to 100)
          <input type="number" min="1" max="100" [ngModel]="topN()" (ngModelChange)="topN.set($event); loadTop()">
        </label>
      </div>
      <div class="table-wrap"><table>
        <thead>
          <tr><th>Rank</th><th>Account</th><th>Customer</th><th>Type</th><th class="num">Transactions</th><th class="num">Volume</th></tr>
        </thead>
        <tbody>
          @for (row of top(); track row.accountId) {
            <tr>
              <td>{{ row.volumeRank }}</td>
              <td class="mono">{{ row.accountNumber }}</td>
              <td>{{ row.customerName }}</td>
              <td>{{ row.accountType | label }}</td>
              <td class="num">{{ row.transactionCount }}</td>
              <td class="num">{{ row.totalVolume | money }}</td>
            </tr>
          } @empty {
            <tr><td colspan="6" class="note">No transactions yet.</td></tr>
          }
        </tbody>
      </table></div>
    </section>
  `,
})
export class AdminReportsComponent implements OnInit {
  private readonly admin = inject(AdminService);
  private readonly toast = inject(ToastService);

  readonly lastMonth = lastMonthIst();
  readonly billingMonth = signal(this.lastMonth);
  readonly running = signal(false);
  readonly confirming = signal(false);
  readonly lastRun = signal<InterestRunResponse | null>(null);

  readonly reportMonth = signal('');
  readonly monthly = signal<MonthlyInterestRow[]>([]);

  readonly topN = signal(10);
  readonly top = signal<TopAccountRow[]>([]);

  ngOnInit(): void {
    this.loadMonthly();
    this.loadTop();
  }

  runJob(): void {
    if (this.running() || !this.billingMonth()) {
      return;
    }
    this.running.set(true);
    this.admin
      .runInterestJob(this.billingMonth())
      .pipe(finalize(() => { this.running.set(false); this.confirming.set(false); }))
      .subscribe({
        next: (result) => {
          this.lastRun.set(result);
          this.toast.success(`Interest run done: ${result.accountsProcessed} credited for ${result.billingMonth}`);
          this.loadMonthly();
        },
        error: () => {
          // Already shown as a toast by errorInterceptor.
        },
      });
  }

  loadMonthly(): void {
    this.admin
      .monthlyInterest(this.reportMonth() || undefined)
      .subscribe({ next: (rows) => this.monthly.set(rows) });
  }

  loadTop(): void {
    const n = Math.min(100, Math.max(1, Math.floor(Number(this.topN()) || 10)));
    this.admin.topAccounts(n).subscribe({ next: (rows) => this.top.set(rows) });
  }
}
