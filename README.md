# 🔐 Java Secure E2EE Messaging App

Bu proje, **Java Socket Programlama** kullanılarak geliştirilmiş, çok kanallı (multi-threaded), veritabanı destekli ve **Uçtan Uca Şifreleme (End-to-End Encryption)** prensiplerine dayalı güvenli bir mesajlaşma uygulamasıdır.

Merkezi bir sunucu mimarisine sahip olmasına rağmen, mesaj içerikleri sunucu tarafından **okunamaz**.

## Proje Özeti ve Temel Özellikler

Uygulama; güvenli iletişim, grup yönetimi, veri bütünlüğü ve çevrimdışı erişim üzerine kurgulanmıştır.

### 1. Ağ ve İletişim Altyapısı
* **TCP/IP Socket Bağlantısı:** Sunucu ve istemciler arasında kesintisiz veri akışı.
* **Multi-Threaded Server:** `ClientHandler` yapısı sayesinde sunucu, eş zamanlı kullanıcılara hizmet verebilir.
* **Store & Forward Mimarisi:** Alıcı çevrimdışıysa mesaj kaybolmaz, sunucuda şifreli olarak bekletilir.

### 2. Kriptografi ve Güvenlik (Custom RSA)
* **Özgün RSA Algoritması:** Hazır kütüphaneler yerine `BigInteger` kullanılarak matematiksel tabanlı manuel RSA ($m^e \pmod n$) implementasyonu.
* **Uçtan Uca Şifreleme (E2EE):** Mesajlar göndericinin cihazında, alıcının **Public Key**'i ile şifrelenir.
* **Anahtar Kalıcılığı:** Kullanıcı oturumu kapattığında anahtarlar `.key` dosyalarında saklanır.

### 3. Veritabanı ve Loglama (SQLite)
* **Kullanıcı ve Grup Yönetimi:** Kullanıcılar, gruplar ve grup üyelikleri ilişkisel tablolarla yönetilir.
* **Metadata Loglama:** Gizlilik gereği mesaj içerikleri **saklanmaz**. Sadece gönderim kanıtı olarak mesajın Hash değeri, gönderici ve hedef tipi (`USER`, `GROUP`, `ALL`) loglanır.
* **Offline Kuyruğu:** Çevrimdışı kullanıcılara giden mesajlar `offline_queue` tablosunda şifreli olarak depolanır.

---

## Teknik Mimari ve Sınıf Yapısı

Proje 4 ana bileşenden oluşmaktadır:

1.  **`RSA.java`:** Şifreleme motoru. Anahtar üretimi ve şifreleme/çözme işlemlerini yapar.
2.  **`DatabaseManager.java`:** SQLite veritabanı bağlantısını yönetir. Kullanıcıları, grupları ve offline mesajları idare eder.
3.  **`Server.java`** Mesajları yönlendirir. Mesaj içeriğini çözemez. İstemci bağlandığında veritabanından güncel grup ve kişi listesini çeker.
4.  **`Client.java`:** Kullanıcı arayüzüdür. Mesajları göndermeden önce hedef kişinin (veya grup üyelerinin) anahtarlarıyla şifreler.

---

## Veritabanı Şeması (Schema)

Veri kalıcılığı için **SQLite** (`chat.db`) kullanılmaktadır. Projenin veritabanı yapısı aşağıdaki gibidir:

```sql
-- 1. Kullanıcılar ve RSA Public Keyleri
CREATE TABLE IF NOT EXISTS users (
    username TEXT PRIMARY KEY,
    public_key_n TEXT NOT NULL,
    public_key_e TEXT NOT NULL
);

-- 2. Gruplar
CREATE TABLE IF NOT EXISTS groups (
    group_name TEXT PRIMARY KEY
);

-- 3. Grup Üyeleri (Many-to-Many İlişki)
CREATE TABLE IF NOT EXISTS group_members (
    group_name TEXT,
    username TEXT,
    PRIMARY KEY (group_name, username),
    FOREIGN KEY(group_name) REFERENCES groups(group_name),
    FOREIGN KEY(username) REFERENCES users(username)
);

-- 4. Mesaj Logları (İçerik GİZLİ, sadece kanıt/log amaçlı)
CREATE TABLE IF NOT EXISTS message_logs (
    id INTEGER PRIMARY KEY AUTOINCREMENT,
    sender TEXT,
    target_type TEXT, -- Değerler: 'USER', 'GROUP', 'ALL'
    target_name TEXT,
    content_hash TEXT, -- Mesajın SHA-256 imzası
    timestamp DATETIME DEFAULT CURRENT_TIMESTAMP
);

-- 5. Offline Mesaj Kuyruğu (Şifreli İçerik Saklanır)
CREATE TABLE IF NOT EXISTS offline_queue (
    id INTEGER PRIMARY KEY AUTOINCREMENT,
    target_user TEXT,      -- Kime teslim edilecek?
    sender TEXT,           -- Kim attı?
    encrypted_content TEXT, -- Sunucunun okuyamadığı şifreli veri
    timestamp DATETIME DEFAULT CURRENT_TIMESTAMP
);
```
## Gerçeklenenler
1. sunucuya bağlı tüm kullanıcılara bir kullanıcnın mesaj göndermesi
2. bir grup kullanıcıya bir kullanıcnın mesaj göndermesi
3. kullanıcın,tek bir kullanıcıya mesaj göndermeesi

## Geliştirlbilinecek kısımlar


## ***Kurulum ve Uygulama bilgisi***
1. Proje dizininde SQLite JDBC sürücüsünün olduğundan emin olun.(githubdaki sqlitee jar dosyasını kullanınız)

2. Sunucuyu Başlat: Server.java dosyasını çalıştırın. (İlk açılışta initDB çalışarak chat.db dosyasını ve tabloları oluşturacaktır).

3. İstemcileri Başlat: Farklı terminallerde istediğiniz kadar Client.java çalıştırın.

4. Kullanıcı adı girerek sisteme dahil olun.

Bir kullanıcının sisteme ilk girişi ise önce sisteme girip sonra mesaj 
Gruplar önceden tanımlanmıştır.
(şimdilik hardcode şeklinde umut isimli kullanıcı veri tabanına kaydoldduğu zaman otomatik olarka gamer ve engineeer grubuna dahil olmaktadır)

###  Geliştirme ve iyileştrime
1. kişiler parola ile giriş yaapabilmeli 
2. belki dışardan grup ekleem yapılmalı belki
3. server feedback geeri ekleenebilir
