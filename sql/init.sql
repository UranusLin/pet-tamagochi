-- =============================================
-- 電子雞（pet-tamagochi）— 寵物系統資料表
-- 使用方式：先執行 schema.sql（建立 users），再執行這支
--   psql -U postgres -h localhost -p 1112 -d pet-tamagochi -f sql/schema.sql
--   psql -U postgres -h localhost -p 1112 -d pet-tamagochi -f sql/init.sql
-- =============================================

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

-- 種子資料：物種池（COMMON 70% / RARE 25% / LEGENDARY 5%，對應 PetService 的孵化權重）
INSERT INTO pet_species (name, icon, rarity) VALUES
    ('小火龍', '🔥', 'COMMON'),
    ('皮卡丘', '⚡', 'COMMON'),
    ('圓陸鯊', '🦖', 'RARE'),
    ('噴火龍', '🐉', 'LEGENDARY');
