-- 建表順序由外鍵決定：飼主與物種 → 寵物 → 互動紀錄。
BEGIN;

CREATE TABLE IF NOT EXISTS users (
    id            INT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    username      VARCHAR(30) NOT NULL UNIQUE,
    password_hash VARCHAR(100) NOT NULL,
    role          VARCHAR(20) NOT NULL DEFAULT 'USER',
    created_at    TIMESTAMP DEFAULT CURRENT_TIMESTAMP
);

CREATE TABLE IF NOT EXISTS pet_species (
    id     INT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    name   VARCHAR(30) NOT NULL,
    icon   VARCHAR(10),
    rarity VARCHAR(20) NOT NULL DEFAULT 'COMMON' CHECK (rarity IN ('COMMON', 'RARE', 'LEGENDARY'))
);

CREATE TABLE IF NOT EXISTS pets (
    id               INT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    owner_id         INT NOT NULL REFERENCES users(id) ON DELETE CASCADE,
    species_id       INT REFERENCES pet_species(id),
    name             VARCHAR(50) NOT NULL,
    stage            VARCHAR(20) NOT NULL DEFAULT 'EGG' CHECK (stage IN ('EGG', 'BABY', 'CHILD', 'ADULT', 'RUNAWAY')),
    hunger           INT NOT NULL DEFAULT 80 CHECK (hunger BETWEEN 0 AND 100),
    mood             INT NOT NULL DEFAULT 80 CHECK (mood BETWEEN 0 AND 100),
    last_interact_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    created_at       TIMESTAMP DEFAULT CURRENT_TIMESTAMP
);

CREATE TABLE IF NOT EXISTS interaction_logs (
    id         INT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    pet_id     INT NOT NULL REFERENCES pets(id) ON DELETE CASCADE,
    action     VARCHAR(20) NOT NULL CHECK (action IN ('FEED', 'BATHE', 'PLAY', 'SYSTEM_DECAY', 'HATCH')),
    note       TEXT,
    created_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP
);

-- 依飼主查寵物、依寵物查最近紀錄，是選單最常用的兩條讀取路徑。
CREATE INDEX IF NOT EXISTS pets_owner_id_id_idx ON pets (owner_id, id DESC);
CREATE INDEX IF NOT EXISTS interaction_logs_pet_time_idx
    ON interaction_logs (pet_id, created_at DESC NULLS LAST, id DESC);

COMMIT;
