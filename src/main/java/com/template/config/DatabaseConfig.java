package com.template.config;

import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.SQLException;

/** 每次呼叫建立一條連線，呼叫端用 try-with-resources 決定它的生命週期。 */
public final class DatabaseConfig {
    private DatabaseConfig() {}

    public static Connection getConnection() throws SQLException {
        String defaultUrl = "jdbc:postgresql://localhost:1112/pet-tamagochi";
        String url = System.getProperty("pet.db.url", System.getenv().getOrDefault("PET_DB_URL", defaultUrl));
        String user = System.getenv().getOrDefault("PET_DB_USER", "postgres");
        return DriverManager.getConnection(url, user, System.getenv("PET_DB_PASSWORD"));
    }
}
