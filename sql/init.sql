-- 可重跑。保留舊版本已存在的物種 ID 與寵物外鍵。
BEGIN;
LOCK TABLE pet_species IN SHARE ROW EXCLUSIVE MODE;

INSERT INTO pet_species (name, icon, rarity)
SELECT seed.name, seed.icon, seed.rarity
FROM (VALUES
    ('小火龍', '🔥', 'COMMON'),
    ('皮卡丘', '⚡', 'COMMON'),
    ('圓陸鯊', '🦖', 'RARE'),
    ('噴火龍', '🐉', 'LEGENDARY')
) AS seed(name, icon, rarity)
WHERE NOT EXISTS (SELECT 1 FROM pet_species existing WHERE existing.name = seed.name);

COMMIT;
