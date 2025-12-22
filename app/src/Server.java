import java.io.*;
import java.net.*;
import java.util.*;
import java.math.BigInteger;

public class Server {
    private static Map<String, ClientHandler> clients = new HashMap<>();
    private static DatabaseManager dbManager = new DatabaseManager();

    public static void main(String[] args) throws IOException {
        ServerSocket serverSocket = new ServerSocket(12345);
        dbManager.initDB();
        dbManager.setupDemoData(); // Grupları (engineers, gamers) oluşturur

        System.out.println("Sunucu başlatıldı. Bağlantılar bekleniyor...");

        while (true) {
            Socket socket = serverSocket.accept();
            new Thread(new ClientHandler(socket)).start();
        }
    }

    static class ClientHandler implements Runnable {
        private Socket socket;
        private ObjectOutputStream out;
        private ObjectInputStream in;
        private String username;
        public BigInteger pubN, pubE;

        public ClientHandler(Socket socket) { this.socket = socket; }

        @Override
        public void run() {
            try {
                out = new ObjectOutputStream(socket.getOutputStream());
                in = new ObjectInputStream(socket.getInputStream());

                // 1. LOGIN İŞLEMLERİ
                username = (String) in.readObject();
                pubN = (BigInteger) in.readObject();
                pubE = (BigInteger) in.readObject();

                System.out.println(username + " giriş yaptı.");

                // 2. VERİTABANI GÜNCELLEME (ANAHTARLARI KAYDET)
                // Kullanıcının adını ve anahtarını veritabanındaki users tablosuna kaydediyor
                dbManager.registerUser(username, pubN, pubE);

                // --- EKLENEN KISIM 1: OTOMATİK GRUP ATAMA (DEMO) ---
                // Veritabanı sıfırlandığı için kullanıcıları kodla gruba ekliyoruz.
                // Herkesi 'gamers' grubuna ekleyelim ki test kolay olsun:
                dbManager.addGroupMember("gamers", username);

                // Umut ve Muhammet'i ek olarak engineers'a ekleyelim:
                if(username.equals("umut") || username.equals("muhammet")) {
                    dbManager.addGroupMember("engineers", username);
                }
                // ----------------------------------------------------
                //////////////////////////////////sıkıntılı biraz
                // 3. ANAHTARLARI PAYLAŞ (KEY EXCHANGE)
                // Yeni gelene herkesin anahtarını ver
                List<String> allKeys = dbManager.getAllUsersKeys();
                for (String keyInfo : allKeys) {
                    if (!keyInfo.startsWith(username + ":")) {
                        out.writeObject("KEY_EXCHANGE");
                        out.writeObject(keyInfo);
                    }
                }

                // Diğerlerine yeni geleni tanıt
                synchronized (clients) {
                    for (ClientHandler client : clients.values()) {
                        // Kendisi hariç diğerlerine
                        if (!client.username.equals(this.username)) {
                            client.out.writeObject("KEY_EXCHANGE");
                            client.out.writeObject(this.username + ":" + this.pubN + ":" + this.pubE);
                        }
                    }
                }

                synchronized (clients) { clients.put(username, this); }

                // --- EKLENEN KISIM 2: GRUP BİLGİSİNİ HERKESE YAY ---
                // Yeni biri gruba girdiği için listenin güncel halini HERKESE yolluyoruz.
                // Böylece Umut online iken Enes gelirse, Umut'un listesine Enes de eklenir.
                broadcastGroupUpdates();
                // ---------------------------------------------------

                // 4. OFFLINE MESAJLARI TESLİM ET
                List<String> offlineMessages = dbManager.getAndClearOfflineMessages(username);
                if (!offlineMessages.isEmpty()) {
                    out.writeObject("SERVER");
                    out.writeObject("Siz yokken gelen " + offlineMessages.size() + " mesajınız var:");
                    for (String msg : offlineMessages) {
                        String[] parts = msg.split(":", 2);
                        out.writeObject(parts[0]); // Gönderen
                        out.writeObject(parts[1]); // Mesaj
                    }
                }

                // --- MESAJ DÖNGÜSÜ ---
                while (true) {
                    String target = (String) in.readObject();
                    String content = (String) in.readObject();

                    // --- YENİ: GRUP OLUŞTURMA İSTEĞİ ---
                    if (target.equals("CREATE_GROUP")) {
                        // Format: "grupadi:uye1,uye2,uye3"
                        String[] parts = content.split(":", 2);
                        String groupName = parts[0];
                        String[] members = parts[1].split(",");
                        
                        // Grubu oluştur
                        dbManager.createGroup(groupName);
                        
                        // Üyeleri ekle
                        for (String member : members) {
                            dbManager.addGroupMember(groupName, member.trim());
                        }
                        
                        System.out.println("Yeni grup oluşturuldu: " + groupName + " - Üyeler: " + parts[1]);
                        
                        // Tüm bağlı istemcilere grup güncellemesi gönder
                        broadcastGroupUpdates();
                        
                        // Oluşturan kişiye onay mesajı gönder
                        out.writeObject("SERVER");
                        out.writeObject("'" + groupName + "' grubu başarıyla oluşturuldu!");
                        out.flush();
                        continue;
                    }

                    // Loglama
                    dbManager.logMessage(username, "USER", target, content);

                    // Hedefe Yolla
                    sendToUser(target, content);
                }

            } catch (Exception e) {
                System.out.println(username + " ayrıldı.");
            } finally {
                synchronized (clients) { clients.remove(username); }
            }
        }

        // --- YENİ YARDIMCI METOT: GRUPLARI HERKESE GÖNDER ---
        private void broadcastGroupUpdates() {
            Map<String, String> allGroups = dbManager.getAllGroupsAndMembers();

            synchronized (clients) {
                for (ClientHandler client : clients.values()) {
                    try {
                        for (Map.Entry<String, String> entry : allGroups.entrySet()) {
                            // "GROUP_UPDATE"
                            // "gamers:umut,enes,ali"
                            client.out.writeObject("GROUP_UPDATE");
                            client.out.writeObject(entry.getKey() + ":" + entry.getValue());
                            client.out.flush(); // Garanti olsun diye flush
                        }
                    } catch (IOException e) {
                        System.out.println("Grup güncelleme hatası: " + e.getMessage());
                    }
                }
            }
        }

        private void sendToUser(String targetUser, String content) throws IOException {
            ClientHandler targetClient;
            synchronized (clients) {
                targetClient = clients.get(targetUser);
            }

            if (targetClient != null) {
                // ONLINE
                targetClient.out.writeObject(username);
                targetClient.out.writeObject(content);
            } else {
                // OFFLINE
                dbManager.addOfflineMessage(targetUser, username, content);
                // Geri bildirim (İsteğe bağlı)
                // out.writeObject("SERVER");
                // out.writeObject("-> " + targetUser + " çevrimdışı, mesaj kaydedildi.");
            }
        }
    }
}