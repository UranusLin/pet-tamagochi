package com.template.config;

import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.SQLException;

/** 每次呼叫都會開一條新連線。呼叫的地方用 try-with-resources，離開區塊就會關閉連線。 */
public final class DatabaseConfig {
    private DatabaseConfig() {}

    public static Connection getConnection() throws SQLException {
        String defaultUrl = "jdbc:postgresql://localhost:1112/pet-tamagochi";
        // 平常從環境變數讀連線網址。整合測試會用 pet.db.url 指到自己建的 schema。
        String url = System.getProperty("pet.db.url", System.getenv().getOrDefault("PET_DB_URL", defaultUrl));
        String user = System.getenv().getOrDefault("PET_DB_USER", "postgres");
        return DriverManager.getConnection(url, user, System.getenv("PET_DB_PASSWORD"));
    }
}
