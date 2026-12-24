import { Component, inject, signal } from '@angular/core';
import { RouterLink } from '@angular/router';
import { toSignal } from '@angular/core/rxjs-interop';
import { BehaviorSubject, catchError, of, switchMap } from 'rxjs';
import { StatusBadgeComponent } from '../../shared/components/status-badge/status-badge.component';
import { AccountService } from '../../core/services/account.service';
import { TokenStore } from '../../core/services/token-store.service';
import { LabelPipe, MoneyPipe } from '../../shared/format';
import { OpenAccountModalComponent } from './open-account-modal.component';

@Component({
  selector: 'app-customer-dashboard',
  imports: [RouterLink, LabelPipe, MoneyPipe, StatusBadgeComponent, OpenAccountModalComponent],
  template: `
    <h1>Dashboard</h1>
    @if (profile(); as p) {
      <p class="note">Welcome, {{ p.fullName }}.</p>

      <div class="cards">
        @for (a of p.accounts; track a.accountId) {
          <article class="card account">
            <header>
              <strong>{{ a.accountType | label }}</strong>
              <app-status-badge [status]="a.status" />
            </header>
            <p class="number">{{ a.accountNumber }}</p>
            <p class="balance">{{ a.balance | money }}</p>
            <p class="note">Interest {{ a.interestRate }}% a year</p>
            <a [routerLink]="['/accounts', a.accountId, 'statement']">Statement</a>
          </article>
        } @empty {
          <p class="note">You have no accounts yet.</p>
        }
      </div>

      <button type="button" (click)="modalOpen.set(true)">Open account</button>

      @if (modalOpen()) {
        <app-open-account-modal (opened)="onOpened()" (cancelled)="modalOpen.set(false)" />
      }
    } @else if (failed()) {
      <div class="card" role="alert">
        <p>Your accounts could not be loaded.</p>
        <button type="button" (click)="refresh$.next()">Try again</button>
      </div>
    } @else {
      <p class="note" role="status">Loading your accounts…</p>
    }
  `,
})
export class CustomerDashboardComponent {
  private readonly accountService = inject(AccountService);
  private readonly tokens = inject(TokenStore);
  readonly refresh$ = new BehaviorSubject<void>(undefined);

  readonly modalOpen = signal(false);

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

  onOpened(): void {
    this.modalOpen.set(false);
    this.refresh$.next();
  }
}
