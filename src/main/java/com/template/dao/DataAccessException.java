package com.template.dao;

import java.sql.SQLException;

/** 選單會提醒玩家檢查資料庫。原本的 SQLException 留在 cause 裡，除錯時還找得到原因。 */
public class DataAccessException extends RuntimeException {
    public DataAccessException(String message, SQLException cause) {
        super(message, cause);
    }
}
