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
            String state = String.valueOf(e.getSQLState());
            System.out.printf("這次的連線目標是 %s（SQLState %s）。%n", DatabaseConfig.connectionTarget(), state);
            switch (state) {
                case "08004", "28P01", "28000" -> System.out.println(
                        "PostgreSQL 拒絕登入。請檢查 PET_DB_USER，以及 PET_DB_PASSWORD 或 .pgpass 裡的密碼。");
                case "3D000" -> System.out.println("找不到指定的資料庫。請檢查 PET_DB_URL 裡的資料庫名稱。");
                default -> System.out.println("請檢查 PostgreSQL 是否已啟動，以及 PET_DB_URL 的主機和連接埠。");
            }
            return false;
        }
        System.out.println(" ✅ 成功！");
        return true;
    }
}
