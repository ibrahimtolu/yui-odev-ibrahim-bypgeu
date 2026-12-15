import { AccountStatus, TransactionStatus, TransactionType } from '../models/api.models';

export function formatMoney(amount: number | null | undefined, currency = 'TRY'): string {
  if (amount == null) {
    return '—';
  }
  return new Intl.NumberFormat('tr-TR', {
    style: 'currency',
    currency: currency || 'TRY',
    minimumFractionDigits: 2,
    maximumFractionDigits: 2
  }).format(amount);
}

export function formatIban(iban: string | null | undefined): string {
  if (!iban) {
    return '—';
  }
  return iban.replace(/(.{4})/g, '$1 ').trim();
}

export function transactionTypeLabel(type: TransactionType): string {
  switch (type) {
    case 'DEPOSIT':
      return 'Para Yükleme';
    case 'WITHDRAW':
      return 'Para Çekme';
    case 'TRANSFER':
      return 'Para Transferi';
  }
}

export function transactionStatusMeta(status: TransactionStatus): {
  label: string;
  severity: 'success' | 'danger' | 'warning';
  icon: string;
} {
  switch (status) {
    case 'SUCCESS':
      return { label: 'Başarılı', severity: 'success', icon: 'pi pi-check-circle' };
    case 'FAILED':
      return { label: 'Başarısız', severity: 'danger', icon: 'pi pi-times-circle' };
    case 'PENDING':
      return { label: 'Beklemede', severity: 'warning', icon: 'pi pi-clock' };
  }
}

export function accountStatusMeta(status: AccountStatus): {
  label: string;
  severity: 'success' | 'secondary';
  icon: string;
} {
  return status === 'ACTIVE'
    ? { label: 'Aktif', severity: 'success', icon: 'pi pi-check' }
    : { label: 'Pasif', severity: 'secondary', icon: 'pi pi-ban' };
}

export function extractApiError(err: unknown, fallback = 'İşlem sırasında bir hata oluştu.'): string {
  const anyErr = err as { error?: { message?: string; fieldErrors?: Record<string, string> } };
  if (anyErr?.error?.fieldErrors) {
    const firstField = Object.values(anyErr.error.fieldErrors)[0];
    if (firstField) {
      return firstField;
    }
  }
  return anyErr?.error?.message || fallback;
}
