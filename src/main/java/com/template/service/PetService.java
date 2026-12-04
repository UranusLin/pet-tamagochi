package com.template.service;

import com.template.dao.PetDAO;
import com.template.dao.PetSpeciesDAO;
import com.template.model.InteractionLog;
import com.template.model.Pet;
import com.template.model.PetSpecies;
import java.sql.SQLException;
import java.time.Clock;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Random;

public final class PetService {
    /** 交易成功後，選單才會拿到這次的寵物狀態和提示文字。 */
    public record Result(Pet pet, String message) {}

    private enum Action { REFRESH, FEED, BATHE, PLAY }
    private final Clock clock;
    private final Random random;

    public PetService() {
        this(Clock.systemDefaultZone(), new Random());
    }

    // 測試時可以指定「現在幾點」和抽籤結果。驗證離線一天的效果，就不用真的等一天。
    public PetService(Clock clock, Random random) {
        this.clock = clock;
        this.random = random;
    }

    public Pet createEgg(int ownerId, String rawName) {
        String name = Pet.validateName(rawName);
        return PetDAO.inTransaction(pets -> {
            if (!pets.lockOwner(ownerId)) throw new IllegalStateException("找不到飼主。");
            if (pets.findLatest(ownerId, false) != null) {
                throw new IllegalStateException("已經有一隻寵物正在照顧中。");
            }
            return pets.insertEgg(ownerId, name, LocalDateTime.now(clock));
        });
    }

    public Pet getActivePet(int ownerId) {
        return PetDAO.inTransaction(pets -> pets.findLatest(ownerId, false));
    }

    /** 先找玩家正在養的寵物。如果都離家了，選單還是能顯示最近那隻的紀錄。 */
    public Pet getLatestPet(int ownerId) {
        return PetDAO.inTransaction(pets -> pets.findLatest(ownerId, true));
    }

    public Pet.GrowthGoal growthGoal(Pet pet) {
        return pet.growthGoal(LocalDateTime.now(clock));
    }

    public Pet renamePet(int ownerId, int petId, String name) {
        return PetDAO.inTransaction(pets -> {
            Pet pet = lockOwnedPet(pets, ownerId, petId);
            pet.rename(name);
            pets.save(pet);
            return pet;
        });
    }

    public void deletePet(int ownerId, int petId, String confirmationName) {
        PetDAO.inTransaction(pets -> {
            Pet pet = lockOwnedPet(pets, ownerId, petId);
            if (!pet.displayName().equals(confirmationName)) {
                throw new IllegalArgumentException("名字與目前的寵物不符，已取消刪除。");
            }
            pets.delete(pet);
            return null;
        });
    }

    public List<InteractionLog> recentHistory(int ownerId, int petId) {
        return PetDAO.inTransaction(pets -> {
            lockOwnedPet(pets, ownerId, petId);
            return pets.recentHistory(petId);
        });
    }

    public Result refresh(int ownerId, int petId) {
        return interact(ownerId, petId, Action.REFRESH);
    }

    public Result feed(int ownerId, int petId) {
        return interact(ownerId, petId, Action.FEED);
    }

    public Result bathe(int ownerId, int petId) {
        return interact(ownerId, petId, Action.BATHE);
    }

    public Result play(int ownerId, int petId) {
        return interact(ownerId, petId, Action.PLAY);
    }

    /** 每次操作重新鎖定、讀取資料。畫面即使停留很久，也不會把舊數值寫回。 */
    private Result interact(int ownerId, int petId, Action action) {
        return PetDAO.inTransaction(pets -> {
            Pet pet = lockOwnedPet(pets, ownerId, petId);
            LocalDateTime now = LocalDateTime.now(clock);
            String offline = pet.applyOfflineDecay(now, random);
            if (!offline.isEmpty()) {
                pets.log(petId, "SYSTEM_DECAY", offline, now);
            }

            // 如果這次結算才發現牠已經離家，到這裡就要停。存下離家紀錄後，不會再多記一次餵食。
            if (action == Action.REFRESH || (pet.isRunaway() && !offline.isEmpty())) {
                if (!offline.isEmpty()) pets.save(pet);
                return new Result(pet, offline);
            }

            InteractionLog event = applyCare(pets, pet, action, now);
            pets.save(pet);
            pets.log(petId, event.action(), event.note(), now);
            String message = offline.isEmpty() ? event.note() : offline + "\n" + event.note();
            return new Result(pet, message);
        });
    }

    private InteractionLog applyCare(PetDAO pets, Pet pet, Action action, LocalDateTime now) throws SQLException {
        if (action == Action.FEED && pet.isEgg()) {
            PetSpecies chosen = chooseSpecies(pets.species());
            pet.hatch(chosen, now);
            return new InteractionLog("HATCH", "孵化出 " + chosen + "（" + chosen.getRarity() + "）！", now);
        }

        String previousStage = pet.getStage();
        String note;
        switch (action) {
            case FEED -> { pet.feed(now); note = "餵食完成。"; }
            case BATHE -> { pet.bathe(now); note = "洗澡完成。"; }
            case PLAY -> { pet.play(now); note = "陪玩完成。"; }
            default -> throw new IllegalStateException("請選擇一項照顧動作。");
        }
        if (!previousStage.equals(pet.getStage())) {
            note += "成長了！" + previousStage + " → " + pet.getStage() + "。";
        }
        return new InteractionLog(action.name(), note, now);
    }

    private PetSpecies chooseSpecies(PetSpeciesDAO species) throws SQLException {
        // 先抽稀有度，再從同一級裡挑一種。往後就算多加十種普通寵物，抽到傳說的機率還是一樣。
        String rarity = rollRarity(random);
        List<PetSpecies> pool = species.findByRarity(rarity);
        // 上課自己換物種資料時，若忘了放稀有或傳說物種，還能從普通池孵出一隻。
        if (pool.isEmpty() && !"COMMON".equals(rarity)) pool = species.findByRarity("COMMON");
        if (pool.isEmpty()) throw new IllegalStateException("沒有可孵化的物種，請先匯入物種資料。");
        return pool.get(random.nextInt(pool.size()));
    }

    public static String rollRarity(Random random) {
        int roll = random.nextInt(100);
        if (roll < 70) return "COMMON";
        if (roll < 95) return "RARE";
        return "LEGENDARY";
    }

    private static Pet lockOwnedPet(PetDAO pets, int ownerId, int petId) throws SQLException {
        Pet pet = pets.lockPet(ownerId, petId);
        if (pet == null) throw new IllegalStateException("找不到這個帳號的寵物。");
        return pet;
    }
}
