import { HttpClient } from '@angular/common/http';
import { Injectable, computed, inject, signal } from '@angular/core';
import { Router } from '@angular/router';
import { tap } from 'rxjs';
import { AuthResponse } from '../models/api.models';

const STORAGE_KEY = 'yui_finance_session';

@Injectable({ providedIn: 'root' })
export class AuthService {
  private readonly http = inject(HttpClient);
  private readonly router = inject(Router);

  private readonly sessionSignal = signal<AuthResponse | null>(this.loadStoredSession());

  readonly currentUser = this.sessionSignal.asReadonly();
  readonly isAuthenticated = computed(() => Boolean(this.sessionSignal()?.accessToken));
  readonly isAdmin = computed(() => this.sessionSignal()?.role === 'ADMIN');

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
    localStorage.removeItem(STORAGE_KEY);
    this.sessionSignal.set(null);
    if (redirect) {
      this.router.navigate(['/login']);
    }
  }

  getToken(): string | null {
    return this.sessionSignal()?.accessToken ?? null;
  }

  private persistSession(res: AuthResponse) {
    localStorage.setItem(STORAGE_KEY, JSON.stringify(res));
    this.sessionSignal.set(res);
  }

  private loadStoredSession(): AuthResponse | null {
    try {
      const raw = localStorage.getItem(STORAGE_KEY);
      return raw ? (JSON.parse(raw) as AuthResponse) : null;
    } catch {
      return null;
    }
  }
}
