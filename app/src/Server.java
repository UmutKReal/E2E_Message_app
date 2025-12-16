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
        dbManager.setupDemoData(); // <--- DEMO VERİLERİNİ YÜKLE

        System.out.println("Sunucu başlatıldı. Hazır gruplar ve kullanıcılar yüklendi.");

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

                // Login
                username = (String) in.readObject();
                pubN = (BigInteger) in.readObject();
                pubE = (BigInteger) in.readObject();


                System.out.println(username + " online oldu.");

                // DÜZELTME: Sadece online olanları değil, DB'deki HERKESİN anahtarını gönder.
                // Böylece offline kişiye de doğru şifreli mesaj atılabilir.
                List<String> allKeys = dbManager.getAllUsersKeys();
                for (String keyInfo : allKeys) {
                    // keyInfo formatı: "enes:12345:6789"
                    // Kendisi hariç diğer anahtarları gönder
                    if (!keyInfo.startsWith(username + ":")) {
                        out.writeObject("KEY_EXCHANGE");
                        out.writeObject(keyInfo);
                    }
                }

                // Ayrıca yeni gelen kişiyi (beni) de diğer ONLINE olanlara duyur
                synchronized (clients) {
                    for (ClientHandler client : clients.values()) {
                        if (!client.username.equals(this.username)) {
                            client.out.writeObject("KEY_EXCHANGE");
                            client.out.writeObject(this.username + ":" + this.pubN + ":" + this.pubE);
                        }
                    }
                }

                // Kullanıcı Key'ini güncelle (Demo verisindeki dummy key yerine gerçeği gelsin)
                dbManager.registerUser(username, pubN, pubE);

                synchronized (clients) { clients.put(username, this); }
                System.out.println(username + " online oldu.");

                // Offline Mesajları Teslim Et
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
                    String target = (String) in.readObject(); // Örn: "engineers" veya "muhammet"
                    String content = (String) in.readObject();

                    // LOGLAMA
                    dbManager.logMessage(username, "MSG", target, content);

                    // Hedef Listesini Belirle
                    List<String> targetUsers = new ArrayList<>();

                    if (target.equalsIgnoreCase("everyone")) {
                        // Veritabanındaki TÜM kullanıcıları çekmemiz lazım ama
                        // basitlik için online olanlar + DB'deki demo kullanıcıları hedefleyelim
                        // Burada manuel listeyi kullanıyoruz senaryo gereği:
                        targetUsers.addAll(Arrays.asList("umut", "muhammet", "enes", "ömer", "ali"));
                    }
                    else if (isGroup(target)) {
                        // Veritabanından grup üyelerini çek
                        targetUsers = dbManager.getGroupMembers(target);
                    }
                    else {
                        // Tekil Kullanıcı
                        targetUsers.add(target);
                    }

                    // Mesajı Dağıt ve Rapor Ver
                    for (String targetUser : targetUsers) {
                        if (targetUser.equals(username)) continue; // Kendine atma

                        sendToUser(targetUser, content, target.equalsIgnoreCase("everyone") ? "everyone" : target);
                    }
                }

            } catch (Exception e) {
                System.out.println(username + " düştü.");
            } finally {
                synchronized (clients) { clients.remove(username); }
            }
        }

        // Yardımcı Metot: Mesajı Gönder veya Kaydet
        private void sendToUser(String targetUser, String content, String context) throws IOException {
            ClientHandler targetClient;
            synchronized (clients) {
                targetClient = clients.get(targetUser);
            }

            if (targetClient != null) {
                // KULLANICI ONLİNE
                targetClient.out.writeObject(username + " (@" + context + ")");
                targetClient.out.writeObject(content);

                // Gönderene Rapor Ver
                out.writeObject("SERVER");
                out.writeObject("-> Mesaj " + targetUser + " kişisine iletildi.");
            } else {
                // KULLANICI OFFLINE
                dbManager.addOfflineMessage(targetUser, username + " (@" + context + ")", content);

                // Gönderene Rapor Ver
                out.writeObject("SERVER");
                out.writeObject("-> " + targetUser + " şu an çevrimdışı. Mesaj kaydedildi.");
            }
        }

        private boolean isGroup(String name) {
            // Basit kontrol, normalde DB'den "groups" tablosuna bakılır
            return name.equals("engineers") || name.equals("gamers");
        }
    }
}