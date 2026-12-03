package com.template;

import com.template.config.DatabaseConfig;
import com.template.view.MainView;
import java.sql.Connection;
import java.sql.SQLException;
import java.util.Scanner;

/** 程式入口：確認資料庫連得上，再開始 CLI 選單。 */
public class Main {
    public static void main(String[] args) {
        if (!checkDatabaseConnection()) {
            System.exit(1);
            return;
        }

        try (Scanner scanner = new Scanner(System.in)) {
            new MainView(scanner).start();
        }
        System.out.println("\n程式結束。");
    }

    private static boolean checkDatabaseConnection() {
        System.out.print("正在連線資料庫...");
        try (Connection connection = DatabaseConfig.getConnection()) {
            if (connection.isClosed()) {
                throw new SQLException("Connection closed");
            }
        } catch (SQLException e) {
            System.out.println(" ❌ 失敗！");
            System.out.println("請確認 PostgreSQL 已啟動、資料庫已建立，且已載入 PostgreSQL JDBC 驅動程式。");
            System.out.println("請檢查 PET_DB_URL、PET_DB_USER、PET_DB_PASSWORD，設定方式見 README。");
            return false;
        }
        System.out.println(" ✅ 成功！");
        return true;
    }
}
