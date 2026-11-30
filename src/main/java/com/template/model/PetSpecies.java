package com.template.model;

/**
 * 寵物物種（孵化池）
 *
 * 📝 對應資料表：pet_species
 */
public class PetSpecies {
    private int id;
    private String name;
    private String icon;
    private String rarity;   // COMMON / RARE / LEGENDARY

    public PetSpecies(int id, String name, String icon, String rarity) {
        this.id = id;
        this.name = name;
        this.icon = icon;
        this.rarity = rarity;
    }

    @Override
    public String toString() {
        return icon + " " + name;
    }

    public int getId() { return id; }
    public String getName() { return name; }
    public String getIcon() { return icon; }
    public String getRarity() { return rarity; }
}
