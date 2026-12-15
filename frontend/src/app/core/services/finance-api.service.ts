import { HttpClient, HttpHeaders, HttpParams } from '@angular/common/http';
import { Injectable, inject } from '@angular/core';
import {
  Account,
  AccountHistoryItem,
  AccountLookup,
  AccountReport,
  AccountStatus,
  Customer,
  PageResponse,
  PeriodicReportItem,
  ReportPeriod,
  SummaryReport,
  Transaction,
  TransactionDetail,
  TransactionStatus,
  TransactionType
} from '../models/api.models';

@Injectable({ providedIn: 'root' })
export class FinanceApiService {
  private readonly http = inject(HttpClient);

  // Customers
  listCustomers(search = '', page = 0, size = 10) {
    let params = new HttpParams().set('page', page).set('size', size);
    if (search.trim()) {
      params = params.set('search', search.trim());
    }
    return this.http.get<PageResponse<Customer>>('/api/v1/customers', { params });
  }

  getMyProfile() {
    return this.http.get<Customer>('/api/v1/customers/me');
  }

  createCustomer(payload: {
    firstName: string;
    lastName: string;
    nationalId: string;
    email: string;
    phone: string;
  }) {
    return this.http.post<Customer>('/api/v1/customers', payload);
  }

  updateCustomer(
    id: number,
    payload: { firstName: string; lastName: string; email: string; phone: string }
  ) {
    return this.http.put<Customer>(`/api/v1/customers/${id}`, payload);
  }

  // Accounts
  listAccounts(page = 0, size = 50) {
    const params = new HttpParams().set('page', page).set('size', size);
    return this.http.get<PageResponse<Account>>('/api/v1/accounts', { params });
  }

  listCustomerAccounts(customerId: number) {
    return this.http.get<Account[]>(`/api/v1/customers/${customerId}/accounts`);
  }

  createAccount(payload: { customerId?: number | null; accountName: string; currency: string }) {
    return this.http.post<Account>('/api/v1/accounts', payload);
  }

  updateAccountStatus(accountId: number, status: AccountStatus) {
    return this.http.patch<Account>(`/api/v1/accounts/${accountId}/status`, { status });
  }

  lookupByIban(iban: string) {
    const normalized = iban.replace(/\s+/g, '');
    return this.http.get<AccountLookup>(`/api/v1/accounts/by-iban/${encodeURIComponent(normalized)}`);
  }

  // Transactions
  deposit(
    payload: { accountId: number; amount: number; description?: string; expectedVersion?: number },
    idempotencyKey?: string
  ) {
    return this.http.post<Transaction>('/api/v1/transactions/deposit', payload, {
      headers: this.idempotencyHeaders(idempotencyKey)
    });
  }

  withdraw(
    payload: { accountId: number; amount: number; description?: string; expectedVersion?: number },
    idempotencyKey?: string
  ) {
    return this.http.post<Transaction>('/api/v1/transactions/withdraw', payload, {
      headers: this.idempotencyHeaders(idempotencyKey)
    });
  }

  transfer(
    payload: {
      sourceAccountId: number;
      targetIban: string;
      amount: number;
      description?: string;
      expectedVersion?: number;
    },
    idempotencyKey?: string
  ) {
    return this.http.post<Transaction>('/api/v1/transactions/transfer', payload, {
      headers: this.idempotencyHeaders(idempotencyKey)
    });
  }

  // History
  getAccountHistory(
    accountId: number,
    filters: {
      from?: string;
      to?: string;
      type?: TransactionType | null;
      status?: TransactionStatus | null;
      minAmount?: number | null;
      maxAmount?: number | null;
      page?: number;
      size?: number;
      sortBy?: string;
      sortDir?: 'asc' | 'desc';
    }
  ) {
    const params = this.buildFilterParams(filters);
    return this.http.get<PageResponse<AccountHistoryItem>>(`/api/v1/accounts/${accountId}/history`, { params });
  }

  listTransactions(filters: {
    from?: string;
    to?: string;
    type?: TransactionType | null;
    status?: TransactionStatus | null;
    minAmount?: number | null;
    maxAmount?: number | null;
    page?: number;
    size?: number;
  }) {
    const params = this.buildFilterParams(filters);
    return this.http.get<PageResponse<Transaction>>('/api/v1/transactions', { params });
  }

  getTransactionDetail(referenceNo: string) {
    return this.http.get<TransactionDetail>(`/api/v1/transactions/${encodeURIComponent(referenceNo)}`);
  }

  // Reports
  getSummaryReport(accountId?: number | null) {
    let params = new HttpParams();
    if (accountId != null) {
      params = params.set('accountId', accountId);
    }
    return this.http.get<SummaryReport>('/api/v1/reports/summary', { params });
  }

  getPeriodicReport(period: ReportPeriod, accountId?: number | null) {
    let params = new HttpParams().set('period', period);
    if (accountId != null) {
      params = params.set('accountId', accountId);
    }
    return this.http.get<PeriodicReportItem[]>('/api/v1/reports/periodic', { params });
  }

  getAccountReport(accountId: number) {
    return this.http.get<AccountReport>(`/api/v1/reports/accounts/${accountId}`);
  }

  private idempotencyHeaders(key?: string): HttpHeaders {
    return key ? new HttpHeaders({ 'Idempotency-Key': key }) : new HttpHeaders();
  }

  private buildFilterParams(filters: {
    from?: string;
    to?: string;
    type?: TransactionType | null;
    status?: TransactionStatus | null;
    minAmount?: number | null;
    maxAmount?: number | null;
    page?: number;
    size?: number;
    sortBy?: string;
    sortDir?: 'asc' | 'desc';
  }): HttpParams {
    let params = new HttpParams()
      .set('page', filters.page ?? 0)
      .set('size', filters.size ?? 10)
      .set('sortBy', filters.sortBy ?? 'createdAt')
      .set('sortDir', filters.sortDir ?? 'desc');

    if (filters.from) params = params.set('from', filters.from);
    if (filters.to) params = params.set('to', filters.to);
    if (filters.type) params = params.set('type', filters.type);
    if (filters.status) params = params.set('status', filters.status);
    if (filters.minAmount != null) params = params.set('minAmount', filters.minAmount);
    if (filters.maxAmount != null) params = params.set('maxAmount', filters.maxAmount);
    return params;
  }
}
