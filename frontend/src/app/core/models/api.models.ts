export type Role = 'ADMIN' | 'CUSTOMER';
export type AccountStatus = 'ACTIVE' | 'PASSIVE';
export type TransactionType = 'DEPOSIT' | 'WITHDRAW' | 'TRANSFER';
export type TransactionStatus = 'PENDING' | 'SUCCESS' | 'FAILED';
export type EntryType = 'CREDIT' | 'DEBIT';
export type ReportPeriod = 'DAILY' | 'WEEKLY' | 'MONTHLY';

export interface AuthResponse {
  accessToken: string | null;
  tokenType: string;
  expiresInMs: number;
  userId: number;
  customerId: number | null;
  email: string;
  fullName: string;
  role: Role;
}

export interface Customer {
  id: number;
  customerNo: string;
  firstName: string;
  lastName: string;
  nationalId: string;
  email: string;
  phone: string;
  createdAt: string;
  updatedAt: string;
}

export interface Account {
  id: number;
  customerId: number;
  customerNo: string;
  customerFullName: string;
  iban: string;
  accountName: string;
  currency: string;
  balance: number;
  status: AccountStatus;
  version: number;
  createdAt: string;
  updatedAt: string;
}

export interface AccountLookup {
  id: number;
  iban: string;
  accountName: string;
  customerFullName: string;
  currency: string;
  status: AccountStatus;
}

export interface Transaction {
  id: number;
  referenceNo: string;
  transactionType: TransactionType;
  sourceAccountId: number | null;
  sourceIban: string | null;
  targetAccountId: number | null;
  targetIban: string | null;
  amount: number;
  status: TransactionStatus;
  failureReason: string | null;
  description: string | null;
  createdAt: string;
  completedAt: string | null;
}

export interface AccountHistoryItem {
  id: number;
  referenceNo: string;
  transactionType: TransactionType;
  direction: EntryType;
  counterpartyIban: string | null;
  amount: number;
  balanceAfter: number | null;
  status: TransactionStatus;
  failureReason: string | null;
  description: string | null;
  createdAt: string;
  completedAt: string | null;
}

export interface TransactionDetail extends Transaction {
  entries: {
    accountId: number;
    iban: string;
    entryType: EntryType;
    amount: number;
    balanceAfter: number;
  }[];
}

export interface SummaryReport {
  totalInflow: number;
  totalOutflow: number;
  netFlow: number;
  totalTransactions: number;
  successCount: number;
  failedCount: number;
  pendingCount: number;
  successRatePercent: number;
}

export interface PeriodicReportItem {
  periodStart: string;
  inflow: number;
  outflow: number;
  netFlow: number;
  transactionCount: number;
  successCount: number;
  failedCount: number;
}

export interface AccountReport {
  accountId: number;
  iban: string;
  accountName: string;
  currency: string;
  status: AccountStatus;
  currentBalance: number;
  totalInflow: number;
  totalOutflow: number;
  netFlow: number;
  totalTransactions: number;
  successCount: number;
  failedCount: number;
}

export interface PageResponse<T> {
  content: T[];
  page: number;
  size: number;
  totalElements: number;
  totalPages: number;
  first: boolean;
  last: boolean;
}

export interface ApiErrorResponse {
  timestamp: string;
  status: number;
  errorCode: string;
  message: string;
  path: string;
  fieldErrors?: Record<string, string>;
}
