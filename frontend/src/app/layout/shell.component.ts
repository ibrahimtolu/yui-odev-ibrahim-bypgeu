import { CommonModule } from '@angular/common';
import { Component, inject, signal } from '@angular/core';
import { RouterLink, RouterLinkActive, RouterOutlet } from '@angular/router';
import { ButtonModule } from 'primeng/button';
import { TagModule } from 'primeng/tag';
import { AuthService } from '../core/services/auth.service';

@Component({
  selector: 'app-shell',
  standalone: true,
  imports: [CommonModule, RouterOutlet, RouterLink, RouterLinkActive, ButtonModule, TagModule],
  template: `
    <div class="shell-layout">
      <aside class="sidebar" [class.open]="mobileNavOpen()">
        <div class="brand">
          <div class="brand-badge">YUI</div>
          <div>
            <div class="brand-title">YUI Finans</div>
            <div class="brand-sub">İşlem &amp; Transfer</div>
          </div>
        </div>

        <nav aria-label="Ana menü" class="nav-links">
          <a routerLink="/dashboard" routerLinkActive="active" (click)="closeMobileNav()">
            <i class="pi pi-chart-bar" aria-hidden="true"></i>
            <span>Genel Bakış</span>
          </a>
          <a routerLink="/accounts" routerLinkActive="active" (click)="closeMobileNav()">
            <i class="pi pi-wallet" aria-hidden="true"></i>
            <span>{{ auth.isAdmin() ? 'Müşteriler & Hesaplar' : 'Hesaplarım' }}</span>
          </a>
          <a routerLink="/transfers" routerLinkActive="active" (click)="closeMobileNav()">
            <i class="pi pi-send" aria-hidden="true"></i>
            <span>Para İşlemleri</span>
          </a>
          <a routerLink="/history" routerLinkActive="active" (click)="closeMobileNav()">
            <i class="pi pi-history" aria-hidden="true"></i>
            <span>Geçmiş &amp; Raporlar</span>
          </a>
        </nav>

        <div class="sidebar-footer">
          <div class="user-card" *ngIf="auth.currentUser() as user">
            <div class="user-name">{{ user.fullName }}</div>
            <div class="user-email">{{ user.email }}</div>
            <p-tag
              [value]="user.role === 'ADMIN' ? 'Yönetici (ADMIN)' : 'Müşteri'"
              [severity]="user.role === 'ADMIN' ? 'warning' : 'info'"
              styleClass="mt-tag"
            ></p-tag>
          </div>

          <a
            href="/swagger-ui.html"
            target="_blank"
            rel="noopener noreferrer"
            class="swagger-link"
          >
            <i class="pi pi-book" aria-hidden="true"></i>
            <span>API Dokümantasyonu</span>
          </a>

          <button
            pButton
            type="button"
            label="Çıkış Yap"
            icon="pi pi-sign-out"
            severity="secondary"
            [outlined]="true"
            class="w-full logout-btn"
            (click)="auth.logout()"
          ></button>
        </div>
      </aside>

      <div class="main-area">
        <header class="topbar">
          <button
            pButton
            type="button"
            icon="pi pi-bars"
            [text]="true"
            aria-label="Menüyü aç"
            class="mobile-toggle"
            (click)="mobileNavOpen.set(!mobileNavOpen())"
          ></button>
          <div class="topbar-meta">
            <span>PostgreSQL + Liquibase + Pessimistic Locking</span>
          </div>
        </header>

        <main class="content">
          <router-outlet></router-outlet>
        </main>
      </div>
    </div>
  `,
  styles: [`
    .shell-layout {
      display: flex;
      min-height: 100vh;
    }
    .sidebar {
      width: 265px;
      background: var(--yui-sidebar);
      color: #e2e8f0;
      display: flex;
      flex-direction: column;
      padding: 1.5rem 1rem;
      flex-shrink: 0;
    }
    .brand {
      display: flex;
      align-items: center;
      gap: 0.75rem;
      padding: 0 0.5rem 1.5rem;
      border-bottom: 1px solid rgba(255, 255, 255, 0.08);
    }
    .brand-badge {
      width: 40px;
      height: 40px;
      border-radius: 10px;
      background: linear-gradient(135deg, #14b8a6, #0d9488);
      display: grid;
      place-items: center;
      font-weight: 800;
      font-size: 0.9rem;
      color: #fff;
    }
    .brand-title {
      font-weight: 700;
      font-size: 1.05rem;
      color: #fff;
    }
    .brand-sub {
      font-size: 0.75rem;
      color: #94a3b8;
    }
    .nav-links {
      display: flex;
      flex-direction: column;
      gap: 0.35rem;
      margin-top: 1.25rem;
      flex: 1;
    }
    .nav-links a {
      display: flex;
      align-items: center;
      gap: 0.75rem;
      padding: 0.75rem 0.9rem;
      border-radius: 10px;
      color: #cbd5e1;
      text-decoration: none;
      font-size: 0.92rem;
      font-weight: 500;
      transition: background 0.15s, color 0.15s;
    }
    .nav-links a:hover {
      background: var(--yui-sidebar-hover);
      color: #fff;
    }
    .nav-links a.active {
      background: rgba(20, 184, 166, 0.16);
      color: #5eead4;
      font-weight: 600;
    }
    .sidebar-footer {
      border-top: 1px solid rgba(255, 255, 255, 0.08);
      padding-top: 1rem;
      display: flex;
      flex-direction: column;
      gap: 0.75rem;
    }
    .user-card {
      background: rgba(255, 255, 255, 0.04);
      border-radius: 10px;
      padding: 0.75rem;
    }
    .user-name {
      font-weight: 600;
      font-size: 0.9rem;
      color: #fff;
    }
    .user-email {
      font-size: 0.78rem;
      color: #94a3b8;
      margin: 0.15rem 0 0.45rem;
      word-break: break-all;
    }
    .swagger-link {
      display: flex;
      align-items: center;
      gap: 0.5rem;
      color: #94a3b8;
      font-size: 0.84rem;
      text-decoration: none;
      padding: 0.35rem 0.5rem;
    }
    .swagger-link:hover {
      color: #5eead4;
    }
    .main-area {
      flex: 1;
      display: flex;
      flex-direction: column;
      min-width: 0;
    }
    .topbar {
      background: var(--yui-surface);
      border-bottom: 1px solid var(--yui-border);
      padding: 0.75rem 1.5rem;
      display: flex;
      align-items: center;
      justify-content: space-between;
    }
    .topbar-meta {
      font-size: 0.8rem;
      color: var(--yui-muted);
      margin-left: auto;
    }
    .mobile-toggle {
      display: none;
    }
    .content {
      padding: 1.5rem;
      max-width: 1360px;
      width: 100%;
      margin: 0 auto;
    }
    @media (max-width: 900px) {
      .mobile-toggle {
        display: inline-flex;
      }
      .sidebar {
        position: fixed;
        inset-block: 0;
        inset-inline-start: -280px;
        z-index: 1000;
        transition: inset-inline-start 0.2s ease;
      }
      .sidebar.open {
        inset-inline-start: 0;
      }
    }
  `]
})
export class ShellComponent {
  readonly auth = inject(AuthService);
  readonly mobileNavOpen = signal(false);

  closeMobileNav() {
    this.mobileNavOpen.set(false);
  }
}
