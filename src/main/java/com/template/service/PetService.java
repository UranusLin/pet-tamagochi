package com.template.service;

import com.template.dao.PetDAO;
import com.template.dao.PetSpeciesDAO;
import com.template.model.Pet;
import com.template.model.PetSpecies;
import java.time.Duration;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Random;

/**
 * 寵物業務邏輯
 *
 * 📝 核心教學重點：
 *    - 時間差計算（Duration.between）
 *    - 帶隨機性的狀態衰減
 *    - 加權隨機孵化
 */
public class PetService {

    private final PetDAO petDAO = new PetDAO();
    private final PetSpeciesDAO speciesDAO = new PetSpeciesDAO();
    private final Random random = new Random();

    /** 幫使用者建一顆新蛋 */
    public Pet createEgg(int ownerId, String name) {
        Pet pet = new Pet(ownerId, name);
        int id = petDAO.insert(pet);
        return id > 0 ? pet : null;
    }

    public Pet getActivePet(int ownerId) {
        return petDAO.findActiveByOwner(ownerId);
    }

    /**
     * 計算離線期間的狀態變化，並回寫資料庫
     * @return 給使用者看的事件訊息（可能為空）
     */
    public List<String> applyOfflineDecay(Pet pet) {
        List<String> messages = new ArrayList<>();
        LocalDateTime now = LocalDateTime.now();
        long elapsedHours = Duration.between(pet.getLastInteractAt(), now).toHours();

        if (elapsedHours <= 0) {
            return messages; // 剛剛才互動過，不用算
        }

        int hunger = pet.getHunger();
        int mood = pet.getMood();

        for (int i = 0; i < elapsedHours; i++) {
            int roll = random.nextInt(100);
            if (roll < 10) {
                hunger += 2 + random.nextInt(4);
                messages.add("🍀 寵物自己找到食物吃了一點！");
            } else if (roll < 25) {
                mood -= 5 + random.nextInt(5);
                messages.add("😿 寵物因為太久沒互動而感到不安...");
            } else {
                hunger -= 5;
                mood -= 3;
            }
        }

        hunger = clamp(hunger);
        mood = clamp(mood);

        pet.setHunger(hunger);
        pet.setMood(mood);
        pet.setLastInteractAt(now);

        if (!pet.isEgg() && hunger == 0 && mood == 0) {
            pet.setStage("RUNAWAY");
            messages.add("💔 " + pet.getName() + " 受不了長期沒人理，離家出走了...");
        }

        petDAO.updateStats(pet);
        petDAO.log(pet.getId(), "SYSTEM_DECAY", elapsedHours + " 小時未互動");
        return messages;
    }

    /**
     * 餵食；如果寵物還是蛋，第一次餵食會觸發孵化
     * @return 孵化出的物種（沒孵化就回傳 null）
     */
    public PetSpecies feed(Pet pet) {
        if (pet.isEgg()) {
            return hatch(pet);
        }
        pet.setHunger(clamp(pet.getHunger() + 20));
        pet.setLastInteractAt(LocalDateTime.now());
        petDAO.updateStats(pet);
        petDAO.log(pet.getId(), "FEED", null);
        return null;
    }

    public void bathe(Pet pet) {
        pet.setMood(clamp(pet.getMood() + 10));
        pet.setLastInteractAt(LocalDateTime.now());
        petDAO.updateStats(pet);
        petDAO.log(pet.getId(), "BATHE", null);
    }

    public void play(Pet pet) {
        pet.setMood(clamp(pet.getMood() + 15));
        pet.setLastInteractAt(LocalDateTime.now());
        petDAO.updateStats(pet);
        petDAO.log(pet.getId(), "PLAY", null);
    }

    /** 加權隨機孵化：COMMON 70% / RARE 25% / LEGENDARY 5% */
    private PetSpecies hatch(Pet pet) {
        String rarity;
        int roll = random.nextInt(100);
        if (roll < 70) rarity = "COMMON";
        else if (roll < 95) rarity = "RARE";
        else rarity = "LEGENDARY";

        List<PetSpecies> pool = speciesDAO.findByRarity(rarity);
        if (pool.isEmpty()) {
            pool = speciesDAO.findByRarity("COMMON"); // 保底，避免該稀有度還沒建資料
        }
        PetSpecies chosen = pool.get(random.nextInt(pool.size()));

        petDAO.hatch(pet.getId(), chosen.getId());
        petDAO.log(pet.getId(), "HATCH", "孵化出 " + chosen.getName());

        pet.setSpeciesId(chosen.getId());
        pet.setStage("BABY");
        pet.setLastInteractAt(LocalDateTime.now());
        return chosen;
    }

    private int clamp(int value) {
        return Math.max(0, Math.min(100, value));
    }
}
