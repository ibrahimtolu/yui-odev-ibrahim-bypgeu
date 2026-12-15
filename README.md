# YUI Finansal İşlem ve Para Transferi Sistemi

Müşterilerin birden fazla hesapta bakiye tutabildiği, para yükleme/çekme ve IBAN üzerinden hesaplar arası para transferi gerçekleştirebildiği; yüksek hacimli ve eşzamanlı kullanıma dayanıklı finansal işlem yönetim sistemi.

## Teknoloji Yığını

- **Backend:** Java 17, Spring Boot 3.4.5, Spring Data JPA / Hibernate 6, Spring Security (JWT), Bean Validation
- **Veritabanı & Migration:** PostgreSQL 16, Liquibase (şema, check kısıtları, performans indeksleri ve demo verileri)
- **API Dokümantasyonu:** OpenAPI 3 / Swagger UI (`springdoc-openapi`)
- **Test:** JUnit 5, Mockito, Testcontainers (gerçek PostgreSQL üzerinde entegrasyon ve eşzamanlılık testleri)
- **Frontend (Bonus):** Angular 17 (Standalone Components, Reactive Forms), PrimeNG 17, Chart.js
- **Altyapı:** Multi-stage Dockerfiles & Docker Compose

---

## Hızlı Başlangıç (Docker Compose)

Önkoşul: Docker Desktop / Docker Engine kurulu ve çalışır durumda olmalıdır.

```bash
docker compose up --build -d
```

Servisler ayağa kalktığında:
- **Web Arayüzü (Angular + PrimeNG):** http://localhost:4200
- **Backend API:** http://localhost:8080
- **Swagger UI (API Dokümantasyonu):** http://localhost:8080/swagger-ui.html *(veya `http://localhost:4200/swagger-ui.html`)*

Sistemi durdurmak için:
```bash
docker compose down
```

---

## Demo Kullanıcılar (Liquibase Seed Data)

Uygulama `dev` context'i ile ayağa kalktığında aşağıdaki hazır hesaplar ve örnek işlemler otomatik yüklenir (giriş ekranında tek tıkla doldurma butonları da mevcuttur):

| Rol | E-posta | Şifre | Açıklama |
| :--- | :--- | :--- | :--- |
| `ADMIN` | `admin@yui.com` | `Admin123!` | Tüm müşteri/hesap yönetimi ve sistem geneli raporlar |
| `CUSTOMER` | `ahmet@yui.com` | `Customer123!` | 2 aktif TL hesabı (`TR33...1326`, `TR44...1327`) |
| `CUSTOMER` | `ayse@yui.com` | `Customer123!` | 1 aktif TL hesabı (`TR55...1328`) |
| `CUSTOMER` | `mehmet@yui.com` | `Customer123!` | 1 aktif (`TR66...1329`) + 1 pasif (`TR77...1330`) hesap |

---

## Yerel Geliştirme ve Testler

### 1. Testleri Çalıştırma (Unit + Integration + Concurrency)
> **Not:** Integration ve Concurrency testleri Testcontainers üzerinden geçici bir PostgreSQL 16 konteyneri başlatır; testler çalıştırılırken Docker çalışır durumda olmalıdır.

```bash
cd backend
./mvnw test
```
*(Windows PowerShell için `.\mvnw.cmd test`)*

### 2. Sadece Veritabanını Docker ile Başlatıp Backend'i Yerelde Koşturma
```bash
docker compose up -d postgres
cd backend
./mvnw spring-boot:run
```

### 3. Angular Geliştirme Sunucusu
```bash
cd frontend
npm install
npm start
```
`proxy.conf.json` sayesinde `/api/**` istekleri otomatik olarak `http://localhost:8080` adresine yönlendirilir.

---

## Temel API Uç Noktaları

| Modül | Metot & Yol | Açıklama |
| :--- | :--- | :--- |
| **Auth** | `POST /api/v1/auth/login` | JWT access token üretir |
| **Auth** | `POST /api/v1/auth/register` | Yeni müşteri kullanıcısı oluşturur |
| **Müşteri** | `POST / PUT / GET /api/v1/customers` | Müşteri oluşturma, güncelleme, arama ve sayfalama |
| **Hesap** | `POST /api/v1/accounts` | Müşteriye yeni hesap açar ve otomatik IBAN üretir |
| **Hesap** | `GET /api/v1/accounts/{id}` | Hesap detayı ve güncel bakiye |
| **Hesap** | `GET /api/v1/accounts/by-iban/{iban}` | Bakiye göstermeden IBAN alıcı doğrulaması |
| **Hesap** | `PATCH /api/v1/accounts/{id}/status` | Hesap durumunu `ACTIVE` / `PASSIVE` olarak günceller |
| **İşlemler** | `POST /api/v1/transactions/deposit` | Para yükleme (`Idempotency-Key` destekli) |
| **İşlemler** | `POST /api/v1/transactions/withdraw` | Para çekme (`Idempotency-Key` destekli) |
| **İşlemler** | `POST /api/v1/transactions/transfer` | IBAN veya Hesap ID ile transfer (`Idempotency-Key` destekli) |
| **Geçmiş** | `GET /api/v1/accounts/{id}/history` | Tarih, tür, durum, min/max tutar filtreli ve sayfalı geçmiş |
| **Geçmiş** | `GET /api/v1/transactions/{referenceNo}` | Referans no ile işlem ve hareket defteri detayı |
| **Raporlar** | `GET /api/v1/reports/summary` | Toplam giriş/çıkış ve başarılı/başarısız istatistikleri |
| **Raporlar** | `GET /api/v1/reports/periodic?period=DAILY\|WEEKLY\|MONTHLY` | Günlük, haftalık ve aylık dönemsel raporlar |
| **Raporlar** | `GET /api/v1/reports/accounts/{id}` | Hesap bazlı finansal hareket raporu |

Mimari tercihler ve eşzamanlılık tasarımı için [docs/ARCHITECTURE.md](docs/ARCHITECTURE.md) dosyasına bakabilirsiniz.
