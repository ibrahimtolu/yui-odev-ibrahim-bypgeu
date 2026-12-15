import { CommonModule } from '@angular/common';
import { Component, OnInit, inject, signal } from '@angular/core';
import { FormsModule } from '@angular/forms';
import { RouterLink } from '@angular/router';
import { ButtonModule } from 'primeng/button';
import { ChartModule } from 'primeng/chart';
import { SelectButtonModule } from 'primeng/selectbutton';
import { TableModule } from 'primeng/table';
import { TagModule } from 'primeng/tag';
import {
  Account,
  PeriodicReportItem,
  ReportPeriod,
  SummaryReport,
  Transaction
} from '../../core/models/api.models';
import { AuthService } from '../../core/services/auth.service';
import { FinanceApiService } from '../../core/services/finance-api.service';
import {
  formatIban,
  formatMoney,
  transactionStatusMeta,
  transactionTypeLabel
} from '../../core/utils/formatters';
import { registerWindowReturnRefresh } from '../../core/utils/window-refresh';

@Component({
  selector: 'app-dashboard',
  standalone: true,
  imports: [
    CommonModule,
    FormsModule,
    RouterLink,
    ButtonModule,
    ChartModule,
    SelectButtonModule,
    TableModule,
    TagModule
  ],
  template: `
    <div class="page-header">
      <div>
        <h1 class="page-title">Genel Bakış</h1>
        <p class="page-subtitle">
          {{ auth.isAdmin() ? 'Tüm sistem finansal özeti ve işlem istatistikleri' : 'Hesaplarınız ve işlem özetiniz' }}
        </p>
      </div>
      <div class="header-actions">
        <button
          pButton
          type="button"
          label="Yenile"
          icon="pi pi-refresh"
          [outlined]="true"
          severity="secondary"
          (click)="refreshAll()"
        ></button>
        <a pButton label="Yeni Transfer" icon="pi pi-send" routerLink="/transfers"></a>
      </div>
    </div>

    <div class="kpi-grid" *ngIf="summary() as s">
      <div class="kpi-card">
        <span class="kpi-label">Toplam Para Girişi</span>
        <span class="kpi-value inflow">{{ formatMoney(s.totalInflow) }}</span>
        <span class="kpi-hint">Başarılı kredi hareketleri</span>
      </div>
      <div class="kpi-card">
        <span class="kpi-label">Toplam Para Çıkışı</span>
        <span class="kpi-value outflow">{{ formatMoney(s.totalOutflow) }}</span>
        <span class="kpi-hint">Başarılı borç hareketleri</span>
      </div>
      <div class="kpi-card">
        <span class="kpi-label">Net Akış</span>
        <span class="kpi-value">{{ formatMoney(s.netFlow) }}</span>
        <span class="kpi-hint">Giriş - Çıkış farkı</span>
      </div>
      <div class="kpi-card">
        <span class="kpi-label">İşlem İstatistikleri</span>
        <span class="kpi-value">%{{ s.successRatePercent }}</span>
        <span class="kpi-hint">
          {{ s.successCount }} Başarılı / {{ s.failedCount }} Başarısız ({{ s.totalTransactions }} toplam)
        </span>
      </div>
    </div>

    <div class="dashboard-grid">
      <section class="surface-card">
        <div class="card-head">
          <h2>Dönemsel Giriş &amp; Çıkış Raporu</h2>
          <p-selectButton
            [options]="periodOptions"
            [(ngModel)]="selectedPeriod"
            (ngModelChange)="loadPeriodic()"
            optionLabel="label"
            optionValue="value"
          ></p-selectButton>
        </div>
        <p-chart type="bar" [data]="chartData()" [options]="chartOptions" height="280px"></p-chart>
      </section>

      <section class="surface-card">
        <div class="card-head">
          <h2>{{ auth.isAdmin() ? 'Öne Çıkan Hesaplar' : 'Hesaplarım' }}</h2>
          <a routerLink="/accounts" class="text-link">Tümünü Gör</a>
        </div>
        <div class="account-list">
          <div class="account-mini" *ngFor="let acc of accounts().slice(0, 5)">
            <div>
              <div class="acc-name">{{ acc.accountName }}</div>
              <div class="acc-iban mono">{{ formatIban(acc.iban) }}</div>
            </div>
            <div class="acc-right">
              <div class="acc-bal">{{ formatMoney(acc.balance, acc.currency) }}</div>
              <p-tag
                [value]="acc.status === 'ACTIVE' ? 'Aktif' : 'Pasif'"
                [severity]="acc.status === 'ACTIVE' ? 'success' : 'secondary'"
              ></p-tag>
            </div>
          </div>
          <p *ngIf="accounts().length === 0" class="empty-note">Henüz hesap bulunmuyor.</p>
        </div>
      </section>
    </div>

    <section class="surface-card recent-card">
      <div class="card-head">
        <h2>Son Finansal İşlemler</h2>
        <a routerLink="/history" class="text-link">Detaylı Geçmiş</a>
      </div>
      <div tabindex="0" role="region" aria-label="Son finansal işlemler">
        <p-table [value]="recentTransactions()" styleClass="p-datatable-sm" [tableStyle]="{ 'min-width': '48rem' }">
          <ng-template pTemplate="header">
            <tr>
              <th>Tarih</th>
              <th>Referans No</th>
              <th>Tür</th>
              <th>Tutar</th>
              <th>Durum</th>
              <th>Açıklama</th>
            </tr>
          </ng-template>
          <ng-template pTemplate="body" let-tx>
            <tr>
              <td>{{ tx.createdAt | date: 'dd.MM.yyyy HH:mm' }}</td>
              <td class="mono">{{ tx.referenceNo }}</td>
              <td>{{ typeLabel(tx.transactionType) }}</td>
              <td><strong>{{ formatMoney(tx.amount) }}</strong></td>
              <td>
                <p-tag
                  [value]="statusMeta(tx.status).label"
                  [severity]="statusMeta(tx.status).severity"
                  [icon]="statusMeta(tx.status).icon"
                ></p-tag>
              </td>
              <td>{{ tx.failureReason || tx.description || '—' }}</td>
            </tr>
          </ng-template>
        </p-table>
      </div>
    </section>
  `,
  styles: [`
    .inflow { color: #059669; }
    .outflow { color: #dc2626; }
    .header-actions { display: flex; gap: 0.6rem; flex-wrap: wrap; }
    .kpi-hint { font-size: 0.8rem; color: var(--yui-muted); }
    .dashboard-grid {
      display: grid;
      grid-template-columns: 1.45fr 1fr;
      gap: 1.25rem;
      margin-bottom: 1.25rem;
    }
    .card-head {
      display: flex;
      flex-wrap: wrap;
      justify-content: space-between;
      align-items: center;
      gap: 0.75rem;
      margin-bottom: 1rem;
    }
    .card-head h2 {
      margin: 0;
      font-size: 1.05rem;
      font-weight: 700;
    }
    .text-link {
      font-size: 0.85rem;
      color: var(--yui-accent);
      font-weight: 600;
      text-decoration: none;
    }
    .account-list {
      display: flex;
      flex-direction: column;
      gap: 0.75rem;
    }
    .account-mini {
      display: flex;
      justify-content: space-between;
      align-items: center;
      gap: 0.75rem;
      padding: 0.75rem;
      border: 1px solid var(--yui-border);
      border-radius: 10px;
    }
    .acc-name { font-weight: 600; font-size: 0.92rem; }
    .acc-iban { font-size: 0.78rem; color: var(--yui-muted); margin-top: 0.15rem; }
    .acc-right { text-align: right; display: flex; flex-direction: column; align-items: flex-end; gap: 0.3rem; }
    .acc-bal { font-weight: 700; font-variant-numeric: tabular-nums; }
    .empty-note { color: var(--yui-muted); font-size: 0.9rem; }
    @media (max-width: 1000px) {
      .dashboard-grid { grid-template-columns: 1fr; }
    }
  `]
})
export class DashboardComponent implements OnInit {
  readonly auth = inject(AuthService);
  private readonly api = inject(FinanceApiService);

  readonly summary = signal<SummaryReport | null>(null);
  readonly accounts = signal<Account[]>([]);
  readonly recentTransactions = signal<Transaction[]>([]);
  readonly chartData = signal<unknown>({});

  selectedPeriod: ReportPeriod = 'DAILY';
  readonly periodOptions = [
    { label: 'Günlük', value: 'DAILY' },
    { label: 'Haftalık', value: 'WEEKLY' },
    { label: 'Aylık', value: 'MONTHLY' }
  ];

  readonly chartOptions = {
    responsive: true,
    maintainAspectRatio: false,
    plugins: { legend: { position: 'bottom' } }
  };

  readonly formatMoney = formatMoney;
  readonly formatIban = formatIban;
  readonly typeLabel = transactionTypeLabel;
  readonly statusMeta = transactionStatusMeta;

  constructor() {
    registerWindowReturnRefresh(() => this.refreshAll());
  }

  ngOnInit() {
    this.refreshAll();
  }

  refreshAll() {
    this.api.getSummaryReport().subscribe((res) => this.summary.set(res));
    this.api.listAccounts(0, 10).subscribe((res) => this.accounts.set(res.content));
    this.api.listTransactions({ page: 0, size: 6 }).subscribe((res) => this.recentTransactions.set(res.content));
    this.loadPeriodic();
  }

  loadPeriodic() {
    this.api.getPeriodicReport(this.selectedPeriod).subscribe((items: PeriodicReportItem[]) => {
      const ordered = [...items].reverse();
      this.chartData.set({
        labels: ordered.map((item) => new Date(item.periodStart).toLocaleDateString('tr-TR')),
        datasets: [
          {
            label: 'Para Girişi (TRY)',
            backgroundColor: '#10b981',
            data: ordered.map((item) => item.inflow)
          },
          {
            label: 'Para Çıkışı (TRY)',
            backgroundColor: '#ef4444',
            data: ordered.map((item) => item.outflow)
          }
        ]
      });
    });
  }
}
