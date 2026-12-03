package com.template.integration;

import java.nio.file.Files;
import java.nio.file.Path;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.ResultSet;
import java.sql.Statement;
import java.util.UUID;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;

import static org.junit.jupiter.api.Assertions.assertEquals;

abstract class PostgresFixture {
    private String baseUrl;
    private String schema;
    private String previousUrl;
    protected String testUrl;

    @BeforeEach
    void createSchema() throws Exception {
        baseUrl = System.getenv("PET_DB_URL");
        if (baseUrl == null || baseUrl.isBlank()) {
            throw new IllegalStateException("Set PET_DB_URL, PET_DB_USER and PET_DB_PASSWORD for PostgreSQL integration tests.");
        }
        previousUrl = System.getProperty("pet.db.url");
        // This identifier is entirely test-generated, and only this schema is removed.
        String newSchema = "pet_it_" + UUID.randomUUID().toString().replace("-", "");
        try (Connection db = connect(baseUrl); Statement sql = db.createStatement()) {
            sql.execute("CREATE SCHEMA " + newSchema);
        }
        schema = newSchema;
        testUrl = baseUrl + (baseUrl.contains("?") ? "&" : "?") + "currentSchema=" + schema;
        assertEquals(schema, scalar("SELECT current_schema()"));
        System.setProperty("pet.db.url", testUrl);
        initialize();
    }

    @AfterEach
    void removeSchema() throws Exception {
        if (schema == null) return;
        if (previousUrl == null) System.clearProperty("pet.db.url");
        else System.setProperty("pet.db.url", previousUrl);
        try (Connection db = connect(baseUrl); Statement sql = db.createStatement()) {
            sql.execute("DROP SCHEMA " + schema + " CASCADE");
        }
    }

    protected void initialize() throws Exception {
        execute(Files.readString(Path.of("sql", "schema.sql")));
        execute(Files.readString(Path.of("sql", "init.sql")));
    }

    protected void execute(String query) throws Exception {
        try (Connection db = connect(testUrl); Statement sql = db.createStatement()) {
            sql.execute(query);
        }
    }

    protected Connection openTestConnection() throws Exception {
        return connect(testUrl);
    }

    protected String scalar(String query) throws Exception {
        try (Connection db = connect(testUrl); Statement sql = db.createStatement();
             ResultSet rows = sql.executeQuery(query)) {
            if (!rows.next()) throw new AssertionError("Expected a row for: " + query);
            return rows.getString(1);
        }
    }

    private Connection connect(String url) throws Exception {
        return DriverManager.getConnection(url, System.getenv("PET_DB_USER"), System.getenv("PET_DB_PASSWORD"));
    }
}
