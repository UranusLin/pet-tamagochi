package com.template.model;

import java.time.Duration;
import java.time.LocalDateTime;
import java.util.Random;

/** 餵食、洗澡和陪玩都從這裡改數值。這樣選單就算換了，寵物還是照同一套規則長大。 */
public final class Pet {
    public enum Stage { EGG, BABY, CHILD, ADULT, RUNAWAY }

    public record GrowthGoal(Stage nextStage, int requiredHours, int requiredStat, long remainingMinutes) {}

    private static final int MAX_OFFLINE_HOURS = 7 * 24;
    private final int id;
    private final int ownerId;
    private final LocalDateTime createdAt;
    // 剛領到蛋時還不知道會孵出什麼，這時 species 是 null。
    private PetSpecies species;
    private String name;
    private Stage stage;
    private int hunger;
    private int mood;
    private LocalDateTime lastInteractAt;
    private LocalDateTime stageStartedAt;

    public Pet(int id, int ownerId, PetSpecies species, String name, String stage,
               int hunger, int mood, LocalDateTime lastInteractAt, LocalDateTime createdAt,
               LocalDateTime stageStartedAt) {
        this.id = id;
        this.ownerId = ownerId;
        this.species = species;
        this.name = name;
        this.stage = Stage.valueOf(stage);
        this.hunger = hunger;
        this.mood = mood;
        this.lastInteractAt = lastInteractAt;
        this.createdAt = createdAt;
        this.stageStartedAt = stageStartedAt;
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

    /** 舊版可以把名字留白。遇到這種名字或打不出來的控制字元，畫面改用編號，玩家才有辦法確認刪除。 */
    public String displayName() {
        if (name.isBlank() || name.codePoints().anyMatch(Character::isISOControl)) return "#" + id;
        return name;
    }

    public void hatch(PetSpecies chosen, LocalDateTime now) {
        if (!isEgg()) throw new IllegalStateException("只有蛋可以孵化。");
        if (chosen == null) throw new IllegalArgumentException("孵化需要一個物種。");
        species = chosen;
        enterStage(Stage.BABY, now);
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

    /** 從進入這個階段開始計時。餵食或陪玩會更新互動時間，階段起點則保留到下次升階。 */
    public GrowthGoal growthGoal(LocalDateTime now) {
        return switch (stage) {
            case BABY -> goalFor(Stage.CHILD, 24, 90, now);
            case CHILD -> goalFor(Stage.ADULT, 48, 100, now);
            default -> null;
        };
    }

    private GrowthGoal goalFor(Stage nextStage, int hours, int stat, LocalDateTime now) {
        Duration remaining = Duration.between(now, stageStartedAt.plusHours(hours));
        // 還差幾秒也顯示 1 分鐘，等到真的滿時數才顯示 0。
        long minutes = Math.max(0, remaining.toMinutes());
        if (remaining.compareTo(Duration.ofMinutes(minutes)) > 0) minutes++;
        return new GrowthGoal(nextStage, hours, stat, minutes);
    }

    /** 照顧後再看時間和數值。升階時重新計時，一次只會長大一階。 */
    private void finishCare(LocalDateTime now) {
        lastInteractAt = now;
        GrowthGoal goal = growthGoal(now);
        if (goal != null && goal.remainingMinutes() == 0
                && hunger >= goal.requiredStat() && mood >= goal.requiredStat()) {
            enterStage(goal.nextStage(), now);
        }
    }

    private void enterStage(Stage nextStage, LocalDateTime startedAt) {
        stage = nextStage;
        stageStartedAt = startedAt;
    }

    /**
     * 離開幾小時，就抽幾次事件。有人整學期沒開程式時，只算前七天的事件，讓登入畫面能馬上出來。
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
            if (hunger == 0 && mood == 0) enterStage(Stage.RUNAWAY, lastInteractAt.plusHours(simulated));
        }
        // 假設 10:30 離開，12:10 回來，這次只算到 11:30。剩下的 40 分鐘留到下次結算。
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
    public LocalDateTime getStageStartedAt() { return stageStartedAt; }
}
