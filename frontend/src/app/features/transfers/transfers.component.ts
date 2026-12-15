import { CommonModule } from '@angular/common';
import { Component, OnInit, inject, signal } from '@angular/core';
import { FormBuilder, ReactiveFormsModule, Validators } from '@angular/forms';
import { MessageService } from 'primeng/api';
import { ButtonModule } from 'primeng/button';
import { DropdownModule } from 'primeng/dropdown';
import { InputNumberModule } from 'primeng/inputnumber';
import { InputTextModule } from 'primeng/inputtext';
import { TabViewModule } from 'primeng/tabview';
import { TagModule } from 'primeng/tag';
import { Account, AccountLookup, Transaction } from '../../core/models/api.models';
import { FinanceApiService } from '../../core/services/finance-api.service';
import { extractApiError, formatIban, formatMoney, transactionTypeLabel } from '../../core/utils/formatters';
import { registerWindowReturnRefresh } from '../../core/utils/window-refresh';

@Component({
  selector: 'app-transfers',
  standalone: true,
  imports: [
    CommonModule,
    ReactiveFormsModule,
    ButtonModule,
    DropdownModule,
    InputNumberModule,
    InputTextModule,
    TabViewModule,
    TagModule
  ],
  template: `
    <div class="page-header">
      <div>
        <h1 class="page-title">Finansal İşlem Merkezi</h1>
        <p class="page-subtitle">IBAN ile para transferi, para yükleme ve para çekme işlemlerinizi anlık gerçekleştirin.</p>
      </div>
    </div>

    <div class="transfer-layout">
      <section class="surface-card">
        <p-tabView>
          <!-- TRANSFER TAB -->
          <p-tabPanel header="IBAN ile Transfer">
            <form [formGroup]="transferForm" (ngSubmit)="submitTransfer()" novalidate>
              <div class="field-group">
                <label for="tr-source">Gönderen Hesap <span aria-hidden="true">*</span></label>
                <p-dropdown
                  inputId="tr-source"
                  formControlName="sourceAccountId"
                  [options]="accounts()"
                  optionValue="id"
                  placeholder="Hesap seçiniz"
                  (onShow)="loadAccounts()"
                  styleClass="w-full"
                >
                  <ng-template let-a pTemplate="selectedItem">
                    {{ a.accountName }} — {{ formatMoney(a.balance, a.currency) }}
                  </ng-template>
                  <ng-template let-a pTemplate="item">
                    <div class="opt-row">
                      <span>{{ a.accountName }} ({{ a.status }})</span>
                      <strong>{{ formatMoney(a.balance, a.currency) }}</strong>
                    </div>
                  </ng-template>
                </p-dropdown>
              </div>

              <div class="field-group">
                <label for="tr-iban">Alıcı IBAN <span aria-hidden="true">*</span></label>
                <div class="iban-input-row">
                  <input
                    pInputText
                    id="tr-iban"
                    formControlName="targetIban"
                    placeholder="TR..."
                    class="mono w-full"
                    (blur)="lookupIban()"
                  />
                  <button
                    pButton
                    type="button"
                    label="Doğrula"
                    icon="pi pi-search"
                    severity="secondary"
                    [outlined]="true"
                    (click)="lookupIban()"
                  ></button>
                </div>
                <div class="recipient-pill" *ngIf="recipientLookup() as rec">
                  <i class="pi pi-verified" aria-hidden="true"></i>
                  <span>Alıcı: <strong>{{ rec.customerFullName }}</strong> ({{ rec.accountName }} · {{ rec.currency }})</span>
                  <p-tag
                    [value]="rec.status === 'ACTIVE' ? 'Aktif' : 'Pasif'"
                    [severity]="rec.status === 'ACTIVE' ? 'success' : 'danger'"
                  ></p-tag>
                </div>
                <div class="quick-ibans">
                  <span>Hızlı Alıcı Demo IBAN:</span>
                  <button type="button" class="chip-btn" (click)="fillDemoIban('TR550006100519786457841328')">
                    Ayşe Kaya
                  </button>
                  <button type="button" class="chip-btn" (click)="fillDemoIban('TR330006100519786457841326')">
                    Ahmet Yılmaz
                  </button>
                  <button type="button" class="chip-btn" (click)="fillDemoIban('TR770006100519786457841330')">
                    Pasif Hesap Testi
                  </button>
                </div>
              </div>

              <div class="field-group">
                <label for="tr-amount">Tutar <span aria-hidden="true">*</span></label>
                <p-inputNumber
                  inputId="tr-amount"
                  formControlName="amount"
                  mode="decimal"
                  [minFractionDigits]="2"
                  [maxFractionDigits]="2"
                  [min]="0.01"
                  locale="tr-TR"
                  styleClass="w-full"
                ></p-inputNumber>
              </div>

              <div class="field-group">
                <label for="tr-desc">Açıklama</label>
                <input pInputText id="tr-desc" formControlName="description" placeholder="Örn: Kira ödemesi" />
              </div>

              <button
                pButton
                type="submit"
                label="Transferi Gerçekleştir"
                icon="pi pi-send"
                class="w-full"
                [loading]="submitting()"
              ></button>
            </form>
          </p-tabPanel>

          <!-- DEPOSIT TAB -->
          <p-tabPanel header="Para Yükle">
            <form [formGroup]="depositForm" (ngSubmit)="submitDeposit()" novalidate>
              <div class="field-group">
                <label for="dep-acc">Hedef Hesap <span aria-hidden="true">*</span></label>
                <p-dropdown
                  inputId="dep-acc"
                  formControlName="accountId"
                  [options]="accounts()"
                  optionValue="id"
                  placeholder="Hesap seçiniz"
                  (onShow)="loadAccounts()"
                  styleClass="w-full"
                >
                  <ng-template let-a pTemplate="selectedItem">
                    {{ a.accountName }} — {{ formatMoney(a.balance, a.currency) }}
                  </ng-template>
                  <ng-template let-a pTemplate="item">
                    {{ a.accountName }} — {{ formatMoney(a.balance, a.currency) }}
                  </ng-template>
                </p-dropdown>
              </div>
              <div class="field-group">
                <label for="dep-amt">Yüklenecek Tutar <span aria-hidden="true">*</span></label>
                <p-inputNumber
                  inputId="dep-amt"
                  formControlName="amount"
                  mode="decimal"
                  [minFractionDigits]="2"
                  [maxFractionDigits]="2"
                  [min]="0.01"
                  locale="tr-TR"
                  styleClass="w-full"
                ></p-inputNumber>
              </div>
              <div class="field-group">
                <label for="dep-desc">Açıklama</label>
                <input pInputText id="dep-desc" formControlName="description" placeholder="Örn: Nakit yatırım" />
              </div>
              <button
                pButton
                type="submit"
                label="Para Yükle"
                icon="pi pi-arrow-down-left"
                severity="success"
                class="w-full"
                [loading]="submitting()"
              ></button>
            </form>
          </p-tabPanel>

          <!-- WITHDRAW TAB -->
          <p-tabPanel header="Para Çek">
            <form [formGroup]="withdrawForm" (ngSubmit)="submitWithdraw()" novalidate>
              <div class="field-group">
                <label for="wd-acc">Kaynak Hesap <span aria-hidden="true">*</span></label>
                <p-dropdown
                  inputId="wd-acc"
                  formControlName="accountId"
                  [options]="accounts()"
                  optionValue="id"
                  placeholder="Hesap seçiniz"
                  (onShow)="loadAccounts()"
                  styleClass="w-full"
                >
                  <ng-template let-a pTemplate="selectedItem">
                    {{ a.accountName }} — {{ formatMoney(a.balance, a.currency) }}
                  </ng-template>
                  <ng-template let-a pTemplate="item">
                    {{ a.accountName }} — {{ formatMoney(a.balance, a.currency) }}
                  </ng-template>
                </p-dropdown>
              </div>
              <div class="field-group">
                <label for="wd-amt">Çekilecek Tutar <span aria-hidden="true">*</span></label>
                <p-inputNumber
                  inputId="wd-amt"
                  formControlName="amount"
                  mode="decimal"
                  [minFractionDigits]="2"
                  [maxFractionDigits]="2"
                  [min]="0.01"
                  locale="tr-TR"
                  styleClass="w-full"
                ></p-inputNumber>
              </div>
              <div class="field-group">
                <label for="wd-desc">Açıklama</label>
                <input pInputText id="wd-desc" formControlName="description" placeholder="Örn: ATM nakit çekim" />
              </div>
              <button
                pButton
                type="submit"
                label="Para Çek"
                icon="pi pi-arrow-up-right"
                severity="warning"
                class="w-full"
                [loading]="submitting()"
              ></button>
            </form>
          </p-tabPanel>
        </p-tabView>
      </section>

      <!-- Receipt / Live Feedback Card -->
      <aside class="surface-card receipt-card">
        <h2>Son İşlem Dekontu</h2>
        <ng-container *ngIf="lastReceipt() as tx; else noReceipt">
          <div class="receipt-badge">
            <p-tag value="İŞLEM BAŞARILI" severity="success" icon="pi pi-check-circle"></p-tag>
          </div>
          <dl class="receipt-list">
            <dt>Referans No</dt>
            <dd class="mono">{{ tx.referenceNo }}</dd>

            <dt>İşlem Türü</dt>
            <dd>{{ typeLabel(tx.transactionType) }}</dd>

            <dt>Tutar</dt>
            <dd><strong>{{ formatMoney(tx.amount) }}</strong></dd>

            <dt *ngIf="tx.sourceIban">Gönderen IBAN</dt>
            <dd *ngIf="tx.sourceIban" class="mono">{{ formatIban(tx.sourceIban) }}</dd>

            <dt *ngIf="tx.targetIban">Alıcı IBAN</dt>
            <dd *ngIf="tx.targetIban" class="mono">{{ formatIban(tx.targetIban) }}</dd>

            <dt>Tarih</dt>
            <dd>{{ tx.completedAt | date: 'dd.MM.yyyy HH:mm:ss' }}</dd>
          </dl>
        </ng-container>
        <ng-template #noReceipt>
          <p class="empty-receipt">
            Bir yükleme, çekim veya IBAN transferi tamamladığınızda benzersiz referans numaralı işlem dekontu burada görünür.
            Başarısız işlem denemeleri (ör. yetersiz bakiye veya pasif hesap) yine de denetim kaydı olarak geçmişe işlenir.
          </p>
        </ng-template>
      </aside>
    </div>
  `,
  styles: [`
    .transfer-layout {
      display: grid;
      grid-template-columns: 1.35fr 0.9fr;
      gap: 1.25rem;
      align-items: start;
    }
    .opt-row { display: flex; justify-content: space-between; width: 100%; gap: 1rem; }
    .iban-input-row { display: flex; gap: 0.5rem; }
    .recipient-pill {
      margin-top: 0.5rem;
      padding: 0.55rem 0.75rem;
      border-radius: 8px;
      background: #f0fdfa;
      border: 1px solid #99f6e4;
      display: flex;
      align-items: center;
      gap: 0.5rem;
      font-size: 0.85rem;
      flex-wrap: wrap;
    }
    .quick-ibans {
      display: flex;
      flex-wrap: wrap;
      align-items: center;
      gap: 0.45rem;
      margin-top: 0.5rem;
      font-size: 0.78rem;
      color: var(--yui-muted);
    }
    .chip-btn {
      border: 1px solid var(--yui-border);
      background: #f8fafc;
      border-radius: 999px;
      padding: 0.2rem 0.6rem;
      font-size: 0.75rem;
      cursor: pointer;
      color: var(--yui-text);
    }
    .chip-btn:hover { border-color: var(--yui-accent); color: var(--yui-accent); }
    .receipt-card h2 { margin: 0 0 1rem; font-size: 1.05rem; }
    .receipt-badge { margin-bottom: 1rem; }
    .receipt-list {
      display: grid;
      grid-template-columns: auto 1fr;
      gap: 0.6rem 1rem;
      margin: 0;
      font-size: 0.88rem;
    }
    .receipt-list dt { color: var(--yui-muted); font-weight: 600; }
    .receipt-list dd { margin: 0; text-align: right; word-break: break-all; }
    .empty-receipt { color: var(--yui-muted); font-size: 0.9rem; line-height: 1.5; margin: 0; }
    @media (max-width: 960px) {
      .transfer-layout { grid-template-columns: 1fr; }
    }
  `]
})
export class TransfersComponent implements OnInit {
  private readonly api = inject(FinanceApiService);
  private readonly fb = inject(FormBuilder);
  private readonly messages = inject(MessageService);

  readonly accounts = signal<Account[]>([]);
  readonly recipientLookup = signal<AccountLookup | null>(null);
  readonly lastReceipt = signal<Transaction | null>(null);
  readonly submitting = signal(false);

  readonly formatMoney = formatMoney;
  readonly formatIban = formatIban;
  readonly typeLabel = transactionTypeLabel;

  readonly transferForm = this.fb.group({
    sourceAccountId: [null as number | null, Validators.required],
    targetIban: ['', Validators.required],
    amount: [null as number | null, [Validators.required, Validators.min(0.01)]],
    description: ['']
  });

  readonly depositForm = this.fb.group({
    accountId: [null as number | null, Validators.required],
    amount: [null as number | null, [Validators.required, Validators.min(0.01)]],
    description: ['']
  });

  readonly withdrawForm = this.fb.group({
    accountId: [null as number | null, Validators.required],
    amount: [null as number | null, [Validators.required, Validators.min(0.01)]],
    description: ['']
  });

  constructor() {
    registerWindowReturnRefresh(() => this.loadAccounts());
  }

  ngOnInit() {
    this.loadAccounts();
  }

  loadAccounts() {
    this.api.listAccounts(0, 100).subscribe((res) => {
      this.accounts.set(res.content);
      const firstActive = res.content.find((a) => a.status === 'ACTIVE');
      if (firstActive) {
        if (!this.transferForm.value.sourceAccountId) {
          this.transferForm.patchValue({ sourceAccountId: firstActive.id });
        }
        if (!this.depositForm.value.accountId) {
          this.depositForm.patchValue({ accountId: firstActive.id });
        }
        if (!this.withdrawForm.value.accountId) {
          this.withdrawForm.patchValue({ accountId: firstActive.id });
        }
      }
    });
  }

  fillDemoIban(iban: string) {
    this.transferForm.patchValue({ targetIban: iban });
    this.lookupIban();
  }

  lookupIban() {
    const iban = (this.transferForm.value.targetIban || '').trim();
    if (!iban) {
      this.recipientLookup.set(null);
      return;
    }
    this.api.lookupByIban(iban).subscribe({
      next: (res) => this.recipientLookup.set(res),
      error: () => {
        this.recipientLookup.set(null);
        this.messages.add({ severity: 'warn', summary: 'IBAN Bulunamadı', detail: 'Girilen IBAN ile hesap eşleşmedi.' });
      }
    });
  }

  submitTransfer() {
    if (this.transferForm.invalid) {
      this.transferForm.markAllAsTouched();
      return;
    }
    const raw = this.transferForm.getRawValue();
    this.submitting.set(true);
    this.api
      .transfer(
        {
          sourceAccountId: raw.sourceAccountId!,
          targetIban: raw.targetIban!,
          amount: raw.amount!,
          description: raw.description || undefined,
          expectedVersion: this.accountVersionFor(raw.sourceAccountId!)
        },
        crypto.randomUUID()
      )
      .subscribe({
        next: (tx) => this.handleSuccess(tx, 'Transfer tamamlandı.'),
        error: (err) => this.handleError(err)
      });
  }

  submitDeposit() {
    if (this.depositForm.invalid) {
      this.depositForm.markAllAsTouched();
      return;
    }
    const raw = this.depositForm.getRawValue();
    this.submitting.set(true);
    this.api
      .deposit(
        {
          accountId: raw.accountId!,
          amount: raw.amount!,
          description: raw.description || undefined,
          expectedVersion: this.accountVersionFor(raw.accountId!)
        },
        crypto.randomUUID()
      )
      .subscribe({
        next: (tx) => this.handleSuccess(tx, 'Para yükleme tamamlandı.'),
        error: (err) => this.handleError(err)
      });
  }

  submitWithdraw() {
    if (this.withdrawForm.invalid) {
      this.withdrawForm.markAllAsTouched();
      return;
    }
    const raw = this.withdrawForm.getRawValue();
    this.submitting.set(true);
    this.api
      .withdraw(
        {
          accountId: raw.accountId!,
          amount: raw.amount!,
          description: raw.description || undefined,
          expectedVersion: this.accountVersionFor(raw.accountId!)
        },
        crypto.randomUUID()
      )
      .subscribe({
        next: (tx) => this.handleSuccess(tx, 'Para çekme tamamlandı.'),
        error: (err) => this.handleError(err)
      });
  }

  private accountVersionFor(accountId: number): number | undefined {
    return this.accounts().find((a) => a.id === accountId)?.version;
  }

  private handleSuccess(tx: Transaction, detail: string) {
    this.submitting.set(false);
    this.lastReceipt.set(tx);
    this.messages.add({ severity: 'success', summary: tx.referenceNo, detail });
    this.loadAccounts();
  }

  private handleError(err: unknown) {
    this.submitting.set(false);
    const anyErr = err as { error?: { errorCode?: string } };
    if (anyErr?.error?.errorCode === 'STALE_ACCOUNT_STATE') {
      this.messages.add({
        severity: 'warn',
        summary: 'Hesapta İşlem Gerçekleşti',
        detail: extractApiError(err),
        life: 6000
      });
      this.loadAccounts();
      return;
    }
    this.messages.add({ severity: 'error', summary: 'İşlem Reddedildi', detail: extractApiError(err) });
  }
}
