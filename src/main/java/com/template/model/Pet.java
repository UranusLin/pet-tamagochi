package com.template.model;

import java.time.LocalDateTime;

/**
 * 寵物模型
 *
 * 📝 對應資料表：pets
 * 📝 species_id 在孵化前是 null（代表「蛋」的狀態）
 */
public class Pet {
    private int id;
    private int ownerId;
    private Integer speciesId;
    private String name;
    private String stage;      // EGG / BABY / CHILD / ADULT / RUNAWAY
    private int hunger;
    private int mood;
    private LocalDateTime lastInteractAt;
    private LocalDateTime createdAt;

    /** 建蛋用（還沒有 id） */
    public Pet(int ownerId, String name) {
        this.ownerId = ownerId;
        this.name = name;
        this.stage = "EGG";
        this.hunger = 80;
        this.mood = 80;
        this.lastInteractAt = LocalDateTime.now();
    }

    /** 從資料庫讀取用 */
    public Pet(int id, int ownerId, Integer speciesId, String name, String stage,
               int hunger, int mood, LocalDateTime lastInteractAt, LocalDateTime createdAt) {
        this.id = id;
        this.ownerId = ownerId;
        this.speciesId = speciesId;
        this.name = name;
        this.stage = stage;
        this.hunger = hunger;
        this.mood = mood;
        this.lastInteractAt = lastInteractAt;
        this.createdAt = createdAt;
    }

    // === 業務方法 ===

    public boolean isEgg() { return "EGG".equals(stage); }
    public boolean isRunaway() { return "RUNAWAY".equals(stage); }

    public String statusBar() {
        return String.format("🍖 飽食度 %d/100   😊 心情 %d/100   🏷️ 階段 %s", hunger, mood, stage);
    }

    // === Getters & Setters ===
    public int getId() { return id; }
    public void setId(int id) { this.id = id; }
    public int getOwnerId() { return ownerId; }
    public Integer getSpeciesId() { return speciesId; }
    public void setSpeciesId(Integer speciesId) { this.speciesId = speciesId; }
    public String getName() { return name; }
    public String getStage() { return stage; }
    public void setStage(String stage) { this.stage = stage; }
    public int getHunger() { return hunger; }
    public void setHunger(int hunger) { this.hunger = hunger; }
    public int getMood() { return mood; }
    public void setMood(int mood) { this.mood = mood; }
    public LocalDateTime getLastInteractAt() { return lastInteractAt; }
    public void setLastInteractAt(LocalDateTime t) { this.lastInteractAt = t; }
    public LocalDateTime getCreatedAt() { return createdAt; }

}
