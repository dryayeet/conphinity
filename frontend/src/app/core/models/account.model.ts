export type AccountType = 'SAVINGS' | 'CURRENT';
export type AccountStatus = 'ACTIVE' | 'FROZEN' | 'CLOSED';

/** Money and rates arrive as decimal strings, so the exact value is kept. */
export interface Account {
  accountId: number;
  accountNumber: string;
  customerId: number;
  accountType: AccountType;
  status: AccountStatus;
  balance: string;
  interestRate: string;
  createdAt: string;
}

export interface OpenAccountRequest {
  accountType: AccountType;
  customerId?: number;
}

export interface CustomerProfile {
  customerId: number;
  fullName: string;
  email: string;
  status: 'ACTIVE' | 'INACTIVE';
  accounts: Account[];
}

export interface AdminCustomer {
  customerId: number;
  fullName: string;
  email: string;
  status: 'ACTIVE' | 'INACTIVE';
  accountCount: number;
}

export interface AdminAccount {
  accountId: number;
  accountNumber: string;
  customerId: number;
  customerName: string;
  accountType: AccountType;
  status: AccountStatus;
  balance: string;
  interestRate: string;
  createdAt: string;
}

export interface UpdateAccountStatusRequest {
  status: AccountStatus;
  reason?: string;
}
