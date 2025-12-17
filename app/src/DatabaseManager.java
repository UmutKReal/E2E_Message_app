import java.sql.*;
import java.util.ArrayList;
import java.util.List;
import java.security.MessageDigest;
import java.math.BigInteger;
import java.util.Map;
import java.util.HashMap;
public class DatabaseManager {

    // Veritabanı bağlantısını kurar
    private Connection connect() {
        String url = "jdbc:sqlite:chat.db";
        Connection conn = null;
        try {
            Class.forName("org.sqlite.JDBC"); // Sürücüyü yükle
            conn = DriverManager.getConnection(url);
        } catch (Exception e) {
            System.out.println("DB Bağlantı Hatası: " + e.getMessage());
        }
        return conn;
    }

    // 1. TABLOLARI OLUŞTURMA (Schema)
    public void initDB() {
        String[] sqlStatements = {
                // Kullanıcılar ve Public Keyleri
                "CREATE TABLE IF NOT EXISTS users (" +
                        " username TEXT PRIMARY KEY," +
                        " public_key_n TEXT NOT NULL," +
                        " public_key_e TEXT NOT NULL" +
                        ");",

                // Gruplar
                "CREATE TABLE IF NOT EXISTS groups (" +
                        " group_name TEXT PRIMARY KEY" +
                        ");",

                // Grup Üyeleri
                "CREATE TABLE IF NOT EXISTS group_members (" +
                        " group_name TEXT," +
                        " username TEXT," +
                        " PRIMARY KEY (group_name, username)," +
                        " FOREIGN KEY(group_name) REFERENCES groups(group_name)," +
                        " FOREIGN KEY(username) REFERENCES users(username)" +
                        ");",

                // Mesaj Logları (Hash'li kanıt niteliğinde arşiv)
                "CREATE TABLE IF NOT EXISTS message_logs (" +
                        " id INTEGER PRIMARY KEY AUTOINCREMENT," +
                        " sender TEXT," +
                        " target_type TEXT," + // 'USER', 'GROUP', 'ALL'
                        " target_name TEXT," +
                        " content_hash TEXT," +
                        " timestamp DATETIME DEFAULT CURRENT_TIMESTAMP" +
                        ");",

                // Offline Mesaj Kuyruğu (Şifreli mesajlar burada bekler)
                "CREATE TABLE IF NOT EXISTS offline_queue (" +
                        " id INTEGER PRIMARY KEY AUTOINCREMENT," +
                        " target_user TEXT," +      // Kime teslim edilecek?
                        " sender TEXT," +           // Kim attı?
                        " encrypted_content TEXT," + // Şifreli veri
                        " timestamp DATETIME DEFAULT CURRENT_TIMESTAMP" +
                        ");"
        };

        try (Connection conn = this.connect(); Statement stmt = conn.createStatement()) {
            for (String sql : sqlStatements) {
                stmt.execute(sql);
            }
            System.out.println("Veritabanı tabloları hazır.");
        } catch (SQLException e) {
            System.out.println("Tablo oluşturma hatası: " + e.getMessage());
        }
    }

    // ---------------- KULLANICI İŞLEMLERİ ----------------

    // Kullanıcı ilk bağlandığında Key'lerini kaydeder
    public void registerUser(String username, BigInteger n, BigInteger e) {
        String sql = "INSERT OR REPLACE INTO users(username, public_key_n, public_key_e) VALUES(?,?,?)";
        try (Connection conn = this.connect(); PreparedStatement pstmt = conn.prepareStatement(sql)) {
            pstmt.setString(1, username);
            pstmt.setString(2, n.toString());
            pstmt.setString(3, e.toString());
            pstmt.executeUpdate();
        } catch (SQLException ex) {
            System.out.println("Kullanıcı kayıt hatası: " + ex.getMessage());
        }
    }

    // Bir kullanıcının Public Key'ini getirir (Şifreleme için gerekli)
    // Dönen dizi: [modulus (n), exponent (e)]
    public String[] getUserPublicKey(String username) {
        String sql = "SELECT public_key_n, public_key_e FROM users WHERE username = ?";
        try (Connection conn = this.connect(); PreparedStatement pstmt = conn.prepareStatement(sql)) {
            pstmt.setString(1, username);
            ResultSet rs = pstmt.executeQuery();
            if (rs.next()) {
                return new String[]{rs.getString("public_key_n"), rs.getString("public_key_e")};
            }
        } catch (SQLException ex) {
            System.out.println("Key getirme hatası: " + ex.getMessage());
        }
        return null;
    }
// ön veri ekleme
public void setupDemoData() {
    System.out.println("Demo verileri yükleniyor...");

    // 1. Grupları Oluştur (Burası kalsın, sorun yok)
    createGroup("engineers");
    createGroup("gamers");
    System.out.println("Demo grupları hazırlandı. Kullanıcıların giriş yapması bekleniyor.");
}

    // ---------------- GRUP İŞLEMLERİ ----------------

    public void createGroup(String groupName) {
        String sql = "INSERT OR IGNORE INTO groups(group_name) VALUES(?)";
        try (Connection conn = this.connect(); PreparedStatement pstmt = conn.prepareStatement(sql)) {
            pstmt.setString(1, groupName);
            pstmt.executeUpdate();
        } catch (SQLException e) {
            System.out.println(e.getMessage());
        }
    }

    public void addGroupMember(String groupName, String username) {
        String sql = "INSERT OR IGNORE INTO group_members(group_name, username) VALUES(?,?)";
        try (Connection conn = this.connect(); PreparedStatement pstmt = conn.prepareStatement(sql)) {
            pstmt.setString(1, groupName);
            pstmt.setString(2, username);
            pstmt.executeUpdate();
        } catch (SQLException e) {
            System.out.println(e.getMessage());
        }
    }

    // Grubun üyelerini listeler (Broadcast yaparken lazım olacak)
    public List<String> getGroupMembers(String groupName) {
        List<String> members = new ArrayList<>();
        String sql = "SELECT username FROM group_members WHERE group_name = ?";
        try (Connection conn = this.connect(); PreparedStatement pstmt = conn.prepareStatement(sql)) {
            pstmt.setString(1, groupName);
            ResultSet rs = pstmt.executeQuery();
            while (rs.next()) {
                members.add(rs.getString("username"));
            }
        } catch (SQLException e) {
            System.out.println(e.getMessage());
        }
        return members;
    }

    // Tüm grupları ve üyelerini getirir: Map<GrupAdı, "uye1,uye2,uye3">
    public Map<String, String> getAllGroupsAndMembers() {
        Map<String, String> groups = new HashMap<>();
        // group_members tablosunu sorgula: group_name ve username
        String sql = "SELECT group_name, username FROM group_members";

        try (Connection conn = this.connect(); Statement stmt = conn.createStatement(); ResultSet rs = stmt.executeQuery(sql)) {
            while (rs.next()) {
                String gName = rs.getString("group_name");
                String uName = rs.getString("username");

                // Eğer grup map'te varsa üstüne ekle, yoksa yeni başlat
                if (groups.containsKey(gName)) {
                    groups.put(gName, groups.get(gName) + "," + uName);
                } else {
                    groups.put(gName, uName);
                }
            }
        } catch (SQLException e) {
            System.out.println("Grup listesi hatası: " + e.getMessage());
        }
        return groups;
    }

    // ---------------- MESAJ LOGLAMA VE OFFLINE KUYRUK ----------------

    // 1. Genel Log: Sadece Hash saklanır (Güvenlik kanıtı)
    public void logMessage(String sender, String targetType, String targetName, String encryptedContent) {
        String sql = "INSERT INTO message_logs(sender, target_type, target_name, content_hash) VALUES(?,?,?,?)";
        try (Connection conn = this.connect(); PreparedStatement pstmt = conn.prepareStatement(sql)) {
            pstmt.setString(1, sender);
            pstmt.setString(2, targetType);
            pstmt.setString(3, targetName);
            pstmt.setString(4, sha256(encryptedContent)); // İçeriğin kendisini değil, Hash'ini saklıyoruz
            pstmt.executeUpdate();
        } catch (SQLException e) {
            System.out.println("Log hatası: " + e.getMessage());
        }
    }

    // 2. Offline Mesaj Ekleme: Kullanıcı bağlı değilse buraya yazılır
    public void addOfflineMessage(String targetUser, String sender, String encryptedContent) {
        String sql = "INSERT INTO offline_queue(target_user, sender, encrypted_content) VALUES(?,?,?)";
        try (Connection conn = this.connect(); PreparedStatement pstmt = conn.prepareStatement(sql)) {
            pstmt.setString(1, targetUser);
            pstmt.setString(2, sender);
            pstmt.setString(3, encryptedContent);
            pstmt.executeUpdate();
            System.out.println("Mesaj offline kuyruğa eklendi: " + targetUser);
        } catch (SQLException e) {
            System.out.println("Offline mesaj hatası: " + e.getMessage());
        }
    }

    // 3. Offline Mesajları Çekme (Kullanıcı giriş yapınca çağrılır)
    public List<String> getAndClearOfflineMessages(String targetUser) {
        List<String> messages = new ArrayList<>();
        String selectSql = "SELECT id, sender, encrypted_content FROM offline_queue WHERE target_user = ?";
        String deleteSql = "DELETE FROM offline_queue WHERE id = ?";

        try (Connection conn = this.connect()) {
            // Önce mesajları çek
            PreparedStatement selectStmt = conn.prepareStatement(selectSql);
            selectStmt.setString(1, targetUser);
            ResultSet rs = selectStmt.executeQuery();

            while (rs.next()) {
                int id = rs.getInt("id");
                String sender = rs.getString("sender");
                String content = rs.getString("encrypted_content");

                // Format: GÖNDEREN:ŞİFRELİ_MESAJ
                messages.add(sender + ":" + content);

                // Okunan mesajı kuyruktan sil
                PreparedStatement deleteStmt = conn.prepareStatement(deleteSql);
                deleteStmt.setInt(1, id);
                deleteStmt.executeUpdate();
            }
        } catch (SQLException e) {
            System.out.println("Offline mesaj çekme hatası: " + e.getMessage());
        }
        return messages;
    }

    //SHA-256 Hash Fonksiyonu
    private String sha256(String base) {
        try {
            MessageDigest digest = MessageDigest.getInstance("SHA-256");
            byte[] hash = digest.digest(base.getBytes("UTF-8"));
            StringBuilder hexString = new StringBuilder();
            for (byte b : hash) {
                String hex = Integer.toHexString(0xff & b);
                if (hex.length() == 1) hexString.append('0');
                hexString.append(hex);
            }
            return hexString.toString();
        } catch (Exception ex) {
            throw new RuntimeException(ex);
        }
    }

    // Tüm kayıtlı kullanıcıların anahtarlarını getirir (Offline olsalar bile)
    public List<String> getAllUsersKeys() {
        List<String> userKeys = new ArrayList<>();
        String sql = "SELECT username, public_key_n, public_key_e FROM users";

        try (Connection conn = this.connect(); Statement stmt = conn.createStatement(); ResultSet rs = stmt.executeQuery(sql)) {
            while (rs.next()) {
                String u = rs.getString("username");
                String n = rs.getString("public_key_n");
                String e = rs.getString("public_key_e");
                // Format: username:n:e
                userKeys.add(u + ":" + n + ":" + e);
            }
        } catch (SQLException ex) {
            System.out.println("Anahtar listesi hatası: " + ex.getMessage());
        }
        return userKeys;
    }



}