package com.template.dao;

import com.template.config.DatabaseConfig;
import com.template.model.InteractionLog;
import com.template.model.Pet;
import com.template.model.PetSpecies;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

public final class PetDAO {
    private static final String SELECT_PET = """
            SELECT p.*, s.name AS species_name, s.icon, s.rarity
            FROM pets p LEFT JOIN pet_species s ON s.id = p.species_id
            """;
    private final Connection connection;
    private final PetSpeciesDAO species;

    private PetDAO(Connection connection) {
        this.connection = connection;
        this.species = new PetSpeciesDAO(connection);
    }

    public PetSpeciesDAO species() { return species; }

    // Service 把一次操作需要的步驟交進來，這幾步就能共用同一條連線。
    @FunctionalInterface
    public interface Transaction<T> {
        T execute(PetDAO pets) throws SQLException;
    }

    /** 以餵食為例，更新飽食度和新增餵食紀錄得一起成功。中途出錯就把這次的修改全部還原。 */
    public static <T> T inTransaction(Transaction<T> work) {
        try (Connection connection = DatabaseConfig.getConnection()) {
            // 等另一個視窗操作完，下一次查詢就能讀到它剛存好的資料。
            connection.setTransactionIsolation(Connection.TRANSACTION_READ_COMMITTED);
            connection.setAutoCommit(false);
            try {
                T result = work.execute(new PetDAO(connection));
                connection.commit();
                return result;
            } catch (SQLException | RuntimeException e) {
                try {
                    connection.rollback();
                } catch (SQLException rollbackFailure) {
                    e.addSuppressed(rollbackFailure);
                }
                throw e;
            }
        } catch (SQLException e) {
            throw new DataAccessException("無法完成寵物資料庫操作。", e);
        }
    }

    /** 第一次領蛋，資料庫裡還沒有寵物可以鎖。我在這裡鎖飼主，兩個視窗同時領蛋時就得排隊。 */
    public boolean lockOwner(int ownerId) throws SQLException {
        try (PreparedStatement ps = connection.prepareStatement("SELECT id FROM users WHERE id = ? FOR UPDATE")) {
            ps.setInt(1, ownerId);
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next();
            }
        }
    }

    public Pet insertEgg(int ownerId, String name, LocalDateTime now) throws SQLException {
        String sql = """
                INSERT INTO pets (owner_id, name, last_interact_at, created_at, stage_started_at)
                VALUES (?, ?, ?, ?, ?)
                RETURNING *
                """;
        try (PreparedStatement ps = connection.prepareStatement(sql)) {
            ps.setInt(1, ownerId);
            ps.setString(2, name);
            ps.setObject(3, now);
            ps.setObject(4, now);
            ps.setObject(5, now);
            try (ResultSet rs = ps.executeQuery()) {
                if (!rs.next()) throw new SQLException("新增寵物時沒有取得識別碼。");
                return mapPet(rs);
            }
        }
    }

    public Pet findLatest(int ownerId, boolean includeRunaway) throws SQLException {
        String sql = SELECT_PET + "WHERE p.owner_id = ? "
                + (includeRunaway ? "" : "AND p.stage <> 'RUNAWAY' ")
                + "ORDER BY (p.stage = 'RUNAWAY'), p.id DESC LIMIT 1";
        try (PreparedStatement ps = connection.prepareStatement(sql)) {
            ps.setInt(1, ownerId);
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next() ? mapPet(rs) : null;
            }
        }
    }

    public Pet lockPet(int ownerId, int petId) throws SQLException {
        String lock = "SELECT id FROM pets WHERE owner_id = ? AND id = ? FOR UPDATE";
        try (PreparedStatement ps = connection.prepareStatement(lock)) {
            ps.setInt(1, ownerId);
            ps.setInt(2, petId);
            try (ResultSet rs = ps.executeQuery()) {
                if (!rs.next()) return null;
            }
        }
        // 分兩次查是有原因的。等鎖的這段時間，另一個視窗可能已經把蛋孵出來了，拿到鎖後再查一次才知道是哪個物種。
        try (PreparedStatement ps = connection.prepareStatement(SELECT_PET + "WHERE p.id = ?")) {
            ps.setInt(1, petId);
            try (ResultSet rs = ps.executeQuery()) {
                if (!rs.next()) throw new SQLException("無法讀取已鎖定的寵物。");
                return mapPet(rs);
            }
        }
    }

    public void save(Pet pet) throws SQLException {
        String sql = """
                UPDATE pets SET name = ?, species_id = ?, stage = ?, hunger = ?, mood = ?, last_interact_at = ?,
                                stage_started_at = ?
                WHERE id = ? AND owner_id = ?
                """;
        try (PreparedStatement ps = connection.prepareStatement(sql)) {
            ps.setString(1, pet.getName());
            ps.setObject(2, pet.getSpecies() == null ? null : pet.getSpecies().getId(), java.sql.Types.INTEGER);
            ps.setString(3, pet.getStage());
            ps.setInt(4, pet.getHunger());
            ps.setInt(5, pet.getMood());
            ps.setObject(6, pet.getLastInteractAt());
            ps.setObject(7, pet.getStageStartedAt());
            ps.setInt(8, pet.getId());
            ps.setInt(9, pet.getOwnerId());
            if (ps.executeUpdate() != 1) throw new SQLException("更新寵物失敗。");
        }
    }

    public void delete(Pet pet) throws SQLException {
        try (PreparedStatement ps = connection.prepareStatement("DELETE FROM pets WHERE id = ? AND owner_id = ?")) {
            ps.setInt(1, pet.getId());
            ps.setInt(2, pet.getOwnerId());
            if (ps.executeUpdate() != 1) throw new SQLException("刪除寵物失敗。");
        }
    }

    public void log(int petId, String action, String note, LocalDateTime now) throws SQLException {
        String sql = "INSERT INTO interaction_logs (pet_id, action, note, created_at) VALUES (?, ?, ?, ?)";
        try (PreparedStatement ps = connection.prepareStatement(sql)) {
            ps.setInt(1, petId);
            ps.setString(2, action);
            ps.setString(3, note);
            ps.setObject(4, now);
            ps.executeUpdate();
        }
    }

    public List<InteractionLog> recentHistory(int petId) throws SQLException {
        String sql = """
                SELECT action, note, created_at FROM interaction_logs WHERE pet_id = ?
                ORDER BY created_at DESC NULLS LAST, id DESC LIMIT 10
                """;
        List<InteractionLog> entries = new ArrayList<>();
        try (PreparedStatement ps = connection.prepareStatement(sql)) {
            ps.setInt(1, petId);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    entries.add(new InteractionLog(rs.getString("action"), rs.getString("note"),
                            rs.getObject("created_at", LocalDateTime.class)));
                }
            }
        }
        return entries;
    }

    private static Pet mapPet(ResultSet rs) throws SQLException {
        Integer speciesId = rs.getObject("species_id", Integer.class);
        PetSpecies species = speciesId == null ? null : new PetSpecies(speciesId, rs.getString("species_name"),
                rs.getString("icon"), rs.getString("rarity"));
        return new Pet(rs.getInt("id"), rs.getInt("owner_id"), species, rs.getString("name"),
                rs.getString("stage"), rs.getInt("hunger"), rs.getInt("mood"),
                rs.getObject("last_interact_at", LocalDateTime.class), rs.getObject("created_at", LocalDateTime.class),
                rs.getObject("stage_started_at", LocalDateTime.class));
    }
}
