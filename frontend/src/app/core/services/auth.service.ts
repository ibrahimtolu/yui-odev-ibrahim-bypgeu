import { HttpClient } from '@angular/common/http';
import { Injectable, computed, inject, signal } from '@angular/core';
import { Router } from '@angular/router';
import { MessageService } from 'primeng/api';
import { tap } from 'rxjs';
import { AuthResponse } from '../models/api.models';

const STORAGE_KEY = 'yui_finance_session';

@Injectable({ providedIn: 'root' })
export class AuthService {
  private readonly http = inject(HttpClient);
  private readonly router = inject(Router);
  private readonly messages = inject(MessageService);

  private expirationTimer: ReturnType<typeof setTimeout> | null = null;
  private readonly sessionSignal = signal<AuthResponse | null>(this.loadValidStoredSession());

  readonly currentUser = this.sessionSignal.asReadonly();
  readonly isAuthenticated = computed(() => this.hasValidSession());
  readonly isAdmin = computed(() => this.sessionSignal()?.role === 'ADMIN');

  constructor() {
    const initial = this.sessionSignal();
    if (initial?.accessToken) {
      this.scheduleAutoLogout(initial);
    }
  }

  login(email: string, password: string) {
    return this.http.post<AuthResponse>('/api/v1/auth/login', { email, password }).pipe(
      tap((res) => this.persistSession(res))
    );
  }

  register(payload: {
    firstName: string;
    lastName: string;
    nationalId: string;
    email: string;
    phone: string;
    password: string;
  }) {
    return this.http.post<AuthResponse>('/api/v1/auth/register', payload).pipe(
      tap((res) => this.persistSession(res))
    );
  }

  logout(redirect = true) {
    this.clearExpirationTimer();
    localStorage.removeItem(STORAGE_KEY);
    this.sessionSignal.set(null);
    if (redirect) {
      this.router.navigate(['/login']);
    }
  }

  getToken(): string | null {
    return this.sessionSignal()?.accessToken ?? null;
  }

  hasValidSession(): boolean {
    const session = this.sessionSignal();
    if (!session?.accessToken) {
      return false;
    }
    const expiresAt = this.extractExpiresAt(session);
    return expiresAt > Date.now();
  }

  private persistSession(res: AuthResponse) {
    localStorage.setItem(STORAGE_KEY, JSON.stringify(res));
    this.sessionSignal.set(res);
    this.scheduleAutoLogout(res);
  }

  private scheduleAutoLogout(session: AuthResponse) {
    this.clearExpirationTimer();
    const remainingMs = this.extractExpiresAt(session) - Date.now();
    if (remainingMs <= 0) {
      this.handleExpiredSession();
      return;
    }
    this.expirationTimer = setTimeout(() => this.handleExpiredSession(), remainingMs);
  }

  private handleExpiredSession() {
    this.messages.add({
      severity: 'warn',
      summary: 'Oturum Süresi Doldu',
      detail: 'Güvenliğiniz için oturumunuz sonlandırıldı. Lütfen tekrar giriş yapın.'
    });
    this.logout(true);
  }

  private clearExpirationTimer() {
    if (this.expirationTimer !== null) {
      clearTimeout(this.expirationTimer);
      this.expirationTimer = null;
    }
  }

  private loadValidStoredSession(): AuthResponse | null {
    try {
      const raw = localStorage.getItem(STORAGE_KEY);
      if (!raw) {
        return null;
      }
      const parsed = JSON.parse(raw) as AuthResponse;
      if (!parsed.accessToken || this.extractExpiresAt(parsed) <= Date.now()) {
        localStorage.removeItem(STORAGE_KEY);
        return null;
      }
      return parsed;
    } catch {
      return null;
    }
  }

  private extractExpiresAt(session: AuthResponse): number {
    try {
      if (session.accessToken) {
        const payloadSegment = session.accessToken.split('.')[1];
        const base64 = payloadSegment.replace(/-/g, '+').replace(/_/g, '/');
        const payload = JSON.parse(atob(base64)) as { exp?: number };
        if (typeof payload.exp === 'number') {
          return payload.exp * 1000;
        }
      }
    } catch {
      // Fallback to expiresInMs if token payload cannot be decoded
    }
    return Date.now() + (session.expiresInMs || 300000);
  }
}
