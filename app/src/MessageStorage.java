import java.io.*;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;

/**
 * Yerel mesaj geçmişini yöneten yardımcı sınıf.
 * Gönderilen ve alınan mesajları düz metin dosyasına kaydeder.
 */
public class MessageStorage {
    private String historyFilePath;
    private static final DateTimeFormatter formatter = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");

    public MessageStorage(String username) {
        this.historyFilePath = "chat_history_" + username + ".txt";
    }

    /**
     * Gönderilen bir mesajı kaydet.
     * @param target Hedef kullanıcı veya grup adı (@ ile birlikte)
     * @param content Mesaj içeriği
     */
    public void logSentMessage(String target, String content) {
        String timestamp = LocalDateTime.now().format(formatter);
        String logLine = String.format("[%s] [SENT] To: %s | %s%n", timestamp, target, content);
        appendToFile(logLine);
    }

    /**
     * Alınan bir mesajı kaydet.
     * @param sender Gönderen kullanıcı adı
     * @param content Çözülmüş mesaj içeriği
     */
    public void logReceivedMessage(String sender, String content) {
        String timestamp = LocalDateTime.now().format(formatter);
        String logLine = String.format("[%s] [RECV] From: %s | %s%n", timestamp, sender, content);
        appendToFile(logLine);
    }

    /**
     * Kaydedilmiş mesaj geçmişini oku ve döndür.
     * @return Geçmiş mesajların string'i, dosya yoksa bilgi mesajı
     */
    public String getHistory() {
        File historyFile = new File(historyFilePath);
        if (!historyFile.exists()) {
            return ">> Henüz kayıtlı mesaj geçmişi yok.";
        }

        StringBuilder sb = new StringBuilder();
        sb.append("\n=== MESAJ GEÇMİŞİ ===\n");
        try (BufferedReader br = new BufferedReader(new FileReader(historyFile))) {
            String line;
            while ((line = br.readLine()) != null) {
                sb.append(line).append("\n");
            }
        } catch (IOException e) {
            return "HATA: Geçmiş dosyası okunamadı: " + e.getMessage();
        }
        sb.append("======================\n");
        return sb.toString();
    }

    private void appendToFile(String line) {
        try (FileWriter fw = new FileWriter(historyFilePath, true);
             BufferedWriter bw = new BufferedWriter(fw)) {
            bw.write(line);
        } catch (IOException e) {
            System.err.println("UYARI: Mesaj geçmişi kaydedilemedi: " + e.getMessage());
        }
    }
}
