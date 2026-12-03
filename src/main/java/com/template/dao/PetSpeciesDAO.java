package com.template.dao;

import com.template.model.PetSpecies;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.List;

/** 使用本次寵物交易的連線讀取孵化池。 */
public final class PetSpeciesDAO {
    private final Connection connection;

    PetSpeciesDAO(Connection connection) {
        this.connection = connection;
    }

    public List<PetSpecies> findByRarity(String rarity) throws SQLException {
        String sql = "SELECT id, name, icon, rarity FROM pet_species WHERE rarity = ? ORDER BY id";
        List<PetSpecies> pool = new ArrayList<>();
        try (PreparedStatement ps = connection.prepareStatement(sql)) {
            ps.setString(1, rarity);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    pool.add(new PetSpecies(rs.getInt("id"), rs.getString("name"),
                            rs.getString("icon"), rs.getString("rarity")));
                }
            }
        }
        return pool;
    }
}
