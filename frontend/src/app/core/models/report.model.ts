/** Result of a monthly interest run. billingMonth is YYYY-MM in Asia/Kolkata. */
export interface InterestRunResponse {
  runId: string;
  billingMonth: string;
  accountsProcessed: number;
  totalInterestCredited: string;
  skippedAlreadyProcessed: number;
  accountsFailed: number;
}

export interface MonthlyInterestRow {
  interestMonth: string;
  accountNumber: string;
  customerName: string;
  interestRate: string;
  totalInterestCredited: string;
  creditEvents: number;
}

export interface TopAccountRow {
  volumeRank: number;
  accountId: number;
  accountNumber: string;
  customerName: string;
  accountType: 'SAVINGS' | 'CURRENT';
  transactionCount: number;
  totalVolume: string;
}
