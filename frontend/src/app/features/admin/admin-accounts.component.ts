import { Component, OnInit, computed, inject, signal } from '@angular/core';
import { FormsModule } from '@angular/forms';
import { RouterLink } from '@angular/router';
import { finalize } from 'rxjs';
import { AccountStatus, AdminAccount, AdminCustomer } from '../../core/models/account.model';
import { AdminService } from '../../core/services/admin.service';
import { ToastService } from '../../core/services/toast.service';
import { LabelPipe, MoneyPipe } from '../../shared/format';
import { ConfirmModalComponent } from '../../shared/components/confirm-modal/confirm-modal.component';
import { StatusBadgeComponent } from '../../shared/components/status-badge/status-badge.component';

interface PendingAction {
  account: AdminAccount;
  target: AccountStatus;
  label: string;
  reason: string;
}

@Component({
  selector: 'app-admin-accounts',
  imports: [FormsModule, RouterLink, LabelPipe, MoneyPipe, StatusBadgeComponent, ConfirmModalComponent],
  template: `
    <h1>Admin: accounts</h1>

    @if (pending(); as p) {
      <app-confirm-modal [heading]="p.label + ' account?'" [confirmLabel]="p.label" [danger]="p.target === 'CLOSED'"
                         [busy]="busy()" (confirmed)="confirm()" (cancelled)="cancel()">
        <p>{{ p.account.accountNumber }}, {{ p.account.customerName }}</p>
        @if (p.target === 'CLOSED') {
          <p class="note">Closing needs a zero balance, and a closed account cannot be reopened.</p>
        }
        <label>Reason (optional, stored in the audit log)
          <input [ngModel]="p.reason" (ngModelChange)="setReason($event)" maxlength="255">
        </label>
      </app-confirm-modal>
    }

    <section class="card">
      <h2>Customers</h2>
      <input class="search" placeholder="Search by name or email"
             [ngModel]="customerSearch()" (ngModelChange)="customerSearch.set($event)">
      <div class="table-wrap"><table>
        <thead><tr><th>Name</th><th>Email</th><th>Status</th><th>Accounts</th></tr></thead>
        <tbody>
          @for (c of filteredCustomers(); track c.customerId) {
            <tr>
              <td>{{ c.fullName }}</td>
              <td>{{ c.email }}</td>
              <td><app-status-badge [status]="c.status" /></td>
              <td>{{ c.accountCount }}</td>
            </tr>
          } @empty {
            <tr><td colspan="4" class="note">No customers match.</td></tr>
          }
        </tbody>
      </table></div>
    </section>

    <section class="card">
      <h2>Accounts</h2>
      <div class="filters">
        <label>Status
          <select [ngModel]="statusFilter()" (ngModelChange)="statusFilter.set($event); load()">
            <option value="">All</option>
            <option value="ACTIVE">Active</option>
            <option value="FROZEN">Frozen</option>
            <option value="CLOSED">Closed</option>
          </select>
        </label>
        <label>Type
          <select [ngModel]="typeFilter()" (ngModelChange)="typeFilter.set($event); load()">
            <option value="">All</option>
            <option value="SAVINGS">Savings</option>
            <option value="CURRENT">Current</option>
          </select>
        </label>
        <label>Search number or customer
          <input [ngModel]="accountSearch()" (ngModelChange)="accountSearch.set($event)">
        </label>
      </div>
      <div class="table-wrap"><table>
        <thead>
          <tr><th>Number</th><th>Customer</th><th>Type</th><th>Status</th><th class="num">Balance</th><th>Actions</th></tr>
        </thead>
        <tbody>
          @for (a of filteredAccounts(); track a.accountId) {
            <tr>
              <td class="mono">{{ a.accountNumber }}</td>
              <td>{{ a.customerName }}</td>
              <td>{{ a.accountType | label }}</td>
              <td><app-status-badge [status]="a.status" /></td>
              <td class="num">{{ a.balance | money }}</td>
              <td class="row-actions">
                <a [routerLink]="['/accounts', a.accountId, 'statement']">Statement</a>
                @if (a.status === 'ACTIVE') { <button type="button" class="secondary" (click)="ask(a, 'FROZEN', 'Freeze')">Freeze</button> }
                @if (a.status === 'FROZEN') { <button type="button" class="secondary" (click)="ask(a, 'ACTIVE', 'Unfreeze')">Unfreeze</button> }
                @if (a.status !== 'CLOSED') { <button type="button" class="danger" (click)="ask(a, 'CLOSED', 'Close')">Close</button> }
              </td>
            </tr>
          } @empty {
            <tr><td colspan="6" class="note">No accounts match.</td></tr>
          }
        </tbody>
      </table></div>
    </section>
  `,
})
export class AdminAccountsComponent implements OnInit {
  private readonly admin = inject(AdminService);
  private readonly toast = inject(ToastService);

  readonly customers = signal<AdminCustomer[]>([]);
  readonly accounts = signal<AdminAccount[]>([]);
  readonly busy = signal(false);
  readonly pending = signal<PendingAction | null>(null);

  readonly customerSearch = signal('');
  readonly accountSearch = signal('');
  readonly statusFilter = signal('');
  readonly typeFilter = signal('');

  readonly filteredCustomers = computed(() => {
    const q = this.customerSearch().trim().toLowerCase();
    return this.customers().filter(
      (c) => !q || c.fullName.toLowerCase().includes(q) || c.email.toLowerCase().includes(q),
    );
  });

  readonly filteredAccounts = computed(() => {
    const q = this.accountSearch().trim().toLowerCase();
    return this.accounts().filter(
      (a) => !q || a.accountNumber.includes(q) || a.customerName.toLowerCase().includes(q),
    );
  });

  ngOnInit(): void {
    this.admin.listCustomers().subscribe({ next: (list) => this.customers.set(list) });
    this.load();
  }

  /** Status and type filters are applied on the server. The search boxes filter what is loaded. */
  load(): void {
    this.admin
      .listAccounts({ status: this.statusFilter(), accountType: this.typeFilter() })
      .subscribe({ next: (list) => this.accounts.set(list) });
  }

  ask(account: AdminAccount, target: AccountStatus, label: string): void {
    this.pending.set({ account, target, label, reason: '' });
  }

  setReason(reason: string): void {
    const p = this.pending();
    if (p) {
      this.pending.set({ ...p, reason });
    }
  }

  cancel(): void {
    this.pending.set(null);
  }

  confirm(): void {
    const p = this.pending();
    if (!p || this.busy()) {
      return;
    }
    this.busy.set(true);
    this.admin
      .changeStatus(p.account.accountId, { status: p.target, reason: p.reason.trim() || undefined })
      .pipe(finalize(() => this.busy.set(false)))
      .subscribe({
        next: () => {
          this.toast.success(`${p.label} applied to ${p.account.accountNumber}`);
          this.pending.set(null);
          this.load();
        },
        error: () => {
          // Already shown as a toast by errorInterceptor.
        },
      });
  }
}
