import { CommonModule } from '@angular/common';
import { Component, OnInit, computed, inject, signal } from '@angular/core';
import { FormsModule } from '@angular/forms';
import { ActivatedRoute } from '@angular/router';
import { ButtonModule } from 'primeng/button';
import { CalendarModule } from 'primeng/calendar';
import { ChartModule } from 'primeng/chart';
import { DialogModule } from 'primeng/dialog';
import { DropdownModule } from 'primeng/dropdown';
import { InputNumberModule } from 'primeng/inputnumber';
import { TableModule } from 'primeng/table';
import { TagModule } from 'primeng/tag';
import {
  Account,
  AccountHistoryItem,
  AccountReport,
  TransactionDetail,
  TransactionStatus,
  TransactionType
} from '../../core/models/api.models';
import { FinanceApiService } from '../../core/services/finance-api.service';
import {
  formatIban,
  formatMoney,
  transactionStatusMeta,
  transactionTypeLabel
} from '../../core/utils/formatters';
import { registerWindowReturnRefresh } from '../../core/utils/window-refresh';

@Component({
  selector: 'app-history',
  standalone: true,
  imports: [
    CommonModule,
    FormsModule,
    ButtonModule,
    CalendarModule,
    ChartModule,
    DialogModule,
    DropdownModule,
    InputNumberModule,
    TableModule,
    TagModule
  ],
  template: `
    <div class="page-header">
      <div>
        <h1 class="page-title">İşlem Geçmişi ve Hesap Raporu</h1>
        <p class="page-subtitle">Hesap bazlı filtreleme, sıralama, sayfalama ve başarısız işlem denetim kayıtları.</p>
      </div>
    </div>

    <!-- Selected Account Report Summary + Success Ratio Chart -->
    <div class="report-hero" *ngIf="accountReport() as rep">
      <div class="report-kpis">
        <div class="kpi-card">
          <span class="kpi-label">Güncel Bakiye ({{ rep.accountName }})</span>
          <span class="kpi-value">{{ formatMoney(rep.currentBalance, rep.currency) }}</span>
        </div>
        <div class="kpi-card">
          <span class="kpi-label">Net Akış</span>
          <span class="kpi-value">{{ formatMoney(rep.netFlow, rep.currency) }}</span>
          <span class="kpi-sub">Toplam {{ rep.totalTransactions }} işlem</span>
        </div>
        <div class="kpi-card">
          <span class="kpi-label">Hesaba Toplam Giriş</span>
          <span class="kpi-value inflow">{{ formatMoney(rep.totalInflow, rep.currency) }}</span>
        </div>
        <div class="kpi-card">
          <span class="kpi-label">Hesaptan Toplam Çıkış</span>
          <span class="kpi-value outflow">{{ formatMoney(rep.totalOutflow, rep.currency) }}</span>
        </div>
      </div>

      <section class="surface-card chart-card">
        <div class="chart-head">
          <h2>Başarı / Hata Dağılımı</h2>
          <p-tag
            [value]="'%' + successRate() + ' Başarı'"
            [severity]="rep.failedCount === 0 ? 'success' : 'info'"
          ></p-tag>
        </div>
        <div class="doughnut-wrap" *ngIf="rep.successCount + rep.failedCount > 0; else noChartData">
          <p-chart type="doughnut" [data]="ratioChartData()" [options]="ratioChartOptions" height="175px"></p-chart>
        </div>
        <ng-template #noChartData>
          <p class="empty-chart">Bu hesap için henüz tamamlanmış veya başarısız işlem bulunmuyor.</p>
        </ng-template>
      </section>
    </div>

    <!-- Filter Bar -->
    <section class="surface-card filter-card">
      <div role="search">
        <div class="filters-grid">
          <div class="field-group">
            <label for="hist-acc">Hesap</label>
            <p-dropdown
              inputId="hist-acc"
              [options]="accounts()"
              [(ngModel)]="selectedAccountId"
              optionValue="id"
              placeholder="Hesap seçiniz"
              (ngModelChange)="onAccountChanged()"
              styleClass="w-full"
            >
              <ng-template let-a pTemplate="selectedItem">
                {{ a.accountName }} ({{ a.iban.slice(-6) }})
              </ng-template>
              <ng-template let-a pTemplate="item">
                {{ a.accountName }} — {{ formatMoney(a.balance, a.currency) }}
              </ng-template>
            </p-dropdown>
          </div>

          <div class="field-group">
            <label for="hist-type">İşlem Türü</label>
            <p-dropdown
              inputId="hist-type"
              [options]="typeOptions"
              [(ngModel)]="filterType"
              [showClear]="true"
              placeholder="Tümü"
              styleClass="w-full"
            ></p-dropdown>
          </div>

          <div class="field-group">
            <label for="hist-status">Durum</label>
            <p-dropdown
              inputId="hist-status"
              [options]="statusOptions"
              [(ngModel)]="filterStatus"
              [showClear]="true"
              placeholder="Tümü"
              styleClass="w-full"
            ></p-dropdown>
          </div>

          <div class="field-group">
            <label for="hist-min">Min Tutar</label>
            <p-inputNumber inputId="hist-min" [(ngModel)]="minAmount" [min]="0" styleClass="w-full"></p-inputNumber>
          </div>

          <div class="field-group">
            <label for="hist-max">Max Tutar</label>
            <p-inputNumber inputId="hist-max" [(ngModel)]="maxAmount" [min]="0" styleClass="w-full"></p-inputNumber>
          </div>

          <div class="field-group">
            <label for="hist-from">Başlangıç Tarihi</label>
            <p-calendar inputId="hist-from" [(ngModel)]="fromDate" dateFormat="dd.mm.yy" [showClear]="true" styleClass="w-full"></p-calendar>
          </div>

          <div class="field-group">
            <label for="hist-to">Bitiş Tarihi</label>
            <p-calendar inputId="hist-to" [(ngModel)]="toDate" dateFormat="dd.mm.yy" [showClear]="true" styleClass="w-full"></p-calendar>
          </div>

          <div class="filter-actions">
            <button pButton type="button" label="Filtrele" icon="pi pi-filter" (click)="applyFilters()"></button>
            <button pButton type="button" label="Temizle" severity="secondary" [outlined]="true" (click)="resetFilters()"></button>
            <button pButton type="button" icon="pi pi-refresh" severity="secondary" [outlined]="true" aria-label="Yenile" (click)="refreshAccountAndHistory()"></button>
          </div>
        </div>
      </div>
    </section>

    <!-- Paginated History Table -->
    <section class="surface-card">
      <div tabindex="0" role="region" aria-label="Hesap işlem geçmişi tablosu">
        <p-table
          [value]="historyItems()"
          [lazy]="true"
          [paginator]="true"
          [rows]="pageSize"
          [totalRecords]="totalRecords()"
          [loading]="loading()"
          (onLazyLoad)="onLazyLoad($event)"
          styleClass="p-datatable-sm"
          [tableStyle]="{ 'min-width': '58rem' }"
        >
          <ng-template pTemplate="header">
            <tr>
              <th pSortableColumn="createdAt">Tarih <p-sortIcon field="createdAt"></p-sortIcon></th>
              <th>Referans No</th>
              <th pSortableColumn="transactionType">Tür <p-sortIcon field="transactionType"></p-sortIcon></th>
              <th>Yön</th>
              <th>Karşı IBAN</th>
              <th pSortableColumn="amount">Tutar <p-sortIcon field="amount"></p-sortIcon></th>
              <th>Sonraki Bakiye</th>
              <th pSortableColumn="status">Durum <p-sortIcon field="status"></p-sortIcon></th>
              <th>Detay</th>
            </tr>
          </ng-template>
          <ng-template pTemplate="body" let-row>
            <tr>
              <td>{{ row.createdAt | date: 'dd.MM.yyyy HH:mm' }}</td>
              <td class="mono">{{ row.referenceNo }}</td>
              <td>{{ typeLabel(row.transactionType) }}</td>
              <td>
                <span [class]="row.direction === 'CREDIT' ? 'dir-in' : 'dir-out'">
                  <i [class]="row.direction === 'CREDIT' ? 'pi pi-arrow-down-left' : 'pi pi-arrow-up-right'" aria-hidden="true"></i>
                  {{ row.direction === 'CREDIT' ? 'Giriş' : 'Çıkış' }}
                </span>
              </td>
              <td class="mono">{{ formatIban(row.counterpartyIban) }}</td>
              <td><strong>{{ formatMoney(row.amount) }}</strong></td>
              <td>{{ formatMoney(row.balanceAfter) }}</td>
              <td>
                <p-tag
                  [value]="statusMeta(row.status).label"
                  [severity]="statusMeta(row.status).severity"
                  [icon]="statusMeta(row.status).icon"
                ></p-tag>
              </td>
              <td>
                <button
                  pButton
                  type="button"
                  icon="pi pi-eye"
                  size="small"
                  [text]="true"
                  aria-label="İşlem detayını görüntüle"
                  (click)="openDetail(row.referenceNo)"
                ></button>
              </td>
            </tr>
          </ng-template>
          <ng-template pTemplate="emptymessage">
            <tr>
              <td colspan="9" class="empty-cell">Seçilen kriterlere uygun işlem kaydı bulunamadı.</td>
            </tr>
          </ng-template>
        </p-table>
      </div>
    </section>

    <!-- Transaction Detail Modal -->
    <p-dialog
      [(visible)]="detailVisible"
      header="İşlem Detayı ve Muhasebe Hareketleri"
      [modal]="true"
      [style]="{ width: '600px', maxWidth: '95vw' }"
    >
      <ng-container *ngIf="selectedDetail() as d">
        <dl class="detail-grid">
          <dt>Referans No</dt>
          <dd class="mono">{{ d.referenceNo }}</dd>

          <dt>Tür / Durum</dt>
          <dd>
            {{ typeLabel(d.transactionType) }} —
            <p-tag [value]="statusMeta(d.status).label" [severity]="statusMeta(d.status).severity"></p-tag>
          </dd>

          <dt>Tutar</dt>
          <dd><strong>{{ formatMoney(d.amount) }}</strong></dd>

          <dt *ngIf="d.sourceIban">Gönderen IBAN</dt>
          <dd *ngIf="d.sourceIban" class="mono">{{ formatIban(d.sourceIban) }}</dd>

          <dt *ngIf="d.targetIban">Alıcı IBAN</dt>
          <dd *ngIf="d.targetIban" class="mono">{{ formatIban(d.targetIban) }}</dd>

          <dt>Açıklama</dt>
          <dd>{{ d.description || '—' }}</dd>

          <dt *ngIf="d.failureReason">Hata Nedeni</dt>
          <dd *ngIf="d.failureReason" class="err-reason">{{ d.failureReason }}</dd>
        </dl>

        <h3 class="legs-title" *ngIf="d.entries.length > 0">Defter Kayıtları (Account Entries)</h3>
        <p-table *ngIf="d.entries.length > 0" [value]="d.entries" styleClass="p-datatable-sm">
          <ng-template pTemplate="header">
            <tr>
              <th>IBAN</th>
              <th>Hareket</th>
              <th>Tutar</th>
              <th>İşlem Sonrası Bakiye</th>
            </tr>
          </ng-template>
          <ng-template pTemplate="body" let-leg>
            <tr>
              <td class="mono">{{ formatIban(leg.iban) }}</td>
              <td>{{ leg.entryType }}</td>
              <td>{{ formatMoney(leg.amount) }}</td>
              <td>{{ formatMoney(leg.balanceAfter) }}</td>
            </tr>
          </ng-template>
        </p-table>
      </ng-container>
    </p-dialog>
  `,
  styles: [`
    .inflow, .dir-in { color: #059669; font-weight: 600; }
    .outflow, .dir-out { color: #dc2626; font-weight: 600; }
    .report-hero {
      display: grid;
      grid-template-columns: 1.55fr 1fr;
      gap: 1rem;
      margin-bottom: 1.25rem;
      align-items: stretch;
    }
    .report-kpis {
      display: grid;
      grid-template-columns: repeat(2, minmax(0, 1fr));
      gap: 1rem;
    }
    .kpi-sub { font-size: 0.78rem; color: var(--yui-muted); font-weight: 500; }
    .chart-card {
      display: flex;
      flex-direction: column;
      justify-content: space-between;
    }
    .chart-head {
      display: flex;
      justify-content: space-between;
      align-items: center;
      gap: 0.5rem;
      margin-bottom: 0.5rem;
    }
    .chart-head h2 { margin: 0; font-size: 0.98rem; font-weight: 700; }
    .doughnut-wrap { max-width: 260px; width: 100%; margin: 0 auto; }
    .empty-chart { color: var(--yui-muted); font-size: 0.85rem; margin: 2rem 0; text-align: center; }
    .filter-card { margin-bottom: 1.25rem; }
    @media (max-width: 960px) {
      .report-hero { grid-template-columns: 1fr; }
    }
    @media (max-width: 560px) {
      .report-kpis { grid-template-columns: 1fr; }
    }
    .filters-grid {
      display: grid;
      grid-template-columns: repeat(auto-fill, minmax(190px, 1fr));
      gap: 0.85rem;
      align-items: end;
    }
    .filters-grid .field-group { margin-bottom: 0; }
    .filter-actions { display: flex; gap: 0.5rem; align-items: center; }
    .empty-cell { text-align: center; padding: 2rem; color: var(--yui-muted); }
    .detail-grid {
      display: grid;
      grid-template-columns: 150px 1fr;
      gap: 0.55rem 1rem;
      margin: 0 0 1.25rem;
      font-size: 0.9rem;
    }
    .detail-grid dt { color: var(--yui-muted); font-weight: 600; }
    .detail-grid dd { margin: 0; word-break: break-word; }
    .err-reason { color: #dc2626; font-weight: 600; }
    .legs-title { font-size: 0.95rem; margin: 0 0 0.5rem; }
  `]
})
export class HistoryComponent implements OnInit {
  private readonly api = inject(FinanceApiService);
  private readonly route = inject(ActivatedRoute);

  readonly accounts = signal<Account[]>([]);
  readonly historyItems = signal<AccountHistoryItem[]>([]);
  readonly accountReport = signal<AccountReport | null>(null);
  readonly selectedDetail = signal<TransactionDetail | null>(null);
  readonly totalRecords = signal(0);
  readonly loading = signal(false);

  readonly successRate = computed(() => {
    const rep = this.accountReport();
    if (!rep) return 0;
    const total = rep.successCount + rep.failedCount;
    return total === 0 ? 0 : Math.round((rep.successCount / total) * 1000) / 10;
  });

  readonly ratioChartData = computed(() => {
    const rep = this.accountReport();
    if (!rep) return {};
    return {
      labels: ['Başarılı', 'Başarısız'],
      datasets: [
        {
          data: [rep.successCount, rep.failedCount],
          backgroundColor: ['#10b981', '#ef4444'],
          hoverBackgroundColor: ['#059669', '#dc2626'],
          borderWidth: 0
        }
      ]
    };
  });

  readonly ratioChartOptions = {
    responsive: true,
    maintainAspectRatio: false,
    cutout: '64%',
    plugins: {
      legend: {
        position: 'bottom',
        labels: { boxWidth: 12, padding: 12 }
      }
    }
  };

  selectedAccountId: number | null = null;
  filterType: TransactionType | null = null;
  filterStatus: TransactionStatus | null = null;
  minAmount: number | null = null;
  maxAmount: number | null = null;
  fromDate: Date | null = null;
  toDate: Date | null = null;
  pageSize = 10;
  currentPage = 0;
  sortBy = 'createdAt';
  sortDir: 'asc' | 'desc' = 'desc';
  detailVisible = false;

  readonly typeOptions = [
    { label: 'Para Yükleme (DEPOSIT)', value: 'DEPOSIT' },
    { label: 'Para Çekme (WITHDRAW)', value: 'WITHDRAW' },
    { label: 'Para Transferi (TRANSFER)', value: 'TRANSFER' }
  ];
  readonly statusOptions = [
    { label: 'Başarılı (SUCCESS)', value: 'SUCCESS' },
    { label: 'Başarısız (FAILED)', value: 'FAILED' },
    { label: 'Beklemede (PENDING)', value: 'PENDING' }
  ];

  readonly formatMoney = formatMoney;
  readonly formatIban = formatIban;
  readonly typeLabel = transactionTypeLabel;
  readonly statusMeta = transactionStatusMeta;

  constructor() {
    registerWindowReturnRefresh(() => this.refreshAccountAndHistory());
  }

  ngOnInit() {
    const paramId = Number(this.route.snapshot.queryParamMap.get('accountId'));
    this.api.listAccounts(0, 100).subscribe((res) => {
      this.accounts.set(res.content);
      if (paramId && res.content.some((a) => a.id === paramId)) {
        this.selectedAccountId = paramId;
      } else if (res.content.length > 0) {
        this.selectedAccountId = res.content[0].id;
      }
      if (this.selectedAccountId) {
        this.onAccountChanged();
      }
    });
  }

  refreshAccountAndHistory() {
    if (this.selectedAccountId) {
      this.api.listAccounts(0, 100).subscribe((res) => this.accounts.set(res.content));
      this.loadAccountReport();
      this.loadHistory();
    }
  }

  onAccountChanged() {
    this.currentPage = 0;
    this.loadAccountReport();
    this.loadHistory();
  }

  applyFilters() {
    this.currentPage = 0;
    this.loadHistory();
  }

  resetFilters() {
    this.filterType = null;
    this.filterStatus = null;
    this.minAmount = null;
    this.maxAmount = null;
    this.fromDate = null;
    this.toDate = null;
    this.applyFilters();
  }

  onLazyLoad(event: {
    first?: number | null;
    rows?: number | null;
    sortField?: string | string[] | null;
    sortOrder?: number | null;
  }) {
    const first = event.first ?? 0;
    const rows = event.rows ?? 10;
    this.pageSize = rows;
    this.currentPage = Math.floor(first / rows);
    if (typeof event.sortField === 'string' && event.sortField) {
      this.sortBy = event.sortField;
      this.sortDir = event.sortOrder === 1 ? 'asc' : 'desc';
    }
    if (this.selectedAccountId) {
      this.loadHistory();
    }
  }

  loadHistory() {
    if (!this.selectedAccountId) {
      return;
    }
    this.loading.set(true);
    const fromIso = this.fromDate ? new Date(this.fromDate.setHours(0, 0, 0, 0)).toISOString() : undefined;
    const toIso = this.toDate ? new Date(this.toDate.setHours(23, 59, 59, 999)).toISOString() : undefined;

    this.api
      .getAccountHistory(this.selectedAccountId, {
        from: fromIso,
        to: toIso,
        type: this.filterType,
        status: this.filterStatus,
        minAmount: this.minAmount,
        maxAmount: this.maxAmount,
        page: this.currentPage,
        size: this.pageSize,
        sortBy: this.sortBy,
        sortDir: this.sortDir
      })
      .subscribe({
        next: (res) => {
          this.historyItems.set(res.content);
          this.totalRecords.set(res.totalElements);
          this.loading.set(false);
        },
        error: () => this.loading.set(false)
      });
  }

  loadAccountReport() {
    if (!this.selectedAccountId) {
      return;
    }
    this.api.getAccountReport(this.selectedAccountId).subscribe((rep) => this.accountReport.set(rep));
  }

  openDetail(referenceNo: string) {
    this.api.getTransactionDetail(referenceNo).subscribe((detail) => {
      this.selectedDetail.set(detail);
      this.detailVisible = true;
    });
  }
}
