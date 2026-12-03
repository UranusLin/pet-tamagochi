package com.template.model;

/** 登入後帶入選單的飼主資料。密碼雜湊只在帳號驗證過程中使用。 */
public final class User {
    private final int id;
    private final String username;
    private final String role;

    public User(int id, String username, String role) {
        this.id = id;
        this.username = username;
        this.role = role;
    }

    public int getId() { return id; }
    public String getUsername() { return username; }
    public String getRole() { return role; }
}
