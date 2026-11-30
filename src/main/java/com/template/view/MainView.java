package com.template.view;

import com.template.dao.UserDAO;
import com.template.model.Pet;
import com.template.model.PetSpecies;
import com.template.model.User;
import com.template.service.PetService;
import java.util.List;
import java.util.Scanner;

/**
 * 主畫面 — CLI 選單與使用者互動
 *
 * 📝 View 的職責：
 *    - 顯示選單（System.out.println）
 *    - 接收輸入（Scanner）
 *    - 呼叫 Service 處理業務邏輯
 *    - 顯示結果
 *
 * 📝 View 不直接碰 SQL 或 DAO！
 */
public class MainView {

    private final Scanner scanner;
    private final UserDAO userDAO = new UserDAO();
    private final PetService petService = new PetService();
    private User currentUser;
    private Pet currentPet;

    public MainView(Scanner scanner) {
        this.scanner = scanner;
    }

    // ==================== 啟動 ====================

    /** 應用程式入口 */
    public void start() {
        printBanner();

        // 登入/註冊迴圈
        while (currentUser == null) {
            System.out.println("\n[1] 登入  [2] 註冊  [0] 離開");
            System.out.print("> ");
            switch (readLine()) {
                case "1" -> login();
                case "2" -> register();
                case "0" -> { System.out.println("👋 再見！"); return; }
                default -> System.out.println("❌ 無效選項");
            }
        }

        loadOrCreatePet();
        petMenu();
    }

    // ==================== 登入/註冊 ====================

    private void login() {
        System.out.print("帳號: ");
        String username = readLine();
        System.out.print("密碼: ");
        String password = readLine();

        // 簡易密碼 hash（教學用，正式環境請用 BCrypt）
        String hash = Integer.toHexString(password.hashCode());

        currentUser = userDAO.login(username, hash);
        if (currentUser == null) {
            System.out.println("❌ 帳號或密碼錯誤！");
        } else {
            System.out.println("✅ 歡迎回來，" + currentUser.getUsername() + "！");
        }
    }

    private void register() {
        System.out.print("帳號（3~30 字元）: ");
        String username = readLine();
        if (username.length() < 3 || username.length() > 30) {
            System.out.println("❌ 帳號長度必須在 3~30 字元之間");
            return;
        }
        System.out.print("密碼: ");
        String password = readLine();
        if (password.length() < 4) {
            System.out.println("❌ 密碼至少 4 個字元");
            return;
        }

        String hash = Integer.toHexString(password.hashCode());
        int id = userDAO.register(username, hash);
        if (id > 0) {
            System.out.println("✅ 註冊成功！請重新登入。");
        }
    }

    // ==================== 寵物 ====================

    /** 登入後載入寵物；沒有的話先走建蛋流程 */
    private void loadOrCreatePet() {
        currentPet = petService.getActivePet(currentUser.getId());

        if (currentPet == null) {
            System.out.println("\n🥚 你還沒有寵物，先孵一顆蛋吧！");
            System.out.print("幫你的蛋取名字: ");
            String name = readLine();
            currentPet = petService.createEgg(currentUser.getId(), name);
            System.out.println("✅ " + name + " 誕生了，是一顆神秘的蛋！");
            return;
        }

        // 核心教學重點：根據離線時間計算狀態變化
        List<String> events = petService.applyOfflineDecay(currentPet);
        if (!events.isEmpty()) {
            System.out.println("\n── 離開期間發生的事 ──");
            events.forEach(System.out::println);
        }

        if (currentPet.isRunaway()) {
            System.out.println("\n💔 " + currentPet.getName() + " 已經離家出走了...");
        }
    }

    private void petMenu() {
        while (true) {
            if (currentPet.isRunaway()) {
                System.out.println("\n寵物已經離開了，無法再互動。");
                System.out.println("[0] 🚪 登出");
            } else {
                System.out.println("\n═══════════ " + currentPet.getName() + " ═══════════");
                System.out.println(currentPet.statusBar());
                System.out.println(currentPet.isEgg()
                        ? "[1] 🍼 餵食（孵化！）"
                        : "[1] 🍖 餵食  [2] 🛁 洗澡  [3] 🎾 陪玩");
                System.out.println("[0] 🚪 登出");
            }
            System.out.print("> ");

            String choice = readLine();
            if ("0".equals(choice)) {
                System.out.println("👋 已登出");
                currentUser = null;
                currentPet = null;
                return;
            }
            if (currentPet.isRunaway()) {
                System.out.println("❌ 無效選項");
                continue;
            }

            switch (choice) {
                case "1" -> doFeed();
                case "2" -> doBathe();
                case "3" -> doPlay();
                default -> System.out.println("❌ 無效選項");
            }
        }
    }

    private void doFeed() {
        PetSpecies hatched = petService.feed(currentPet);
        if (hatched != null) {
            System.out.println("\n✨ 蛋孵化了！恭喜獲得 " + hatched + "（" + hatched.getRarity() + "）！");
        } else {
            System.out.println("✅ 餵食完成！" + currentPet.statusBar());
        }
    }

    private void doBathe() {
        petService.bathe(currentPet);
        System.out.println("✅ 洗香香完成！" + currentPet.statusBar());
    }

    private void doPlay() {
        petService.play(currentPet);
        System.out.println("✅ 玩耍完成！" + currentPet.statusBar());
    }

    // ==================== 工具方法 ====================

    private void printBanner() {
        System.out.println("╔════════════════════════════════════════╗");
        System.out.println("║        🥚 像素寵物 Pet Tamagochi 🥚     ║");
        System.out.println("╚════════════════════════════════════════╝");
    }

    /** 讀取一行輸入（去除前後空白） */
    private String readLine() {
        return scanner.nextLine().trim();
    }
}
