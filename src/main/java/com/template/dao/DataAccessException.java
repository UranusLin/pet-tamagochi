package com.template.dao;

import java.sql.SQLException;

/** 保留 JDBC 原因供除錯，畫面只呈現呼叫端提供的訊息。 */
public class DataAccessException extends RuntimeException {
    public DataAccessException(String message, SQLException cause) {
        super(message, cause);
    }
}
