package com.template.model;

import java.time.LocalDateTime;

/** 從資料庫讀出的歷史事件，舊資料可能沒有備註。 */
public record InteractionLog(String action, String note, LocalDateTime createdAt) {
    public String label() {
        return switch (action) {
            case "HATCH" -> "孵化";
            case "FEED" -> "餵食";
            case "BATHE" -> "洗澡";
            case "PLAY" -> "陪玩";
            case "SYSTEM_DECAY" -> "離線變化";
            default -> action;
        };
    }
}
