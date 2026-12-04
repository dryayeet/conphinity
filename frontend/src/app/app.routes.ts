import { Routes } from '@angular/router';
import { authGuard } from './core/guards/auth.guard';
import { roleGuard } from './core/guards/role.guard';
import { LoginRegisterComponent } from './features/auth/login-register.component';
import { CustomerDashboardComponent } from './features/dashboard/customer-dashboard.component';
import { TransactionsComponent } from './features/transactions/transactions.component';
import { AccountStatementComponent } from './features/statement/account-statement.component';
import { AdminAccountsComponent } from './features/admin/admin-accounts.component';
import { AdminReportsComponent } from './features/admin/admin-reports.component';

export const routes: Routes = [
  { path: 'login', component: LoginRegisterComponent },

  {
    path: 'dashboard',
    component: CustomerDashboardComponent,
    canActivate: [authGuard, roleGuard],
    data: { roles: ['CUSTOMER'] },
  },
  {
    path: 'transactions',
    component: TransactionsComponent,
    canActivate: [authGuard, roleGuard],
    data: { roles: ['CUSTOMER'] },
  },
  {
    // Owner-only for customers, enforced server-side. Admins can also view it.
    path: 'accounts/:accountId/statement',
    component: AccountStatementComponent,
    canActivate: [authGuard, roleGuard],
    data: { roles: ['CUSTOMER', 'ADMIN'] },
  },
  {
    path: 'admin/accounts',
    component: AdminAccountsComponent,
    canActivate: [authGuard, roleGuard],
    data: { roles: ['ADMIN'] },
  },
  {
    path: 'admin/reports',
    component: AdminReportsComponent,
    canActivate: [authGuard, roleGuard],
    data: { roles: ['ADMIN'] },
  },

  { path: '', pathMatch: 'full', redirectTo: 'login' },
  { path: '**', redirectTo: 'login' },
];
