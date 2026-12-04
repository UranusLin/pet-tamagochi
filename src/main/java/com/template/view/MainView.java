package com.template.view;

import com.template.dao.DataAccessException;
import com.template.model.InteractionLog;
import com.template.model.Pet;
import com.template.model.PetSpecies;
import com.template.model.User;
import com.template.service.AccountService;
import com.template.service.PetService;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.Scanner;

/** 負責顯示選單、讀取輸入，以及呈現服務層的結果。 */
public class MainView {
    private static final DateTimeFormatter LOG_TIME = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm");

    private final Scanner scanner;
    private final AccountService accounts = new AccountService();
    private final PetService pets = new PetService();
    private boolean inputEnded;

    public MainView(Scanner scanner) {
        this.scanner = scanner;
    }

    public void start() {
        System.out.println("╔════════════════════════════════════════╗");
        System.out.println("║        🥚 像素寵物 Pet Tamagochi 🥚     ║");
        System.out.println("╚════════════════════════════════════════╝");

        while (!inputEnded) {
            System.out.println("\n[1] 登入  [2] 註冊  [0] 離開");
            String choice = readLine("> ");
            if (choice == null) {
                return;
            }

            try {
                switch (choice.trim()) {
                    case "1" -> enterSession();
                    case "2" -> register();
                    case "0" -> {
                        System.out.println("👋 再見！");
                        return;
                    }
                    default -> System.out.println("❌ 無效選項");
                }
            } catch (DataAccessException e) {
                printDatabaseError();
            } catch (IllegalArgumentException | IllegalStateException e) {
                System.out.println("❌ " + e.getMessage());
            }
        }
    }

    private void enterSession() {
        String username = readLine("帳號：");
        if (username == null) {
            return;
        }
        String password = readLine("密碼：");
        if (password == null) {
            return;
        }

        User user = accounts.login(username, password);
        if (user == null) {
            System.out.println("❌ 帳號或密碼錯誤！");
            return;
        }

        System.out.println("✅ 歡迎回來，" + user.getUsername() + "！");
        Pet pet = pets.getLatestPet(user.getId());
        if (pet != null && !pet.isRunaway()) {
            pet = showResult(pets.refresh(user.getId(), pet.getId()));
        }
        petMenu(user.getId(), pet);
    }

    private void register() {
        String username = readLine("帳號（3～30 個字元）：");
        if (username == null) {
            return;
        }
        String password = readLine("密碼（至少 4 個字元）：");
        if (password == null) {
            return;
        }

        if (accounts.register(username, password)) {
            System.out.println("✅ 註冊成功！請重新登入。");
        } else {
            System.out.println("❌ 帳號已存在！");
        }
    }

    private void petMenu(int ownerId, Pet pet) {
        while (!inputEnded) {
            printPetMenu(pet);
            String input = readLine("> ");
            if (input == null) {
                return;
            }
            String choice = input.trim();
            if ("0".equals(choice)) {
                System.out.println("👋 已登出");
                return;
            }

            try {
                pet = handlePetChoice(ownerId, pet, choice);
            } catch (DataAccessException e) {
                printDatabaseError();
            } catch (IllegalArgumentException | IllegalStateException e) {
                System.out.println("❌ " + e.getMessage());
                // 名字對不上時，可能是另一個視窗剛改了名。重新讀取，下一次確認才會顯示現在的名字。
                pet = reloadPet(ownerId, pet);
            }
        }
    }

    private void printPetMenu(Pet pet) {
        if (pet == null) {
            System.out.println("\n你還沒有寵物。");
            System.out.println("[7] 🥚 建立新蛋  [0] 🚪 登出");
            return;
        }

        System.out.println("\n═══════════ " + pet.displayName() + " ═══════════");
        PetSpecies species = pet.getSpecies();
        if (species != null) {
            System.out.println(species + "（" + species.getRarity() + "）");
        }
        System.out.printf("🍖 飽食度 %d/100   😊 心情 %d/100   🏷️ 階段 %s%n",
                pet.getHunger(), pet.getMood(), pet.getStage());
        printGrowthGoal(pet);
        if (pet.isRunaway()) {
            System.out.println("💔 寵物已經離家出走了。");
            System.out.println("[7] 🥚 建立新蛋");
        } else {
            System.out.println(pet.isEgg()
                    ? "[1] 🍼 餵食（孵化）  [4] ✏️ 改名"
                    : "[1] 🍖 餵食  [2] 🛁 洗澡  [3] 🎾 陪玩  [4] ✏️ 改名");
        }
        System.out.println("[5] 🗑️ 刪除寵物  [6] 📖 互動紀錄  [0] 🚪 登出");
    }

    private void printGrowthGoal(Pet pet) {
        Pet.GrowthGoal goal = pets.growthGoal(pet);
        if (goal == null) return;

        long minutes = goal.remainingMinutes();
        String wait = minutes == 0 ? "已養滿時間" : "還要養 " + minutes / 60 + " 小時 " + minutes % 60 + " 分鐘";
        System.out.printf("下一階段 %s｜%s，照顧後飽食度和心情都達 %d 就能成長。%n",
                goal.nextStage(), wait, goal.requiredStat());
    }

    private Pet handlePetChoice(int ownerId, Pet pet, String choice) {
        if ("7".equals(choice) && (pet == null || pet.isRunaway())) {
            return createEgg(ownerId, pet);
        }
        if (pet == null) {
            System.out.println("❌ 無效選項");
            return null;
        }

        return switch (choice) {
            case "1" -> showResult(pets.feed(ownerId, pet.getId()));
            case "2" -> showResult(pets.bathe(ownerId, pet.getId()));
            case "3" -> showResult(pets.play(ownerId, pet.getId()));
            case "4" -> renamePet(ownerId, pet);
            case "5" -> deletePet(ownerId, pet);
            case "6" -> {
                showHistory(ownerId, pet.getId());
                yield pet;
            }
            default -> {
                System.out.println("❌ 無效選項");
                yield pet;
            }
        };
    }

    private Pet createEgg(int ownerId, Pet currentPet) {
        String name = readLine("幫你的蛋取名字（1～50 個字元）：");
        if (name == null) {
            return currentPet;
        }
        Pet created = pets.createEgg(ownerId, name);
        System.out.println("✅ " + created.getName() + " 誕生了，是一顆神秘的蛋！");
        return created;
    }

    private Pet renamePet(int ownerId, Pet pet) {
        String name = readLine("寵物的新名字（1～50 個字元）：");
        if (name == null) {
            return pet;
        }
        Pet renamed = pets.renamePet(ownerId, pet.getId(), name);
        System.out.println("✅ 寵物已改名為「" + renamed.getName() + "」。");
        return renamed;
    }

    private Pet deletePet(int ownerId, Pet pet) {
        System.out.println("刪除寵物也會清除牠的互動紀錄。");
        String confirmation = readLine("輸入「" + pet.displayName() + "」確認刪除，直接按 Enter 取消：");
        if (confirmation == null) {
            return pet;
        }
        if (confirmation.isEmpty()) {
            System.out.println("已取消刪除。");
            return pet;
        }

        pets.deletePet(ownerId, pet.getId(), confirmation);
        System.out.println("✅ 已刪除寵物「" + pet.displayName() + "」。");
        return reloadPet(ownerId, null);
    }

    private Pet reloadPet(int ownerId, Pet fallback) {
        try {
            return pets.getLatestPet(ownerId);
        } catch (DataAccessException e) {
            printDatabaseError();
            return fallback;
        }
    }

    private Pet showResult(PetService.Result result) {
        if (!result.message().isEmpty()) {
            System.out.println(result.message());
        }
        return result.pet();
    }

    private void showHistory(int ownerId, int petId) {
        List<InteractionLog> history = pets.recentHistory(ownerId, petId);
        System.out.println("\n── 互動紀錄 ──");
        if (history.isEmpty()) {
            System.out.println("目前還沒有互動紀錄。");
        }
        for (InteractionLog entry : history) {
            String time = entry.createdAt() == null ? "時間未記錄" : entry.createdAt().format(LOG_TIME);
            String note = entry.note() == null || entry.note().isBlank() ? "" : "　" + entry.note();
            System.out.println(time + "　" + entry.label() + note);
        }
    }

    private void printDatabaseError() {
        System.out.println("❌ 資料庫操作失敗。請確認 PostgreSQL 仍在執行，並已依序執行 sql/schema.sql 和 sql/init.sql。");
    }

    /** 這裡先保留整行。選單編號可以去掉前後空白，玩家自己設定的密碼則要照原樣比對。 */
    private String readLine(String prompt) {
        System.out.print(prompt);
        if (scanner.hasNextLine()) {
            return scanner.nextLine();
        }
        inputEnded = true;
        return null;
    }
}
