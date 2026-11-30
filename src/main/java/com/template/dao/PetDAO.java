package com.template.dao;

import com.template.config.DatabaseConfig;
import com.template.model.Pet;
import java.sql.*;

/**
 * 寵物 DAO
 */
public class PetDAO {

    /** 建蛋，回傳新 ID */
    public int insert(Pet pet) {
        String sql = "INSERT INTO pets (owner_id, name) VALUES (?, ?) RETURNING id";
        try (Connection conn = DatabaseConfig.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setInt(1, pet.getOwnerId());
            ps.setString(2, pet.getName());
            ResultSet rs = ps.executeQuery();
            if (rs.next()) {
                int id = rs.getInt("id");
                pet.setId(id);
                return id;
            }
        } catch (SQLException e) {
            System.err.println("❌ 建蛋失敗: " + e.getMessage());
        }
        return -1;
    }

    /** 查詢某使用者目前養的寵物（排除離家出走的） */
    public Pet findActiveByOwner(int ownerId) {
        String sql = "SELECT * FROM pets WHERE owner_id = ? AND stage != 'RUNAWAY' ORDER BY id DESC LIMIT 1";
        try (Connection conn = DatabaseConfig.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setInt(1, ownerId);
            ResultSet rs = ps.executeQuery();
            if (rs.next()) return mapRow(rs);
        } catch (SQLException e) {
            System.err.println("❌ 查詢寵物失敗: " + e.getMessage());
        }
        return null;
    }

    /** 孵化：指定物種、狀態轉成 BABY */
    public boolean hatch(int petId, int speciesId) {
        String sql = "UPDATE pets SET species_id = ?, stage = 'BABY' WHERE id = ?";
        try (Connection conn = DatabaseConfig.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setInt(1, speciesId);
            ps.setInt(2, petId);
            return ps.executeUpdate() > 0;
        } catch (SQLException e) {
            System.err.println("❌ 孵化失敗: " + e.getMessage());
        }
        return false;
    }

    /** 衰減/互動後，回寫 hunger / mood / stage / last_interact_at */
    public boolean updateStats(Pet pet) {
        String sql = """
            UPDATE pets SET hunger = ?, mood = ?, stage = ?, last_interact_at = ?
            WHERE id = ?
            """;
        try (Connection conn = DatabaseConfig.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setInt(1, pet.getHunger());
            ps.setInt(2, pet.getMood());
            ps.setString(3, pet.getStage());
            ps.setTimestamp(4, Timestamp.valueOf(pet.getLastInteractAt()));
            ps.setInt(5, pet.getId());
            return ps.executeUpdate() > 0;
        } catch (SQLException e) {
            System.err.println("❌ 更新寵物狀態失敗: " + e.getMessage());
        }
        return false;
    }

    /** 新增一筆互動紀錄 */
    public void log(int petId, String action, String note) {
        String sql = "INSERT INTO interaction_logs (pet_id, action, note) VALUES (?, ?, ?)";
        try (Connection conn = DatabaseConfig.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setInt(1, petId);
            ps.setString(2, action);
            ps.setString(3, note);
            ps.executeUpdate();
        } catch (SQLException e) {
            System.err.println("❌ 寫入紀錄失敗: " + e.getMessage());
        }
    }

    private Pet mapRow(ResultSet rs) throws SQLException {
        int rawSpeciesId = rs.getInt("species_id");
        Integer speciesId = rs.wasNull() ? null : rawSpeciesId;
        return new Pet(
            rs.getInt("id"),
            rs.getInt("owner_id"),
            speciesId,
            rs.getString("name"),
            rs.getString("stage"),
            rs.getInt("hunger"),
            rs.getInt("mood"),
            rs.getTimestamp("last_interact_at").toLocalDateTime(),
            rs.getTimestamp("created_at").toLocalDateTime()
        );
    }
}
