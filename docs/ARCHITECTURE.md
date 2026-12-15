# Mimari Tasarım ve Teknik Tercihler

Bu doküman, Finansal İşlem ve Para Transferi Sistemi'nin veri modelini, eşzamanlılık (concurrency) yaklaşımını, hata/denetim yönetimini ve verilen teknik ödünleri özetler.

---

## 1. Modüler Katmanlı Mimari

Backend paketi domain/feature bazlı modüllere ayrılmıştır (`auth`, `customer`, `account`, `transaction`, `report`, `common`):

- **Controller katmanı:** İstek doğrulama (`@Valid`) ve HTTP yanıtlarından sorumludur; iş mantığı içermez.
- **Service katmanı:** Domain kurallarını, sahiplik kontrollerini (`SecurityUtils`) ve transaction sınırlarını yönetir.
- **Repository katmanı:** Spring Data JPA, `JpaSpecificationExecutor` (dinamik filtreleme), `PESSIMISTIC_WRITE` kilitleme sorguları ve raporlama için native PostgreSQL agregasyonlarını kapsar.
- **Entity / DTO ayrımı:** JPA entity'leri doğrudan API'ye açılmaz. Immutable tablolar (`transactions`, `account_entries`) `BaseEntity` (`id`, `createdAt`) kullanırken, güncellenebilir tablolar (`users`, `customers`, `accounts`) `AuditableEntity` (`updatedAt`) ile ayrıştırılmıştır.
- **Bilinçli tasarım tercihi (Generic BaseController kullanılmaması):** Finansal sistemde `transactions` ve `account_entries` için `UPDATE`/`DELETE` yasak olduğundan, tüm modülleri zoraki tek bir generic CRUD `BaseController`'a sokmak SOLID'in Liskov Substitution (LSP) ve Interface Segregation (ISP) prensiplerini zedelerdi. Her modül kendi açık ve okunabilir sözleşmesini sunar.

---

## 2. Veri Modeli ve Muhasebe Defteri Ayrımı

Veritabanı 5 temel ilişkisel tablodan oluşur:

1. **`users` ve `customers` ayrımı:** Kimlik doğrulama/rol (`ADMIN`, `CUSTOMER`) ile müşteri profil bilgisi ayrılmıştır. Bu sayede `ADMIN` kullanıcılarının müşteri profiline ihtiyaç duymadan sistemi yönetebilmesi ve gelecekte birden fazla giriş yönteminin desteklenmesi kolaylaşır. `CUSTOMER` rolündeki kullanıcılar yalnızca kendi hesaplarına erişebilir (IDOR koruması).
2. **`accounts`:** Bakiye bilgisi müşteri başına birden fazla hesap açılabilmesi için hesap tablosunda tutulur. Para tutarları kayan nokta yuvarlama hatası olmaması için PostgreSQL'de `NUMERIC(19,4)`, Java'da `BigDecimal` ile saklanır. Ayrıca veritabanı düzeyinde `CHECK (balance >= 0)` kısıtı bulunur.
3. **`transactions` + `account_entries`:**
   - `transactions`: Her emrin (`DEPOSIT`, `WITHDRAW`, `TRANSFER`) benzersiz `reference_no` değerini, durumunu (`PENDING`, `SUCCESS`, `FAILED`) ve başarısızlık sebebini saklar.
   - `account_entries`: Hibernate `@Immutable` ile işaretlenmiş, yalnızca gerçekleşen bakiye hareketlerini (`CREDIT` / `DEBIT` ve `balance_after`) tutan muhasebe defteridir. Bu ayrım hem hesap ekstresi sorgularını hızlandırır hem de başarısız işlem denemelerinin toplam giriş/çıkış hesaplarına karışmasını engeller.

---

## 3. Eşzamanlılık (Concurrency), Deadlock Önleme ve İşlem Yaşam Döngüsü

### A. Pessimistic Write Locking + Deadlock Önleme
Aynı hesaba paralel çekim veya karşılıklı transfer istekleri geldiğinde yarış koşullarını (race condition) önlemek için `TransactionExecutionService` içinde veritabanı seviyesinde `SELECT ... FOR UPDATE` (`LockModeType.PESSIMISTIC_WRITE`) kullanılır.

- **Karşılıklı Deadlock Önleme:** A hesabından B hesabına ve B hesabından A hesabına aynı milisaniyede transfer geldiğinde döngüsel kilit bekleyişini (deadlock) ortadan kaldırmak için iki hesap her zaman **artan ID sırasına göre (`min(id)` önce, `max(id)` sonra)** kilitlenir.
- Alternatif olarak salt Optimistic Locking (`@Version`) tercih edilmemiştir; çünkü yüksek çekişmeli (high-contention) aynı hesap transferlerinde optimistic lock yüksek oranda retry/hata üretirken pessimistic lock işlemleri sıraya sokarak deterministik sonuç verir. (`@Version` kolonu ise yönetim amaçlı ikincil koruma olarak tutulmuştur.)

### B. Başarısız İşlemlerin Rollback'ten Korunması (`REQUIRES_NEW`)
Yetersiz bakiye veya pasif hesap durumunda ana transaction rollback olduğunda bakiye değişikliği geri alınır, ancak başarısız işlemin denetim kaydı ve istatistikleri kaybolmamalıdır.

Bu nedenle `TransactionService` orkestratör olarak çalışır:
1. `TransactionStatusService.createPending(...)` (`Propagation.REQUIRES_NEW`) ile `PENDING` kaydını anında commit eder.
2. `TransactionExecutionService` (`@Transactional`) kilit altında bakiye/durum günceller ve kaydı `SUCCESS` yapar.
3. İş kuralı hatası (`BusinessException`) oluşursa bakiye transaction'ı rollback edilir; ardından `TransactionStatusService.markFailed(...)` (`Propagation.REQUIRES_NEW`) ile `transactions.status = FAILED` ve `failure_reason` kalıcı olarak yazılır.

### C. Idempotency Desteği
İstemci ağ kesintisi sonrası aynı isteği tekrar gönderdiğinde mükerrer para transferini engellemek için opsiyonel `Idempotency-Key` HTTP başlığı ve `transactions(idempotency_key)` üzerinde PostgreSQL partial unique index (`WHERE idempotency_key IS NOT NULL`) tanımlanmıştır.

---

## 4. SQL Optimizasyonu ve İndeksleme Stratejisi

- **`idx_account_entries_account_created (account_id, created_at DESC)`:** Hesap bazlı ekstre ve son hareket sorgularını index scan ile karşılar.
- **`idx_transactions_source_created` / `idx_transactions_target_created` (Partial Indexes):** Yalnızca null olmayan hesap kolonlarını indeksleyerek indeks boyutunu küçültür.
- **`idx_transactions_status_created`:** Başarılı/başarısız işlem istatistiklerini ve filtreli sorguları hızlandırır.
- **PostgreSQL `DATE_TRUNC` Agregasyonları:** Günlük/haftalık/aylık raporlar Java belleğinde satır gruplamak yerine doğrudan veritabanında `DATE_TRUNC` + `FILTER (WHERE ...)` ile tek geçişte hesaplanır.

---

## 5. Test Stratejisi

- **Birim Testleri (JUnit 5 + Mockito):** İş kuralları, Türkçe locale bağımsız (`Locale.ROOT`) e-posta/IBAN normalizasyonu, kendi hesabına transfer engeli ve idempotency davranışı doğrulanır.
- **Entegrasyon & Eşzamanlılık Testleri (Testcontainers PostgreSQL 16):**
  - `FinancialFlowIntegrationTest`: Kayıt, rol/sahiplik yetkilendirmesi (IDOR engeli), idempotency, pasif hesap reddi, filtreli geçmiş ve rapor doğrulamaları.
  - `ConcurrencyIntegrationTest`: 1.000 TL bakiyeli hesaba 10 eşzamanlı 200 TL çekim isteğinde tam 5 başarı / 5 yetersiz bakiye ve `0.00` bakiye kanıtı; ayrıca 20 karşılıklı paralel transferde deadlock olmadan toplam bakiyenin korunması.
