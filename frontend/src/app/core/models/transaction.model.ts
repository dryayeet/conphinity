export interface MoneyMovementRequest {
  amount: string;
  narration?: string;
}

/** The destination is a 12-digit account number. The server resolves it to an internal id. */
export interface TransferRequest {
  sourceAccountId: number;
  destinationAccountNumber: string;
  amount: string;
  narration?: string;
}

export interface TransactionResponse {
  transactionId: number;
  referenceId: string;
  accountId: number;
  transactionType: 'DEPOSIT' | 'WITHDRAWAL';
  direction: 'CREDIT' | 'DEBIT';
  amount: string;
  resultingBalance: string;
  createdAt: string;
}

export interface TransferResponse {
  referenceId: string;
  sourceAccountId: number;
  destinationAccountNumber: string;
  amount: string;
  sourceBalance: string;
  status: string;
  createdAt: string;
}
