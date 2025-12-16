import java.math.BigInteger;
import java.security.SecureRandom;
import java.io.Serializable;
/*
 * =========================================================================================
 * GÜVENLİK NOTU VE KISITLAMALAR (SECURITY DISCLAIMER)
 * =========================================================================================
 * Bu sınıf, RSA algoritmasının matematiksel temelini (Textbook RSA) göstermek amacıyla
 * eğitim projesi kapsamında "manuel" olarak geliştirilmiştir.
 *
 * Gerçek dünya standartlarına (Production Level) kıyasla şu eksikleri içerir:
 *
 * 1. PADDING YOKTUR:
 * Gerçek RSA uygulamaları (PKCS#1 v1.5 veya OAEP) şifrelemeden önce mesaja rastgelelik ekler.
 * Bu kodda Padding uygulanmadığı için şifreleme "Deterministik"tir.
 * Yani; aynı kişiye gönderilen aynı mesajlar (Örn: "Selam") her seferinde
 * aynı şifreli çıktıyı (Ciphertext) üretir. Bu durum trafik analizi riskini doğurur.
 *
 * 2. ANAHTAR GÜVENLİĞİ:
 * Private Key'ler dosya sisteminde (.key dosyası) basit koruma ile saklanmaktadır.
 * Gerçek uygulamalarda 'KeyStore' veya donanımsal güvenlik modülleri (HSM) kullanılır.
 *
 * 3. KİMLİK DOĞRULAMA (MITM RİSKİ):
 * Anahtar dağıtımı sunucu üzerinden "güven ilişkisine" dayalı yapılmaktadır.
 * Sertifika Otoritesi (CA) veya Dijital İmza olmadığı için, sunucunun
 * araya girme (Man-in-the-Middle) riskine karşı teorik bir açık bulunur.
 * =========================================================================================
 */
public class RSA implements Serializable {
    private BigInteger n, d, e;

    // Anahtar oluşturma (Constructor)
    public RSA(int bitLength) {
        SecureRandom r = new SecureRandom();
        // İki büyük asal sayı seç (p ve q)
        BigInteger p = new BigInteger(bitLength / 2, 100, r);
        BigInteger q = new BigInteger(bitLength / 2, 100, r);

        // n = p * q
        n = p.multiply(q);

        // phi = (p-1) * (q-1)
        BigInteger phi = (p.subtract(BigInteger.ONE)).multiply(q.subtract(BigInteger.ONE));

        // e seçimi (genelde 65537 tercih edilir ama burada hesaplıyoruz)
        e = new BigInteger("65537");
        while (phi.gcd(e).intValue() > 1) {
            e = e.add(new BigInteger("2"));
        }

        // d = e'nin tersi mod phi
        d = e.modInverse(phi);
    }

    // Şifreleme: c = m^e mod n
    public static String encrypt(String message, BigInteger receiverN, BigInteger receiverE) {
        return new BigInteger(message.getBytes()).modPow(receiverE, receiverN).toString();
    }

    // Şifre Çözme: m = c^d mod n
    public String decrypt(String encryptedMessage) {
        return new String(new BigInteger(encryptedMessage).modPow(d, n).toByteArray());
    }

    public RSA(BigInteger n, BigInteger e, BigInteger d) {
        this.n = n;
        this.e = e;
        this.d = d;
    }
    public BigInteger getPublicKeyN() { return n; }
    public BigInteger getPublicKeyE() { return e; }
    public BigInteger getPrivateKeyD() { return d; }
}