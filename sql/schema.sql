-- 先建飼主和物種，再建寵物，最後才是互動紀錄。這樣每個外鍵都找得到要連的資料表。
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
    -- 蛋還沒孵出來時先留 NULL，餵食孵化後才填物種編號。
    species_id       INT REFERENCES pet_species(id),
    name             VARCHAR(50) NOT NULL,
    stage            VARCHAR(20) NOT NULL DEFAULT 'EGG' CHECK (stage IN ('EGG', 'BABY', 'CHILD', 'ADULT', 'RUNAWAY')),
    hunger           INT NOT NULL DEFAULT 80 CHECK (hunger BETWEEN 0 AND 100),
    mood             INT NOT NULL DEFAULT 80 CHECK (mood BETWEEN 0 AND 100),
    last_interact_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    created_at       TIMESTAMP DEFAULT CURRENT_TIMESTAMP
);

-- 舊版只記了上次互動的時間。第一次升級先從那一刻起算，往後才有每次換階段的確切時間。
ALTER TABLE pets ADD COLUMN IF NOT EXISTS stage_started_at TIMESTAMP;
UPDATE pets SET stage_started_at = last_interact_at WHERE stage_started_at IS NULL;
ALTER TABLE pets ALTER COLUMN stage_started_at SET DEFAULT CURRENT_TIMESTAMP,
                 ALTER COLUMN stage_started_at SET NOT NULL;

-- 互動紀錄跟著寵物走。玩家確認刪除寵物後，ON DELETE CASCADE 會一起清掉牠的紀錄。
CREATE TABLE IF NOT EXISTS interaction_logs (
    id         INT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    pet_id     INT NOT NULL REFERENCES pets(id) ON DELETE CASCADE,
    action     VARCHAR(20) NOT NULL CHECK (action IN ('FEED', 'BATHE', 'PLAY', 'SYSTEM_DECAY', 'HATCH')),
    note       TEXT,
    created_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP
);

-- 登入時用飼主編號找寵物，看紀錄時用寵物編號找最近十筆。兩個索引的欄位順序就照這兩種查法排。
CREATE INDEX IF NOT EXISTS pets_owner_id_id_idx ON pets (owner_id, id DESC);
CREATE INDEX IF NOT EXISTS interaction_logs_pet_time_idx
    ON interaction_logs (pet_id, created_at DESC NULLS LAST, id DESC);

COMMIT;
