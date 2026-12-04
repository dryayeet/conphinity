export interface StatementEntry {
  transactionId: number;
  referenceId: string;
  createdAt: string;
  transactionType: string;
  direction: 'CREDIT' | 'DEBIT';
  amount: string;
  runningBalance: string;
  narration: string | null;
}

/** timezone is the zone the date bounds were applied in, and the zone times should be shown in. */
export interface StatementResponse {
  accountId: number;
  accountNumber: string;
  currentBalance: string;
  page: number;
  size: number;
  totalElements: number;
  entries: StatementEntry[];
  timezone: string;
}

export interface StatementQuery {
  page: number;
  size: number;
  from?: string;
  to?: string;
}
