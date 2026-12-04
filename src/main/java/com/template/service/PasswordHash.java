package com.template.service;

import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.security.MessageDigest;
import java.security.SecureRandom;
import java.util.Base64;
import java.util.regex.Pattern;
import javax.crypto.SecretKeyFactory;
import javax.crypto.spec.PBEKeySpec;

/** 密碼欄位依序儲存演算法、迭代次數、隨機鹽值與衍生金鑰。 */
final class PasswordHash {
    private static final String FORMAT = "pbkdf2-sha256";
    private static final int ITERATIONS = 600_000;
    private static final int SALT_BYTES = 16;
    private static final int KEY_BYTES = 32;
    private static final SecureRandom RANDOM = new SecureRandom();
    private static final Pattern LEGACY_FORMAT = Pattern.compile("[0-9a-f]{1,8}");

    private PasswordHash() {}

    static String create(String password) {
        // 每次註冊都抽一份新的鹽值。兩個人就算取了同一組密碼，存進資料庫的結果也會不同。
        byte[] salt = new byte[SALT_BYTES];
        RANDOM.nextBytes(salt);
        byte[] key = derive(password, salt);
        Base64.Encoder encoder = Base64.getUrlEncoder().withoutPadding();
        return FORMAT + "$" + ITERATIONS + "$" + encoder.encodeToString(salt)
                + "$" + encoder.encodeToString(key);
    }

    static boolean matches(String password, String storedHash) {
        String[] fields = storedHash.split("\\$", -1);
        if (fields.length != 4 || !FORMAT.equals(fields[0])
                || !Integer.toString(ITERATIONS).equals(fields[1])) {
            return false;
        }

        try {
            Base64.Decoder decoder = Base64.getUrlDecoder();
            byte[] salt = decoder.decode(fields[2]);
            byte[] expectedKey = decoder.decode(fields[3]);
            return salt.length == SALT_BYTES && expectedKey.length == KEY_BYTES
                    && MessageDigest.isEqual(expectedKey, derive(password, salt));
        } catch (IllegalArgumentException e) {
            return false;
        }
    }

    static boolean isLegacy(String storedHash) {
        return LEGACY_FORMAT.matcher(storedHash).matches();
    }

    static boolean matchesLegacy(String password, String storedHash) {
        String legacyHash = Integer.toHexString(password.hashCode());
        return MessageDigest.isEqual(storedHash.getBytes(StandardCharsets.US_ASCII),
                legacyHash.getBytes(StandardCharsets.US_ASCII));
    }

    private static byte[] derive(String password, byte[] salt) {
        PBEKeySpec spec = new PBEKeySpec(password.toCharArray(), salt, ITERATIONS, KEY_BYTES * 8);
        try {
            return SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256").generateSecret(spec).getEncoded();
        } catch (GeneralSecurityException e) {
            throw new IllegalStateException("無法處理密碼，請確認使用 Java 17 或更新版本。", e);
        } finally {
            spec.clearPassword();
        }
    }
}
