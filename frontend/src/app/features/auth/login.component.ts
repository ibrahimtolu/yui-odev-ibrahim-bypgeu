import { CommonModule } from '@angular/common';
import { Component, inject, signal } from '@angular/core';
import { FormBuilder, ReactiveFormsModule, Validators } from '@angular/forms';
import { Router } from '@angular/router';
import { MessageService } from 'primeng/api';
import { ButtonModule } from 'primeng/button';
import { InputTextModule } from 'primeng/inputtext';
import { TabViewModule } from 'primeng/tabview';
import { AuthService } from '../../core/services/auth.service';
import { extractApiError } from '../../core/utils/formatters';

@Component({
  selector: 'app-login',
  standalone: true,
  imports: [CommonModule, ReactiveFormsModule, ButtonModule, InputTextModule, TabViewModule],
  template: `
    <div class="auth-page">
      <div class="auth-card surface-card">
        <div class="auth-header">
          <div class="logo-pill">YUI</div>
          <div>
            <h1>YUI Finansal İşlem Sistemi</h1>
            <p>Eşzamanlı bakiye, IBAN transferi ve hareket izleme portalı</p>
          </div>
        </div>

        <p-tabView>
          <p-tabPanel header="Giriş Yap">
            <form [formGroup]="loginForm" (ngSubmit)="onLogin()" novalidate>
              <div class="field-group">
                <label for="login-email">E-posta <span aria-hidden="true">*</span></label>
                <input
                  pInputText
                  id="login-email"
                  type="email"
                  formControlName="email"
                  autocomplete="email"
                  autocorrect="off"
                  autocapitalize="none"
                  spellcheck="false"
                  [attr.aria-invalid]="isInvalid(loginForm, 'email')"
                  aria-describedby="login-email-err"
                  placeholder="ornek@yui.com"
                />
                <span id="login-email-err" class="field-error" *ngIf="isInvalid(loginForm, 'email')">
                  <i class="pi pi-exclamation-circle" aria-hidden="true"></i>
                  Geçerli bir e-posta adresi giriniz.
                </span>
              </div>

              <div class="field-group">
                <label for="login-password">Şifre <span aria-hidden="true">*</span></label>
                <input
                  pInputText
                  id="login-password"
                  type="password"
                  formControlName="password"
                  autocomplete="current-password"
                  [attr.aria-invalid]="isInvalid(loginForm, 'password')"
                  aria-describedby="login-pass-err"
                />
                <span id="login-pass-err" class="field-error" *ngIf="isInvalid(loginForm, 'password')">
                  <i class="pi pi-exclamation-circle" aria-hidden="true"></i>
                  Şifre alanı zorunludur.
                </span>
              </div>

              <button
                pButton
                type="submit"
                label="Giriş Yap"
                icon="pi pi-sign-in"
                class="w-full"
                [loading]="submitting()"
              ></button>
            </form>

            <div class="demo-box">
              <div class="demo-title">Tek Tıkla Demo Giriş (Değerlendirme Hesapları)</div>
              <div class="demo-buttons">
                <button
                  pButton
                  type="button"
                  label="Admin (admin@yui.com)"
                  size="small"
                  severity="warning"
                  [outlined]="true"
                  (click)="quickLogin('admin@yui.com', 'Admin123!')"
                ></button>
                <button
                  pButton
                  type="button"
                  label="Ahmet Yılmaz"
                  size="small"
                  [outlined]="true"
                  (click)="quickLogin('ahmet@yui.com', 'Customer123!')"
                ></button>
                <button
                  pButton
                  type="button"
                  label="Ayşe Kaya"
                  size="small"
                  [outlined]="true"
                  (click)="quickLogin('ayse@yui.com', 'Customer123!')"
                ></button>
              </div>
            </div>
          </p-tabPanel>

          <p-tabPanel header="Yeni Müşteri Kaydı">
            <p class="register-hint">
              Yönetici tarafından profiliniz açıldıysa aynı e-posta ve T.C. kimlik numaranızla şifre belirleyerek hesabınızı aktive edebilirsiniz.
            </p>
            <form [formGroup]="registerForm" (ngSubmit)="onRegister()" novalidate>
              <div class="grid-two">
                <div class="field-group">
                  <label for="reg-first">Ad <span aria-hidden="true">*</span></label>
                  <input pInputText id="reg-first" formControlName="firstName" autocomplete="given-name" />
                  <span class="field-error" *ngIf="isInvalid(registerForm, 'firstName')">Ad zorunludur.</span>
                </div>
                <div class="field-group">
                  <label for="reg-last">Soyad <span aria-hidden="true">*</span></label>
                  <input pInputText id="reg-last" formControlName="lastName" autocomplete="family-name" />
                  <span class="field-error" *ngIf="isInvalid(registerForm, 'lastName')">Soyad zorunludur.</span>
                </div>
              </div>

              <div class="grid-two">
                <div class="field-group">
                  <label for="reg-tckn">T.C. Kimlik No <span aria-hidden="true">*</span></label>
                  <input
                    pInputText
                    id="reg-tckn"
                    formControlName="nationalId"
                    inputmode="numeric"
                    maxlength="11"
                    placeholder="11 haneli rakam"
                  />
                  <span class="field-error" *ngIf="isInvalid(registerForm, 'nationalId')">
                    11 haneli geçerli T.C. kimlik no giriniz.
                  </span>
                </div>
                <div class="field-group">
                  <label for="reg-phone">Telefon <span aria-hidden="true">*</span></label>
                  <input pInputText id="reg-phone" formControlName="phone" autocomplete="tel" placeholder="+905551234567" />
                  <span class="field-error" *ngIf="isInvalid(registerForm, 'phone')">Geçerli telefon giriniz.</span>
                </div>
              </div>

              <div class="field-group">
                <label for="reg-email">E-posta <span aria-hidden="true">*</span></label>
                <input pInputText id="reg-email" type="email" formControlName="email" autocomplete="email" />
                <span class="field-error" *ngIf="isInvalid(registerForm, 'email')">Geçerli e-posta giriniz.</span>
              </div>

              <div class="field-group">
                <label for="reg-pass">Şifre (En az 6 karakter) <span aria-hidden="true">*</span></label>
                <input pInputText id="reg-pass" type="password" formControlName="password" autocomplete="new-password" />
                <span class="field-error" *ngIf="isInvalid(registerForm, 'password')">En az 6 karakter giriniz.</span>
              </div>

              <button
                pButton
                type="submit"
                label="Kayıt Ol ve Devam Et"
                icon="pi pi-user-plus"
                class="w-full"
                [loading]="submitting()"
              ></button>
            </form>
          </p-tabPanel>
        </p-tabView>
      </div>
    </div>
  `,
  styles: [`
    .auth-page {
      min-height: 100vh;
      display: grid;
      place-items: center;
      padding: 1.5rem;
      background: radial-gradient(circle at top right, #ccfbf1 0%, #f4f7f9 45%);
    }
    .auth-card {
      width: 100%;
      max-width: 520px;
      padding: 1.75rem;
    }
    .auth-header {
      display: flex;
      align-items: center;
      gap: 1rem;
      margin-bottom: 1.25rem;
    }
    .logo-pill {
      width: 48px;
      height: 48px;
      border-radius: 12px;
      background: linear-gradient(135deg, #14b8a6, #0f766e);
      color: #fff;
      font-weight: 800;
      display: grid;
      place-items: center;
      flex-shrink: 0;
    }
    .auth-header h1 {
      margin: 0;
      font-size: 1.25rem;
    }
    .auth-header p {
      margin: 0.2rem 0 0;
      font-size: 0.85rem;
      color: var(--yui-muted);
    }
    .grid-two {
      display: grid;
      grid-template-columns: 1fr 1fr;
      gap: 0.75rem;
    }
    .demo-box {
      margin-top: 1.25rem;
      padding-top: 1rem;
      border-top: 1px solid var(--yui-border);
    }
    .demo-title {
      font-size: 0.8rem;
      font-weight: 600;
      color: var(--yui-muted);
      margin-bottom: 0.6rem;
    }
    .demo-buttons {
      display: flex;
      flex-wrap: wrap;
      gap: 0.5rem;
    }
    .register-hint {
      margin: 0 0 1rem;
      font-size: 0.82rem;
      color: var(--yui-muted);
      line-height: 1.45;
    }
    @media (max-width: 540px) {
      .grid-two {
        grid-template-columns: 1fr;
      }
    }
  `]
})
export class LoginComponent {
  private readonly fb = inject(FormBuilder);
  private readonly auth = inject(AuthService);
  private readonly router = inject(Router);
  private readonly messages = inject(MessageService);

  readonly submitting = signal(false);

  readonly loginForm = this.fb.nonNullable.group({
    email: ['', [Validators.required, Validators.email]],
    password: ['', Validators.required]
  });

  readonly registerForm = this.fb.nonNullable.group({
    firstName: ['', [Validators.required, Validators.maxLength(80)]],
    lastName: ['', [Validators.required, Validators.maxLength(80)]],
    nationalId: ['', [Validators.required, Validators.pattern(/^[1-9][0-9]{10}$/)]],
    phone: ['', [Validators.required, Validators.pattern(/^\+?[0-9]{10,15}$/)]],
    email: ['', [Validators.required, Validators.email]],
    password: ['', [Validators.required, Validators.minLength(6)]]
  });

  isInvalid(form: { get: (k: string) => { invalid?: boolean; touched?: boolean; dirty?: boolean } | null }, field: string): boolean {
    const ctrl = form.get(field);
    return Boolean(ctrl && ctrl.invalid && (ctrl.touched || ctrl.dirty));
  }

  quickLogin(email: string, password: string) {
    this.loginForm.setValue({ email, password });
    this.onLogin();
  }

  onLogin() {
    if (this.loginForm.invalid) {
      this.loginForm.markAllAsTouched();
      return;
    }
    this.submitting.set(true);
    const { email, password } = this.loginForm.getRawValue();
    this.auth.login(email, password).subscribe({
      next: () => {
        this.submitting.set(false);
        this.messages.add({ severity: 'success', summary: 'Hoş Geldiniz', detail: 'Oturum açıldı.' });
        this.router.navigate(['/dashboard']);
      },
      error: (err) => {
        this.submitting.set(false);
        this.messages.add({ severity: 'error', summary: 'Giriş Başarısız', detail: extractApiError(err) });
      }
    });
  }

  onRegister() {
    if (this.registerForm.invalid) {
      this.registerForm.markAllAsTouched();
      return;
    }
    this.submitting.set(true);
    this.auth.register(this.registerForm.getRawValue()).subscribe({
      next: () => {
        this.submitting.set(false);
        this.messages.add({ severity: 'success', summary: 'Kayıt Tamamlandı', detail: 'Hesabınız oluşturuldu.' });
        this.router.navigate(['/accounts']);
      },
      error: (err) => {
        this.submitting.set(false);
        this.messages.add({ severity: 'error', summary: 'Kayıt Başarısız', detail: extractApiError(err) });
      }
    });
  }
}
