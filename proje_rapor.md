# Java Güvenli Mesajlaşma Uygulaması (End-to-End Encryption)

Bu proje, Java Socket programlama kullanılarak geliştirilmiş, veritabanı destekli ve uçtan uca şifreleme (E2EE) prensiplerine dayalı bir mesajlaşma uygulamasıdır.

## 🚀 Mevcut ve Çalışan Özellikler

Aşağıdaki özelliklerin tamamı test edilmiş ve çalışır durumdadır:

### 1. Ağ İletişimi (Socket Programming)
* **TCP Tabanlı Bağlantı:** Sunucu (Server) ve İstemci (Client) arasında kesintisiz veri akışı.
* **Çoklu İstemci Desteği:** Sunucu, Thread yapısı sayesinde aynı anda birden fazla kullanıcıya hizmet verebilir.

### 2. Kriptografi ve Güvenlik
* **Manuel RSA İmplementasyonu:** Hazır kütüphane yerine `BigInteger` kullanılarak yazılmış özgün RSA algoritması ($m^e \pmod n$).
* **Uçtan Uca Şifreleme (E2EE):**
    * Mesajlar göndericinin cihazında, alıcının **Public Key**'i ile şifrelenir.
    * Sunucu üzerinden şifreli geçer (Sunucu mesajı okuyamaz).
    * Sadece alıcı kendi **Private Key**'i ile mesajı çözebilir.
* **Anahtar Kalıcılığı (Key Persistence):** Kullanıcı uygulamayı kapatsa bile anahtarlar `.key` dosyasında saklanır. Böylece çevrimdışı (offline) gönderilen mesajlar, kullanıcı geri döndüğünde çözülebilir.

### 3. Veritabanı ve Loglama (SQLite)
* **Kullanıcı Kaydı:** Kullanıcıların Public Key'leri veritabanında (`users` tablosu) saklanır.
* **Mesaj Hash Loglama:** Mesajların içeriği değil, güvenlik kanıtı olarak **SHA-256 Hash**'leri `message_logs` tablosuna tarih etiketiyle kaydedilir.
* **Offline Mesaj Kuyruğu:** Çevrimdışı kullanıcılara gönderilen şifreli mesajlar `offline_queue` tablosunda bekletilir.

### 4. Mesajlaşma Senaryoları
* **1-e-1 Anlık Mesajlaşma:** `@kullanici mesaj` formatı ile anlık güvenli iletişim.
* **Offline Mesajlaşma:** Hedef kullanıcı kapalıyken gönderilen mesajlar veritabanına kaydedilir. Kullanıcı giriş yaptığı anda ("Siz yokken gelen mesajlar") otomatik iletilir ve şifresi başarıyla çözülür.

---

## 🛠 Teknik Mimari ve Dosya Yapısı

Proje 4 ana sınıftan oluşmaktadır:

### 1. `RSA.java`
* Matematiksel şifreleme motorudur.
* Anahtar çifti üretimi (Key Generation).
* Şifreleme (`encrypt`) ve Şifre Çözme (`decrypt`) fonksiyonlarını barındırır.
* `Serializable` yapısı sayesinde anahtarlar dosyaya yazılabilir.

### 2. `DatabaseManager.java`
* SQLite veritabanı bağlantısını yönetir.
* Tablo oluşturma (Schema) işlemlerini yapar.
* Offline mesajları kaydetme ve çekme (Store & Forward) mantığını işletir.
* Tüm kullanıcıların anahtarlarını sunucuya sağlar.

### 3. `Server.java`
* Merkezi dağıtım birimidir.
* Kullanıcılar bağlandığında **Anahtar Değişimi (Key Exchange)** protokolünü başlatır.
* Veritabanındaki tüm Public Key'leri yeni bağlanan kullanıcıya gönderir.
* Mesajları hedefe yönlendirir veya offline ise veritabanına yazar.

### 4. `Client.java`
* Kullanıcı arayüzünü (Konsol) sağlar.
* Başlangıçta `{username}.key` dosyasını kontrol eder; varsa yükler, yoksa yeni üretir.
* Sunucudan gelen `KEY_EXCHANGE` paketlerini dinler ve hafızasında (`keyDirectory`) tutar.
* Mesajı göndermeden önce doğru anahtarı seçip şifreler.

---

## 💾 Veritabanı Şeması (Schema)

Uygulama `chat.db` adlı SQLite veritabanını kullanır:

```sql
-- Kullanıcılar ve Açık Anahtarları
CREATE TABLE users (
    username TEXT PRIMARY KEY,
    public_key_n TEXT NOT NULL,
    public_key_e TEXT NOT NULL
);

-- Mesaj Logları (İçerik değil, Hash saklanır)
CREATE TABLE message_logs (
    id INTEGER PRIMARY KEY,
    sender TEXT,
    target_name TEXT,
    content_hash TEXT, -- SHA-256
    timestamp DATETIME
);

-- Offline Mesaj Kuyruğu (Şifreli İçerik Saklanır)
CREATE TABLE offline_queue (
    id INTEGER PRIMARY KEY,
    target_user TEXT,
    sender TEXT,
    encrypted_content TEXT, -- Sunucunun okuyamadığı veri
    timestamp DATETIME
);
```

## 🧪 Test Edilecek Senaryolar ve Kontrol Listesi (To-Do)

Projenin **1-e-1 (Kişisel)** mesajlaşma ve offline kayıt özellikleri doğrulanmıştır. Aşağıdaki **Grup** ve **Broadcast (@everyone)** senaryolarının test edilmesi ve şifreleme mantığının doğrulanması gerekmektedir.

### 1. Gruba Mesaj + Offline Üye Kontrolü
* **Senaryo:** Gönderici `@engineers` grubuna mesaj attığında, gruptaki üyelerin bir kısmı online, bir kısmı offline ise.
* **Beklenen Davranış:**
    * Online üyeler mesajı anında almalı.
    * Offline üyeler için sunucu `offline_queue` tablosuna kayıt açmalı.
* **Kontrol Maddeleri:**
    - [ ] Veritabanında `offline_queue` tablosuna, gruptaki offline kişi sayısı kadar satır eklendi mi?
    - [ ] Offline kişi giriş yaptığında mesajı başarıyla çözebiliyor mu? (Şifreleme anahtarı uyumu kontrol edilmeli).
    - [ ] Sunucu geri bildirim olarak göndericiye "X kişisi offline, kaydedildi" bilgisini dönüyor mu?

### 2. Herkese Mesaj (@everyone) + Offline Üye Kontrolü
* **Senaryo:** Gönderici `@everyone` etiketiyle tüm sisteme mesaj gönderdiğinde.
* **Beklenen Davranış:**
    * Sistemdeki tüm kayıtlı kullanıcılar (veritabanındaki `users` tablosu) hedeflenmeli.
    * Sunucu, o an bağlı olmayan herkes için veritabanına mesajı kaydetmeli.
* **Kontrol Maddeleri:**
    - [ ] Sunucu döngüsünün, sadece o an bağlı olanları değil, tüm veritabanı kullanıcılarını kapsadığı doğrulandı mı?
    - [ ] Çok sayıda kullanıcı offline olduğunda veritabanı yazma performansı ve sırası (FIFO) düzgün çalışıyor mu?
    - [ ] Sonradan sisteme giren kullanıcı, `@everyone` mesajını "Genel Duyuru" olarak mı yoksa kişisel mesaj formatında mı görüyor?