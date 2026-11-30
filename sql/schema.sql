-- =============================================
-- 期末專題模板 — 資料庫初始化腳本
-- =============================================
-- 使用方式：
--   psql -U postgres -h localhost -d myproject -f sql/schema.sql
-- =============================================

-- 1. 使用者表
CREATE TABLE IF NOT EXISTS users (
    id            INT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    username      VARCHAR(30) NOT NULL UNIQUE,
    password_hash VARCHAR(100) NOT NULL,
    role          VARCHAR(20) NOT NULL DEFAULT 'USER', -- USER / ADMIN
    created_at    TIMESTAMP DEFAULT CURRENT_TIMESTAMP
);


-- =============================================
-- 種子資料（示範用，同學請替換成自己的）
-- =============================================
INSERT INTO users (username, password_hash, role)
VALUES ('admin', '586034f', 'ADMIN'),
       ('demo', '2efde3', 'USER');

