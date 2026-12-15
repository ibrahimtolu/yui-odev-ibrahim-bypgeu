import { CommonModule } from '@angular/common';
import { Component, OnInit, inject, signal } from '@angular/core';
import { FormBuilder, FormsModule, ReactiveFormsModule, Validators } from '@angular/forms';
import { Router } from '@angular/router';
import { ConfirmationService, MessageService } from 'primeng/api';
import { ButtonModule } from 'primeng/button';
import { DialogModule } from 'primeng/dialog';
import { DropdownModule } from 'primeng/dropdown';
import { InputTextModule } from 'primeng/inputtext';
import { TableModule } from 'primeng/table';
import { TagModule } from 'primeng/tag';
import { Account, Customer } from '../../core/models/api.models';
import { AuthService } from '../../core/services/auth.service';
import { FinanceApiService } from '../../core/services/finance-api.service';
import { accountStatusMeta, extractApiError, formatIban, formatMoney } from '../../core/utils/formatters';
import { registerWindowReturnRefresh } from '../../core/utils/window-refresh';

@Component({
  selector: 'app-accounts',
  standalone: true,
  imports: [
    CommonModule,
    FormsModule,
    ReactiveFormsModule,
    ButtonModule,
    DialogModule,
    DropdownModule,
    InputTextModule,
    TableModule,
    TagModule
  ],
  template: `
    <div class="page-header">
      <div>
        <h1 class="page-title">{{ auth.isAdmin() ? 'Müşteriler ve Hesap Yönetimi' : 'Hesaplarım' }}</h1>
        <p class="page-subtitle">Birden fazla hesap açabilir, IBAN kopyalayabilir ve hesap durumunu yönetebilirsiniz.</p>
      </div>
      <div class="action-row">
        <button
          pButton
          type="button"
          label="Yenile"
          icon="pi pi-refresh"
          severity="secondary"
          [outlined]="true"
          (click)="refreshAll()"
        ></button>
        <button
          *ngIf="auth.isAdmin()"
          pButton
          type="button"
          label="Yeni Müşteri"
          icon="pi pi-user-plus"
          [outlined]="true"
          (click)="openNewCustomerDialog()"
        ></button>
        <button
          pButton
          type="button"
          label="Yeni Hesap Aç"
          icon="pi pi-plus"
          (click)="openNewAccountDialog()"
        ></button>
      </div>
    </div>

    <!-- Admin Customer Management -->
    <section class="surface-card section-gap" *ngIf="auth.isAdmin()">
      <div class="toolbar">
        <h2>Müşteriler</h2>
        <div role="search">
          <div class="search-row">
            <input
              pInputText
              type="search"
              [(ngModel)]="customerSearch"
              placeholder="Ad, e-posta, müşteri no, TCKN..."
              (keyup.enter)="loadCustomers(0)"
            />
            <button pButton type="button" label="Ara" icon="pi pi-search" (click)="loadCustomers(0)"></button>
          </div>
        </div>
      </div>

      <div tabindex="0" role="region" aria-label="Müşteri listesi">
        <p-table
          [value]="customers()"
          [lazy]="true"
          [paginator]="true"
          [rows]="10"
          [totalRecords]="customerTotal()"
          (onLazyLoad)="onCustomerLazyLoad($event)"
          styleClass="p-datatable-sm"
          [tableStyle]="{ 'min-width': '52rem' }"
        >
          <ng-template pTemplate="header">
            <tr>
              <th>Müşteri No</th>
              <th>Ad Soyad</th>
              <th>T.C. Kimlik</th>
              <th>E-posta</th>
              <th>Telefon</th>
              <th>İşlem</th>
            </tr>
          </ng-template>
          <ng-template pTemplate="body" let-c>
            <tr>
              <td class="mono">{{ c.customerNo }}</td>
              <td><strong>{{ c.firstName }} {{ c.lastName }}</strong></td>
              <td class="mono">{{ c.nationalId }}</td>
              <td>{{ c.email }}</td>
              <td>{{ c.phone }}</td>
              <td>
                <div class="table-actions">
                  <button
                    pButton
                    type="button"
                    icon="pi pi-pencil"
                    size="small"
                    [text]="true"
                    pTooltip="Düzenle"
                    aria-label="Müşteriyi düzenle"
                    (click)="openEditCustomerDialog(c)"
                  ></button>
                  <button
                    pButton
                    type="button"
                    icon="pi pi-wallet"
                    label="Hesap Aç"
                    size="small"
                    [text]="true"
                    (click)="openNewAccountDialog(c.id)"
                  ></button>
                </div>
              </td>
            </tr>
          </ng-template>
        </p-table>
      </div>
    </section>

    <!-- Accounts Grid -->
    <section class="accounts-grid">
      <article class="surface-card account-card" *ngFor="let acc of accounts()">
        <div class="acc-top">
          <div>
            <span class="acc-owner">{{ acc.customerFullName }} · {{ acc.customerNo }}</span>
            <h3>{{ acc.accountName }}</h3>
          </div>
          <p-tag
            [value]="accountStatusMeta(acc.status).label"
            [severity]="accountStatusMeta(acc.status).severity"
            [icon]="accountStatusMeta(acc.status).icon"
          ></p-tag>
        </div>

        <div class="iban-row">
          <span class="mono">{{ formatIban(acc.iban) }}</span>
          <button
            pButton
            type="button"
            icon="pi pi-copy"
            size="small"
            [text]="true"
            aria-label="IBAN kopyala"
            (click)="copyIban(acc.iban)"
          ></button>
        </div>

        <div class="balance-row">
          <span class="bal-label">Mevcut Bakiye</span>
          <span class="bal-amount">{{ formatMoney(acc.balance, acc.currency) }}</span>
        </div>

        <div class="acc-actions">
          <button
            pButton
            type="button"
            label="İşlem Geçmişi"
            icon="pi pi-history"
            size="small"
            [outlined]="true"
            (click)="goToHistory(acc.id)"
          ></button>
          <button
            pButton
            type="button"
            [label]="acc.status === 'ACTIVE' ? 'Pasife Al' : 'Aktifleştir'"
            [icon]="acc.status === 'ACTIVE' ? 'pi pi-ban' : 'pi pi-check'"
            [severity]="acc.status === 'ACTIVE' ? 'secondary' : 'success'"
            size="small"
            [outlined]="true"
            (click)="confirmToggleStatus(acc)"
          ></button>
        </div>
      </article>
    </section>

    <!-- Create Account Dialog -->
    <p-dialog
      [(visible)]="accountDialogVisible"
      header="Yeni Hesap Aç"
      [modal]="true"
      [style]="{ width: '440px', maxWidth: '95vw' }"
    >
      <form [formGroup]="accountForm" (ngSubmit)="submitAccount()" novalidate>
        <div class="field-group" *ngIf="auth.isAdmin()">
          <label for="acc-customer">Müşteri <span aria-hidden="true">*</span></label>
          <p-dropdown
            inputId="acc-customer"
            formControlName="customerId"
            [options]="customers()"
            optionValue="id"
            placeholder="Müşteri seçiniz"
            styleClass="w-full"
          >
            <ng-template let-c pTemplate="selectedItem">
              {{ c.firstName }} {{ c.lastName }} ({{ c.customerNo }})
            </ng-template>
            <ng-template let-c pTemplate="item">
              {{ c.firstName }} {{ c.lastName }} ({{ c.customerNo }})
            </ng-template>
          </p-dropdown>
        </div>

        <div class="field-group">
          <label for="acc-name">Hesap Adı <span aria-hidden="true">*</span></label>
          <input pInputText id="acc-name" formControlName="accountName" placeholder="Örn: Vadesiz TL Hesabım" />
        </div>

        <div class="field-group">
          <label for="acc-currency">Para Birimi <span aria-hidden="true">*</span></label>
          <p-dropdown
            inputId="acc-currency"
            formControlName="currency"
            [options]="currencyOptions"
            styleClass="w-full"
          ></p-dropdown>
        </div>

        <div class="dialog-footer">
          <button pButton type="button" label="İptal" severity="secondary" [text]="true" (click)="accountDialogVisible = false"></button>
          <button pButton type="submit" label="Hesap Oluştur" icon="pi pi-check" [loading]="saving()"></button>
        </div>
      </form>
    </p-dialog>

    <!-- Create / Edit Customer Dialog -->
    <p-dialog
      [(visible)]="customerDialogVisible"
      [header]="editingCustomerId() ? 'Müşteri Güncelle' : 'Yeni Müşteri Oluştur'"
      [modal]="true"
      [style]="{ width: '480px', maxWidth: '95vw' }"
    >
      <form [formGroup]="customerForm" (ngSubmit)="submitCustomer()" novalidate>
        <div class="field-group">
          <label for="cust-first">Ad <span aria-hidden="true">*</span></label>
          <input pInputText id="cust-first" formControlName="firstName" />
        </div>
        <div class="field-group">
          <label for="cust-last">Soyad <span aria-hidden="true">*</span></label>
          <input pInputText id="cust-last" formControlName="lastName" />
        </div>
        <div class="field-group" *ngIf="!editingCustomerId()">
          <label for="cust-tckn">T.C. Kimlik No <span aria-hidden="true">*</span></label>
          <input pInputText id="cust-tckn" formControlName="nationalId" maxlength="11" inputmode="numeric" />
        </div>
        <div class="field-group">
          <label for="cust-email">E-posta <span aria-hidden="true">*</span></label>
          <input pInputText id="cust-email" type="email" formControlName="email" />
        </div>
        <div class="field-group">
          <label for="cust-phone">Telefon <span aria-hidden="true">*</span></label>
          <input pInputText id="cust-phone" formControlName="phone" placeholder="+905551234567" />
        </div>

        <div class="dialog-footer">
          <button pButton type="button" label="İptal" severity="secondary" [text]="true" (click)="customerDialogVisible = false"></button>
          <button pButton type="submit" label="Kaydet" icon="pi pi-save" [loading]="saving()"></button>
        </div>
      </form>
    </p-dialog>
  `,
  styles: [`
    .action-row { display: flex; gap: 0.75rem; flex-wrap: wrap; }
    .section-gap { margin-bottom: 1.5rem; }
    .toolbar {
      display: flex;
      flex-wrap: wrap;
      justify-content: space-between;
      align-items: center;
      gap: 0.75rem;
      margin-bottom: 1rem;
    }
    .toolbar h2 { margin: 0; font-size: 1.05rem; }
    .search-row { display: flex; gap: 0.5rem; }
    .table-actions { display: flex; gap: 0.25rem; }
    .accounts-grid {
      display: grid;
      grid-template-columns: repeat(auto-fill, minmax(320px, 1fr));
      gap: 1rem;
    }
    .account-card { display: flex; flex-direction: column; gap: 0.9rem; }
    .acc-top { display: flex; justify-content: space-between; align-items: flex-start; gap: 0.75rem; }
    .acc-owner { font-size: 0.78rem; color: var(--yui-muted); }
    .acc-top h3 { margin: 0.2rem 0 0; font-size: 1.08rem; }
    .iban-row {
      display: flex;
      align-items: center;
      justify-content: space-between;
      background: #f8fafc;
      border: 1px solid var(--yui-border);
      border-radius: 8px;
      padding: 0.45rem 0.75rem;
      font-size: 0.85rem;
    }
    .balance-row { display: flex; justify-content: space-between; align-items: baseline; }
    .bal-label { font-size: 0.85rem; color: var(--yui-muted); }
    .bal-amount { font-size: 1.35rem; font-weight: 700; font-variant-numeric: tabular-nums; }
    .acc-actions { display: flex; gap: 0.5rem; flex-wrap: wrap; margin-top: auto; }
    .dialog-footer { display: flex; justify-content: flex-end; gap: 0.5rem; margin-top: 1rem; }
  `]
})
export class AccountsComponent implements OnInit {
  readonly auth = inject(AuthService);
  private readonly api = inject(FinanceApiService);
  private readonly fb = inject(FormBuilder);
  private readonly messages = inject(MessageService);
  private readonly confirmService = inject(ConfirmationService);
  private readonly router = inject(Router);

  readonly accounts = signal<Account[]>([]);
  readonly customers = signal<Customer[]>([]);
  readonly customerTotal = signal(0);
  readonly saving = signal(false);
  readonly editingCustomerId = signal<number | null>(null);

  customerSearch = '';
  accountDialogVisible = false;
  customerDialogVisible = false;
  readonly currencyOptions = ['TRY', 'USD', 'EUR'];

  readonly formatMoney = formatMoney;
  readonly formatIban = formatIban;
  readonly accountStatusMeta = accountStatusMeta;

  readonly accountForm = this.fb.group({
    customerId: [null as number | null],
    accountName: ['', [Validators.required, Validators.maxLength(100)]],
    currency: ['TRY', Validators.required]
  });

  readonly customerForm = this.fb.nonNullable.group({
    firstName: ['', Validators.required],
    lastName: ['', Validators.required],
    nationalId: ['', [Validators.required, Validators.pattern(/^[1-9][0-9]{10}$/)]],
    email: ['', [Validators.required, Validators.email]],
    phone: ['', [Validators.required, Validators.pattern(/^\+?[0-9]{10,15}$/)]]
  });

  constructor() {
    registerWindowReturnRefresh(() => this.refreshAll());
  }

  ngOnInit() {
    this.refreshAll();
  }

  refreshAll() {
    this.loadAccounts();
    if (this.auth.isAdmin()) {
      this.loadCustomers(0);
    }
  }

  loadAccounts() {
    this.api.listAccounts(0, 100).subscribe((res) => this.accounts.set(res.content));
  }

  loadCustomers(page = 0) {
    this.api.listCustomers(this.customerSearch, page, 10).subscribe((res) => {
      this.customers.set(res.content);
      this.customerTotal.set(res.totalElements);
    });
  }

  onCustomerLazyLoad(event: { first?: number | null; rows?: number | null }) {
    const first = event.first ?? 0;
    const rows = event.rows ?? 10;
    this.loadCustomers(Math.floor(first / rows));
  }

  openNewAccountDialog(customerId?: number) {
    this.accountForm.reset({
      customerId: customerId ?? this.auth.currentUser()?.customerId ?? null,
      accountName: '',
      currency: 'TRY'
    });
    this.accountDialogVisible = true;
  }

  submitAccount() {
    if (this.accountForm.invalid) {
      this.accountForm.markAllAsTouched();
      return;
    }
    this.saving.set(true);
    const val = this.accountForm.getRawValue();
    this.api.createAccount({
      customerId: val.customerId,
      accountName: val.accountName || '',
      currency: val.currency || 'TRY'
    }).subscribe({
      next: () => {
        this.saving.set(false);
        this.accountDialogVisible = false;
        this.messages.add({ severity: 'success', summary: 'Başarılı', detail: 'Yeni hesap açıldı.' });
        this.loadAccounts();
      },
      error: (err) => {
        this.saving.set(false);
        this.messages.add({ severity: 'error', summary: 'Hata', detail: extractApiError(err) });
      }
    });
  }

  openNewCustomerDialog() {
    this.editingCustomerId.set(null);
    this.customerForm.controls.nationalId.enable();
    this.customerForm.reset();
    this.customerDialogVisible = true;
  }

  openEditCustomerDialog(customer: Customer) {
    this.editingCustomerId.set(customer.id);
    this.customerForm.controls.nationalId.disable();
    this.customerForm.patchValue({
      firstName: customer.firstName,
      lastName: customer.lastName,
      nationalId: customer.nationalId,
      email: customer.email,
      phone: customer.phone
    });
    this.customerDialogVisible = true;
  }

  submitCustomer() {
    if (this.customerForm.invalid) {
      this.customerForm.markAllAsTouched();
      return;
    }
    this.saving.set(true);
    const editId = this.editingCustomerId();
    const raw = this.customerForm.getRawValue();

    const obs = editId
      ? this.api.updateCustomer(editId, {
          firstName: raw.firstName,
          lastName: raw.lastName,
          email: raw.email,
          phone: raw.phone
        })
      : this.api.createCustomer(raw);

    obs.subscribe({
      next: () => {
        this.saving.set(false);
        this.customerDialogVisible = false;
        this.messages.add({ severity: 'success', summary: 'Kaydedildi', detail: 'Müşteri bilgisi güncellendi.' });
        this.loadCustomers(0);
      },
      error: (err) => {
        this.saving.set(false);
        this.messages.add({ severity: 'error', summary: 'Hata', detail: extractApiError(err) });
      }
    });
  }

  confirmToggleStatus(acc: Account) {
    const nextStatus = acc.status === 'ACTIVE' ? 'PASSIVE' : 'ACTIVE';
    const actionText = nextStatus === 'PASSIVE' ? 'pasife almak' : 'aktifleştirmek';
    this.confirmService.confirm({
      header: 'Hesap Durumu Değişikliği',
      message: `${acc.accountName} hesabını ${actionText} istediğinize emin misiniz?`,
      acceptLabel: 'Evet, Onayla',
      rejectLabel: 'Vazgeç',
      accept: () => {
        this.api.updateAccountStatus(acc.id, nextStatus).subscribe({
          next: () => {
            this.messages.add({ severity: 'success', summary: 'Güncellendi', detail: 'Hesap durumu değiştirildi.' });
            this.loadAccounts();
          },
          error: (err) => this.messages.add({ severity: 'error', summary: 'Hata', detail: extractApiError(err) })
        });
      }
    });
  }

  copyIban(iban: string) {
    navigator.clipboard.writeText(iban).then(() => {
      this.messages.add({ severity: 'info', summary: 'Kopyalandı', detail: iban });
    });
  }

  goToHistory(accountId: number) {
    this.router.navigate(['/history'], { queryParams: { accountId } });
  }
}
