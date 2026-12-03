-- 這份檔案上課可以重跑。已經出現過的物種沿用原本的編號，學生先前孵出的寵物才找得到牠的物種。
BEGIN;
-- 如果兩個人同時匯入，讓後來的人等一下再檢查，才不會兩邊都新增同一個物種。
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
