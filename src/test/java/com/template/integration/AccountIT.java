package com.template.integration;

import com.template.service.AccountService;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class AccountIT extends PostgresFixture {
    private final AccountService accounts = new AccountService();

    @Test
    void registrationValidatesCredentialsAndSaltsEachPassword() throws Exception {
        assertThrows(IllegalArgumentException.class, () -> accounts.register("ab", "hello"));
        assertThrows(IllegalArgumentException.class, () -> accounts.register("valid", "123"));
        assertTrue(accounts.register("first", " secret "));
        assertFalse(accounts.register("first", "second"));
        assertTrue(accounts.register("second", " secret "));
        assertNotNull(accounts.login("first", " secret "));
        assertNull(accounts.login("first", "secret"));
        assertNull(accounts.login("unknown", " secret "));
        assertNull(accounts.login("first", "second"));
        String first = hash("first");
        assertTrue(first.startsWith("pbkdf2-sha256$"));
        assertNotEquals(first, hash("second"));
    }

    @Test
    void successfulLegacyLoginUpgradesTheHashAndRerunningSeedsPreservesIt() throws Exception {
        assertEquals("0", scalar("SELECT count(*) FROM users"));
        execute("INSERT INTO users (username, password_hash, role) VALUES ('demo', '2efde3', 'USER')");
        assertNull(accounts.login("demo", "wrong"));
        assertEquals("2efde3", hash("demo"));
        assertEquals("demo", accounts.login("demo", "demo").getUsername());
        String modern = hash("demo");
        assertTrue(modern.startsWith("pbkdf2-sha256$"));
        String species = scalar("SELECT string_agg(id || ':' || name, ',' ORDER BY id) FROM pet_species");
        initialize();
        assertEquals(modern, hash("demo"));
        assertEquals("1", scalar("SELECT count(*) FROM users"));
        assertEquals("4", scalar("SELECT count(*) FROM pet_species"));
        assertEquals(species, scalar("SELECT string_agg(id || ':' || name, ',' ORDER BY id) FROM pet_species"));
        assertNotNull(accounts.login("demo", "demo"));
    }

    private String hash(String username) throws Exception {
        // All call sites supply fixed fixture names.
        return scalar("SELECT password_hash FROM users WHERE username = '" + username + "'");
    }
}
