package com.template.config;

import java.net.URI;
import java.nio.file.Files;
import java.nio.file.Path;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.SQLException;

/** 每次呼叫都會開一條新連線。呼叫的地方用 try-with-resources，離開區塊就會關閉連線。 */
public final class DatabaseConfig {
    private DatabaseConfig() {}

    static {
        // 在 IntelliJ 按 ▶ 會直接進 main。讓 JDBC 從專案目錄找密碼檔，終端機也走同一條路。
        Path passwordFile = Path.of(".pgpass");
        String property = "org.postgresql.pgpassfile";
        if (System.getenv().getOrDefault("PGPASSFILE", "").isBlank()
                && System.getProperty(property, "").isBlank() && Files.isRegularFile(passwordFile)) {
            System.setProperty(property, passwordFile.toAbsolutePath().toString());
        }
    }

    private static String connectionUrl() {
        String defaultUrl = "jdbc:postgresql://localhost:1112/pet-tamagochi";
        // 平常從環境變數讀連線網址。整合測試會用 pet.db.url 指到自己建的 schema。
        return System.getProperty("pet.db.url", System.getenv().getOrDefault("PET_DB_URL", defaultUrl));
    }

    public static Connection getConnection() throws SQLException {
        String user = System.getenv().getOrDefault("PET_DB_USER", "postgres");
        return DriverManager.getConnection(connectionUrl(), user, System.getenv("PET_DB_PASSWORD"));
    }

    /** 連線網址有時會帶密碼，畫面只顯示主機和埠號。 */
    public static String connectionTarget() {
        String url = connectionUrl();
        if (url.startsWith("jdbc:postgresql://")) {
            try {
                URI uri = URI.create(url.substring("jdbc:".length()));
                if (uri.getHost() != null) {
                    return uri.getHost() + ":" + (uri.getPort() < 0 ? 5432 : uri.getPort());
                }
            } catch (IllegalArgumentException ignored) {
                // 網址格式不完整時，交給下面的提示，不把原文印出來。
            }
        }
        return "自訂 JDBC 網址";
    }
}
