package com.template.service;

import com.template.dao.UserDAO;
import com.template.dao.UserDAO.Credentials;
import com.template.model.User;

/** 負責帳號驗證、密碼比對，以及舊帳號的密碼雜湊升級。 */
public class AccountService {
    private final UserDAO userDAO = new UserDAO();

    /** 帳號已存在時回傳 false。 */
    public boolean register(String username, String password) {
        String name = username.trim();
        if (!isValidUsername(name)) {
            throw new IllegalArgumentException("帳號必須為 3～30 個有效字元。");
        }
        if (password.codePointCount(0, password.length()) < 4) {
            throw new IllegalArgumentException("密碼至少要有 4 個字元。");
        }
        return userDAO.register(name, PasswordHash.create(password));
    }

    /** 帳號或密碼不符時回傳 null。 */
    public User login(String username, String password) {
        String name = username.trim();
        if (name.isEmpty() || name.indexOf('\0') >= 0) {
            return null;
        }

        Credentials credentials = userDAO.findCredentials(name);
        if (credentials == null) {
            return null;
        }

        String storedHash = credentials.passwordHash();
        if (!PasswordHash.isLegacy(storedHash)) {
            return PasswordHash.matches(password, storedHash) ? credentials.user() : null;
        }

        // 舊版選單會去掉密碼前後的空白。升級舊帳號時也要照當時的方式比對，原本的密碼才登得進來。
        String legacyPassword = password.trim();
        if (!PasswordHash.matchesLegacy(legacyPassword, storedHash)) {
            return null;
        }
        String newHash = PasswordHash.create(legacyPassword);
        if (userDAO.updatePasswordHash(credentials.user().getId(), storedHash, newHash)) {
            return credentials.user();
        }

        // 如果另一個視窗先換好了雜湊，就再讀一次，用資料庫裡的新值驗證。
        Credentials updated = userDAO.findCredentials(name);
        if (updated != null && updated.user().getId() == credentials.user().getId()
                && PasswordHash.matches(legacyPassword, updated.passwordHash())) {
            return updated.user();
        }
        return null;
    }

    private boolean isValidUsername(String username) {
        int length = username.codePointCount(0, username.length());
        return length >= 3 && length <= 30 && username.indexOf('\0') < 0
                && username.codePoints().anyMatch(character ->
                        !Character.isWhitespace(character) && !Character.isSpaceChar(character));
    }
}
