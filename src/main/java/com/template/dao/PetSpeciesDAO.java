package com.template.dao;

import com.template.config.DatabaseConfig;
import com.template.model.PetSpecies;
import java.sql.*;
import java.util.ArrayList;
import java.util.List;

/**
 * 寵物物種 DAO
 */
public class PetSpeciesDAO {

    /** 依稀有度查詢所有物種（孵化用） */
    public List<PetSpecies> findByRarity(String rarity) {
        String sql = "SELECT * FROM pet_species WHERE rarity = ?";
        List<PetSpecies> list = new ArrayList<>();
        try (Connection conn = DatabaseConfig.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, rarity);
            ResultSet rs = ps.executeQuery();
            while (rs.next()) list.add(mapRow(rs));
        } catch (SQLException e) {
            System.err.println("❌ 查詢物種失敗: " + e.getMessage());
        }
        return list;
    }

    public PetSpecies findById(int id) {
        String sql = "SELECT * FROM pet_species WHERE id = ?";
        try (Connection conn = DatabaseConfig.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setInt(1, id);
            ResultSet rs = ps.executeQuery();
            if (rs.next()) return mapRow(rs);
        } catch (SQLException e) {
            System.err.println("❌ 查詢物種失敗: " + e.getMessage());
        }
        return null;
    }

    private PetSpecies mapRow(ResultSet rs) throws SQLException {
        return new PetSpecies(
            rs.getInt("id"),
            rs.getString("name"),
            rs.getString("icon"),
            rs.getString("rarity")
        );
    }
}
