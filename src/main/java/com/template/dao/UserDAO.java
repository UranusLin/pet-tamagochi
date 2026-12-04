package com.template.dao;

import com.template.config.DatabaseConfig;
import com.template.model.User;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;

/** 只讀寫使用者資料，密碼驗證由 AccountService 負責。 */
public class UserDAO {

    public record Credentials(User user, String passwordHash) {}

    /** 同一個帳號同時註冊時，只有第一筆 INSERT 會成功。 */
    public boolean register(String username, String passwordHash) {
        String sql = """
                INSERT INTO users (username, password_hash, role) VALUES (?, ?, 'USER')
                ON CONFLICT (username) DO NOTHING
                """;

        try (Connection connection = DatabaseConfig.getConnection();
             PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setString(1, username);
            statement.setString(2, passwordHash);
            return statement.executeUpdate() == 1;
        } catch (SQLException e) {
            throw new DataAccessException("無法註冊帳號", e);
        }
    }

    public Credentials findCredentials(String username) {
        String sql = "SELECT id, username, role, password_hash FROM users WHERE username = ?";

        try (Connection connection = DatabaseConfig.getConnection();
             PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setString(1, username);
            try (ResultSet result = statement.executeQuery()) {
                if (result.next()) {
                    return new Credentials(readUser(result), result.getString("password_hash"));
                }
                return null;
            }
        } catch (SQLException e) {
            throw new DataAccessException("無法查詢登入資料", e);
        }
    }

    /** 兩個視窗可能同時登入。把舊雜湊也放進 WHERE，第二個視窗就不會蓋掉第一個剛存好的結果。 */
    public boolean updatePasswordHash(int userId, String oldHash, String newHash) {
        String sql = "UPDATE users SET password_hash = ? WHERE id = ? AND password_hash = ?";

        try (Connection connection = DatabaseConfig.getConnection();
             PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setString(1, newHash);
            statement.setInt(2, userId);
            statement.setString(3, oldHash);
            return statement.executeUpdate() == 1;
        } catch (SQLException e) {
            throw new DataAccessException("無法更新密碼雜湊", e);
        }
    }

    public User findById(int id) {
        String sql = "SELECT id, username, role FROM users WHERE id = ?";

        try (Connection connection = DatabaseConfig.getConnection();
             PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setInt(1, id);
            try (ResultSet result = statement.executeQuery()) {
                return result.next() ? readUser(result) : null;
            }
        } catch (SQLException e) {
            throw new DataAccessException("無法查詢使用者", e);
        }
    }

    private User readUser(ResultSet result) throws SQLException {
        return new User(result.getInt("id"), result.getString("username"), result.getString("role"));
    }
}
