package com.template.service;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class PasswordHashTest {
    @Test
    void modernPasswordsPreserveWhitespaceAndUnicode() {
        String encoded = PasswordHash.create(" 綠豆🫘 ");
        assertTrue(PasswordHash.matches(" 綠豆🫘 ", encoded));
        assertFalse(PasswordHash.matches("綠豆🫘", encoded));
        assertFalse(PasswordHash.isLegacy(encoded));
    }

    @Test
    void malformedStoredCredentialsDoNotAuthenticate() {
        assertFalse(PasswordHash.matches("demo", "pbkdf2-sha256$600000$***$bad"));
        assertFalse(PasswordHash.matches("demo", ""));
        assertFalse(PasswordHash.isLegacy("unrecognized-format"));
    }
}
