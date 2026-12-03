package com.template.model;

/** 孵化時依稀有度選出的物種，讀取後不再修改。 */
public final class PetSpecies {
    private final int id;
    private final String name;
    private final String icon;
    private final String rarity;

    public PetSpecies(int id, String name, String icon, String rarity) {
        this.id = id;
        this.name = name;
        this.icon = icon;
        this.rarity = rarity;
    }

    @Override
    public String toString() {
        return icon == null || icon.isBlank() ? name : icon + " " + name;
    }

    public int getId() { return id; }
    public String getName() { return name; }
    public String getIcon() { return icon; }
    public String getRarity() { return rarity; }
}
