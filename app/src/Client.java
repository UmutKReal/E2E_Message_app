import java.io.*;
import java.net.*;
import java.util.Scanner;
import java.math.BigInteger;
import java.util.Map;
import java.util.HashMap;

public class Client {
    // Kullanıcıların Public Key'lerini saklayan hafıza
    private static Map<String, BigInteger[]> keyDirectory = new HashMap<>();
    // Sadece tanım kalsın, içi boş olsun. Sunucu dolduracak.
    private static Map<String, String[]> groupDefinitions = new HashMap<>();
    private static RSA rsa;
    private static String myUsername;
    private static MessageStorage messageStorage;

    // "throws Exception" ekleyerek Java'nın katı kurallarını aştık
    public static void main(String[] args) throws Exception {
        Scanner scanner = new Scanner(System.in);

        System.out.println("=== GÜVENLİ MESAJLAŞMA SİSTEMİ ===");
        System.out.print("Kullanıcı Adınız (örn: umut,enes,muhammet,ali,ömer): ");
        myUsername = scanner.nextLine();
        messageStorage = new MessageStorage(myUsername);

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
                        // --- YENİ EKLENEN KISIM: GRUP GÜNCELLEMESİ ---
                        if (sender.equals("GROUP_UPDATE")) {
                            // Gelen format: "engineers:umut,muhammet,ali"
                            String[] mainParts = content.split(":", 2);
                            String groupName = mainParts[0];
                            String memberString = mainParts[1];

                            // Virgülle ayrılmış üyeleri diziye çevir
                            String[] members = memberString.split(",");

                            groupDefinitions.put(groupName, members);
                            // System.out.println("(Bilgi: " + groupName + " grubu güncellendi.)");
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
                                messageStorage.logReceivedMessage(sender, decrypted);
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

            // --- MESAJ GÖNDERME DÖNGÜSÜ (FİNAL VERSİYON) ---
            while (true) {
                System.out.print("> ");
                String input = scanner.nextLine();

                if (input.equalsIgnoreCase("/exit")) {
                    break;
                }

                if (input.equalsIgnoreCase("/help")) {
                    printHelp();
                }

                // --- YENİ KOMUT: GRUPLARI LİSTELE ---
                if (input.equalsIgnoreCase("/groups")) {
                    System.out.println("\n=== GRUP LİSTESİ VE ÜYELER ===");
                    if (groupDefinitions.isEmpty()) {
                        System.out.println(">> Henüz tanımlı grup yok.");
                    } else {
                        for (Map.Entry<String, String[]> entry : groupDefinitions.entrySet()) {
                            String groupName = entry.getKey();
                            String[] members = entry.getValue();

                            // Diziyi güzel bir stringe çevir: [ali, veli] -> "ali, veli"
                            String memberList = String.join(", ", members);

                            System.out.println("Grup: " + groupName);
                            System.out.println("Üyeler: " + memberList);
                            System.out.println("-----------------------------");
                        }
                    }
                    continue;
                }

                // --- EKSTRA KOMUT: KAYITLI KİŞİLERİ LİSTELE ---
                if (input.equalsIgnoreCase("/users")) {
                    System.out.println("\n=== REHBERDEKİ KİŞİLER (ANAHTARI OLANLAR) ===");
                    for (String user : keyDirectory.keySet()) {
                        if(user.equals(myUsername)) System.out.print(user + " (Siz), ");
                        else System.out.print(user + ", ");
                    }
                    System.out.println("\n-----------------------------");
                    continue;
                }

                // --- YENİ KOMUT: MESAJ GEÇMİŞİ ---
                if (input.equalsIgnoreCase("/history")) {
                    System.out.println(messageStorage.getHistory());
                    continue;
                }

                if (input.startsWith("@")) {
                    String[] parts = input.split(" ", 2);

                    if (parts.length < 2) {
                        System.out.println("HATA: Mesaj içeriği girmediniz.");
                        continue;
                    }

                    String target = parts[0].substring(1); // @ işaretini at
                    String rawMessage = parts[1];

                    // KİMLERE GİDECEK? LİSTEYİ HAZIRLA
                    // Map<KullanıcıAdı, GörünürMesajPrefixi>
                    Map<String, String> dispatchList = new HashMap<>();

                    // 1. SENARYO: HERKESE (@everyone)
                    if (target.equalsIgnoreCase("everyone")) {
                        for (String user : keyDirectory.keySet()) {
                            if (!user.equals(myUsername)) {
                                dispatchList.put(user, "[Duyuru] ");
                            }
                        }
                        System.out.println(">> Mesaj tüm sisteme dağıtılıyor...");
                    }
                    // 2. SENARYO: GRUBA (@gamers)
                    else if (groupDefinitions.containsKey(target)) {
                        String[] members = groupDefinitions.get(target);
                        for (String member : members) {
                            if (!member.equals(myUsername)) {
                                // Mesajın başına grup adını ekliyoruz ki alan kişi anlasın
                                dispatchList.put(member, "[Grup: " + target + "] ");
                            }
                        }
                        System.out.println(">> Mesaj '" + target + "' grubuna dağıtılıyor...");
                    }
                    // 3. SENARYO: TEK KİŞİYE (@enes)
                    else if (keyDirectory.containsKey(target)) {
                        dispatchList.put(target, ""); // Prefix yok, özel mesaj
                    }
                    // 4. HATA SENARYOSU: KİMSE YOK
                    else {
                        System.out.println("!!! HATA: '" + target + "' adında bir kullanıcı veya grup bulunamadı.");
                        System.out.println("    Mevcut Gruplar: " + groupDefinitions.keySet());
                        System.out.println("    Mevcut Kişiler: " + keyDirectory.keySet());
                        continue; // Döngü başına dön
                    }

                    // Gönderilen mesajı kaydet (dispatch öncesi, tek seferlik)
                    messageStorage.logSentMessage("@" + target, rawMessage);

                    // LİSTEDEKİ HERKES İÇİN TEK TEK ŞİFRELE VE YOLLA
                    for (Map.Entry<String, String> entry : dispatchList.entrySet()) {
                        String receiver = entry.getKey();
                        String prefix = entry.getValue();
                        String finalMessageContent = prefix + rawMessage;

                        BigInteger[] receiverKey = keyDirectory.get(receiver);

                        if (receiverKey != null) {
                            // KRİTİK NOKTA: Alıcının kendi anahtarıyla şifrele
                            String encryptedMsg = RSA.encrypt(finalMessageContent, receiverKey[0], receiverKey[1]);

                            // Sunucuya TEKİL mesaj olarak yolla.
                            // Sunucu bunu normal bir mesaj sanacak ama sorun değil, önemli olan şifrenin çözülmesi.
                            out.writeObject(receiver);
                            out.writeObject(encryptedMsg);
                            out.flush();
                        } else {
                            System.out.println("UYARI: " + receiver + " için anahtar bulunamadı (Offline olabilir veya hiç karşılaşmadınız).");
                        }
                    }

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
        System.out.println("4. Grupları Gör:    /groups");
        System.out.println("5. Kişileri Gör:    /users");
        System.out.println("6. Mesaj Geçmişi:   /history");
        System.out.println("7. Çıkış:           /exit");
        System.out.println("------------------\n");
    }
}