import java.io.*;
import java.net.*;
import java.util.Scanner;
import java.math.BigInteger;
import java.util.Map;
import java.util.HashMap;

public class Client {
    // Kullanıcıların Public Key'lerini saklayan hafıza
    private static Map<String, BigInteger[]> keyDirectory = new HashMap<>();

    private static RSA rsa;
    private static String myUsername;

    // "throws Exception" ekleyerek Java'nın katı kurallarını aştık
    public static void main(String[] args) throws Exception {
        Scanner scanner = new Scanner(System.in);

        System.out.println("=== GÜVENLİ MESAJLAŞMA SİSTEMİ ===");
        System.out.print("Kullanıcı Adınız (örn: umut,enes,muhammet,ali,ömer): ");
        myUsername = scanner.nextLine();

        try {
            // 1. RSA Anahtarların yoksa Üret (1024 bit), varsa dosyadan çek
            File keyFile = new File(myUsername + ".key");

            if (keyFile.exists()) {
                System.out.println(">> Eski anahtarlarınız bulundu ve yükleniyor...");
                try (ObjectInputStream ois = new ObjectInputStream(new FileInputStream(keyFile))) {
                    BigInteger n = (BigInteger) ois.readObject();
                    BigInteger e = (BigInteger) ois.readObject();
                    BigInteger d = (BigInteger) ois.readObject();

                    // Eski anahtarlarla RSA nesnesini oluştur
                    rsa = new RSA(n, e, d);
                }
            } else {
                System.out.println(">> Yeni kullanıcı! Anahtarlar oluşturuluyor...");
                rsa = new RSA(1024);

                // Anahtarları dosyaya kaydet
                try (ObjectOutputStream oos = new ObjectOutputStream(new FileOutputStream(keyFile))) {
                    oos.writeObject(rsa.getPublicKeyN());
                    oos.writeObject(rsa.getPublicKeyE());
                    oos.writeObject(rsa.getPrivateKeyD());
                }
                System.out.println(">> Anahtarlar '" + keyFile.getName() + "' dosyasına kaydedildi.");
            }

            // 2. Sunucuya Bağlan
            Socket socket = new Socket("localhost", 12345);
            ObjectOutputStream out = new ObjectOutputStream(socket.getOutputStream());
            ObjectInputStream in = new ObjectInputStream(socket.getInputStream());

            // 3. Kimlik Bilgilerini Gönder (Login)
            out.writeObject(myUsername);
            out.writeObject(rsa.getPublicKeyN());
            out.writeObject(rsa.getPublicKeyE());

            System.out.println(">> Sunucuya bağlanıldı! Sohbet başladı.");
            printHelp();

            // --- GELEN MESAJLARI DİNLEYEN THREAD ---
            Thread listenerThread = new Thread(() -> {
                try {
                    while (true) {
                        Object senderObj = in.readObject();
                        Object msgObj = in.readObject();

                        String sender = (String) senderObj;
                        String content = (String) msgObj;

                        // KEY EXCHANGE
                        if (sender.equals("KEY_EXCHANGE")) {
                            String[] parts = content.split(":");
                            String user = parts[0];
                            BigInteger n = new BigInteger(parts[1]);
                            BigInteger e = new BigInteger(parts[2]);
                            keyDirectory.put(user, new BigInteger[]{n, e});
                            continue;
                        }

                        // SERVER MESAJI
                        if (sender.equals("SERVER")) {
                            System.out.println("\n--- [SUNUCU BİLDİRİMİ] ---");
                            System.out.println(content);
                            System.out.println("--------------------------");
                        } else {
                            // KULLANICI MESAJI (ŞİFRELİ)
                            try {
                                String decrypted = rsa.decrypt(content);
                                System.out.println("\n[" + sender + "]: " + decrypted);
                            } catch (Exception e) {
                                System.out.println("\n[" + sender + "] (Şifreli/Çözülemedi): " + content);
                            }
                        }
                        System.out.print("> ");
                    }
                } catch (Exception e) {
                    System.out.println("\n!!! Bağlantı koptu veya sunucu kapandı.");
                    System.exit(0);
                }
            });
            listenerThread.start();

            // --- MESAJ GÖNDERME DÖNGÜSÜ ---
            while (true) {
                System.out.print("> ");
                String input = scanner.nextLine();

                if (input.equalsIgnoreCase("/exit")) {
                    break;
                }

                if (input.startsWith("@")) {
                    String[] parts = input.split(" ", 2);

                    if (parts.length < 2) {
                        System.out.println("HATA: Mesaj içeriği girmediniz.");
                        continue;
                    }

                    String target = parts[0].substring(1);
                    String message = parts[1];
                    String encryptedMsg = "";

                    BigInteger[] targetKey = keyDirectory.get(target);

                    if (targetKey != null) {
                        // Hedefin anahtarı var -> E2EE
                        encryptedMsg = RSA.encrypt(message, targetKey[0], targetKey[1]);
                    } else {
                        // Grup veya anahtar yok -> Basit Şifreleme (Kendi anahtarımızla)
                        encryptedMsg = RSA.encrypt(message, rsa.getPublicKeyN(), rsa.getPublicKeyE());
                    }

                    out.writeObject(target);
                    out.writeObject(encryptedMsg);
                    out.flush();
                } else {
                    System.out.println("HATA: Mesajlar '@' ile başlamalıdır.");
                    printHelp();
                }
            }
            socket.close();
            scanner.close();

        } catch (Exception e) { // Exception yaparak tüm hataları kapsadık
            System.out.println("HATA: " + e.getMessage());
            e.printStackTrace(); // Hatanın ne olduğunu görmek için
        }
    }

    private static void printHelp() {
        System.out.println("\nKULLANIM KILAVUZU:");
        System.out.println("------------------");
        System.out.println("1. Herkese Mesaj:   @everyone Merhaba arkadaşlar");
        System.out.println("2. Gruba Mesaj:     @engineers Toplantı var mı?");
        System.out.println("3. Kişiye Mesaj:    @enes Akşam geliyor musun?");
        System.out.println("4. Çıkış:           /exit");
        System.out.println("------------------\n");
    }
}