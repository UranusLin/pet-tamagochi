package com.template.model;

import java.time.Duration;
import java.time.LocalDateTime;
import java.util.Random;

/** 一隻寵物的狀態。只有領域操作可以改變數值和階段。 */
public final class Pet {
    private enum Stage { EGG, BABY, CHILD, ADULT, RUNAWAY }

    private static final int MAX_OFFLINE_HOURS = 7 * 24;
    private final int id;
    private final int ownerId;
    private final LocalDateTime createdAt;
    private PetSpecies species;
    private String name;
    private Stage stage;
    private int hunger;
    private int mood;
    private LocalDateTime lastInteractAt;

    public Pet(int id, int ownerId, PetSpecies species, String name, String stage,
               int hunger, int mood, LocalDateTime lastInteractAt, LocalDateTime createdAt) {
        this.id = id;
        this.ownerId = ownerId;
        this.species = species;
        this.name = name;
        this.stage = Stage.valueOf(stage);
        this.hunger = hunger;
        this.mood = mood;
        this.lastInteractAt = lastInteractAt;
        this.createdAt = createdAt;
    }

    public static String validateName(String rawName) {
        String name = rawName == null ? "" : rawName.strip();
        if (name.isBlank() || name.codePointCount(0, name.length()) > 50
                || name.codePoints().anyMatch(Character::isISOControl)) {
            throw new IllegalArgumentException("寵物名字須為 1～50 個可顯示的字元。");
        }
        return name;
    }

    public void rename(String rawName) {
        requirePresent();
        name = validateName(rawName);
    }

    /** 舊名字若為空白或含控制字元，以識別碼顯示，讓玩家也能重打它來確認刪除。 */
    public String displayName() {
        if (name.isBlank() || name.codePoints().anyMatch(Character::isISOControl)) return "#" + id;
        return name;
    }

    public void hatch(PetSpecies chosen, LocalDateTime now) {
        if (!isEgg()) throw new IllegalStateException("只有蛋可以孵化。");
        if (chosen == null) throw new IllegalArgumentException("孵化需要一個物種。");
        species = chosen;
        stage = Stage.BABY;
        lastInteractAt = now;
    }

    public void feed(LocalDateTime now) {
        requireHatched();
        hunger = clamp(hunger + 20);
        finishCare(now);
    }

    public void bathe(LocalDateTime now) {
        requireHatched();
        mood = clamp(mood + 10);
        finishCare(now);
    }

    public void play(LocalDateTime now) {
        requireHatched();
        mood = clamp(mood + 15);
        finishCare(now);
    }

    /** 一次照顧最多成長一階，孵化本身不觸發成長。 */
    private void finishCare(LocalDateTime now) {
        lastInteractAt = now;
        if (stage == Stage.BABY && hunger >= 90 && mood >= 90) {
            stage = Stage.CHILD;
        } else if (stage == Stage.CHILD && hunger == 100 && mood == 100) {
            stage = Stage.ADULT;
        }
    }

    /**
     * 每滿一小時抽一次事件。長期離線最多模擬前七天，餘下的完整小時一併結算；
     * 不足一小時的部分留到下次。兩項數值歸零時，離家是不可逆的。
     */
    public String applyOfflineDecay(LocalDateTime now, Random random) {
        long hours = Duration.between(lastInteractAt, now).toHours();
        if (isEgg() || isRunaway() || hours < 1) return "";

        int foodEvents = 0;
        int lonelyEvents = 0;
        int simulated = 0;
        while (simulated < Math.min(hours, MAX_OFFLINE_HOURS) && !isRunaway()) {
            int roll = random.nextInt(100);
            if (roll < 10) {
                hunger = clamp(hunger + 2 + random.nextInt(4));
                foodEvents++;
            } else if (roll < 25) {
                mood = clamp(mood - 5 - random.nextInt(5));
                lonelyEvents++;
            } else {
                hunger = clamp(hunger - 5);
                mood = clamp(mood - 3);
            }
            simulated++;
            if (hunger == 0 && mood == 0) stage = Stage.RUNAWAY;
        }
        lastInteractAt = lastInteractAt.plusHours(hours);
        String message = String.format("離線 %d 小時，模擬 %d 小時。找到食物 %d 次，感到不安 %d 次。",
                hours, simulated, foodEvents, lonelyEvents);
        return isRunaway() ? message + displayName() + " 已離家出走。" : message;
    }

    private void requirePresent() {
        if (isRunaway()) throw new IllegalStateException("寵物已離家出走。");
    }

    private void requireHatched() {
        requirePresent();
        if (isEgg()) throw new IllegalStateException("請先餵食，讓蛋孵化。");
    }

    private static int clamp(int value) {
        return Math.max(0, Math.min(100, value));
    }

    public boolean isEgg() { return stage == Stage.EGG; }
    public boolean isRunaway() { return stage == Stage.RUNAWAY; }
    public int getId() { return id; }
    public int getOwnerId() { return ownerId; }
    public PetSpecies getSpecies() { return species; }
    public String getName() { return name; }
    public String getStage() { return stage.name(); }
    public int getHunger() { return hunger; }
    public int getMood() { return mood; }
    public LocalDateTime getLastInteractAt() { return lastInteractAt; }
    public LocalDateTime getCreatedAt() { return createdAt; }
}
