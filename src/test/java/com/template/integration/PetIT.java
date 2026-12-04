package com.template.integration;

import com.template.dao.DataAccessException;
import com.template.model.Pet;
import com.template.service.PetService;
import java.sql.Connection;
import java.sql.Statement;
import java.time.Clock;
import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Random;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class PetIT extends PostgresFixture {
    private static final LocalDateTime NOW = LocalDateTime.of(2026, 12, 1, 8, 0);
    private final PetService pets = new PetService(Clock.fixed(NOW.toInstant(ZoneOffset.UTC), ZoneOffset.UTC),
            new Random() {
                @Override public int nextInt(int bound) {
                    return bound - 1;
                }
            });

    @BeforeEach
    void createOwners() throws Exception {
        execute("INSERT INTO users (username, password_hash) VALUES ('demo', 'fixture'), ('admin', 'fixture')");
    }

    @Test
    void ownerCanCreateHatchCareRenameReloadAndDelete() throws Exception {
        int owner = owner("demo");
        assertThrows(IllegalArgumentException.class, () -> pets.createEgg(owner, "  "));
        Pet egg = pets.createEgg(owner, "芝麻");
        int id = egg.getId();
        assertTrue(egg.isEgg());
        assertNull(egg.getSpecies());
        assertThrows(IllegalStateException.class, () -> pets.createEgg(owner, "第二顆"));
        assertThrows(IllegalStateException.class, () -> pets.play(owner, id));
        assertThrows(IllegalStateException.class, () -> pets.bathe(owner, id));
        Pet baby = pets.feed(owner, id).pet();
        assertEquals("BABY", baby.getStage());
        assertEquals("LEGENDARY", baby.getSpecies().getRarity());
        Pet fed = pets.feed(owner, id).pet();
        assertEquals(100, fed.getHunger());
        assertEquals("BABY", fed.getStage());
        Pet bathed = pets.bathe(owner, id).pet();
        assertEquals(90, bathed.getMood());
        assertEquals("BABY", bathed.getStage());
        Pet happy = pets.play(owner, id).pet();
        assertEquals(100, happy.getMood());
        assertEquals("BABY", happy.getStage());
        assertEquals(List.of("PLAY", "BATHE", "FEED", "HATCH"),
                pets.recentHistory(owner, id).stream().map(log -> log.action()).toList());

        pets.renamePet(owner, id, "小芝麻");
        Pet reloaded = new PetService().getActivePet(owner);
        assertEquals("小芝麻", reloaded.getName());
        assertEquals(baby.getSpecies().getName(), reloaded.getSpecies().getName());
        assertThrows(IllegalArgumentException.class, () -> pets.deletePet(owner, id, "芝麻"));
        assertEquals(id, pets.getLatestPet(owner).getId());
        pets.deletePet(owner, id, "小芝麻");
        assertNull(pets.getLatestPet(owner));
        assertEquals("0", scalar("SELECT count(*) FROM interaction_logs WHERE pet_id = " + id));
    }

    @Test
    void stageClockSurvivesFreshSessionsAndOnlyCarePromotesEligiblePets() throws Exception {
        int owner = owner("demo");
        int id = pets.createEgg(owner, "慢慢長大").getId();
        LocalDateTime hatchTime = NOW.plusDays(5);
        PetService hatchSession = careAt(hatchTime);
        assertEquals(hatchTime, hatchSession.feed(owner, id).pet().getStageStartedAt());
        hatchSession.feed(owner, id);
        hatchSession.play(owner, id);
        assertEquals("BABY", hatchSession.play(owner, id).pet().getStage());

        // 寶寶已經滿分好幾天了。這次登入只結算離線事件，第一次照顧才開始幼體的 48 小時。
        LocalDateTime promotion = hatchTime.plusDays(7);
        PetService afterBreak = careAt(promotion);
        Pet refreshed = afterBreak.refresh(owner, id).pet();
        assertEquals("BABY", refreshed.getStage());
        assertEquals(hatchTime, refreshed.getStageStartedAt());
        assertEquals("CHILD", afterBreak.bathe(owner, id).pet().getStage());
        assertTrue(afterBreak.recentHistory(owner, id).get(0).note().contains("CHILD"));
        assertEquals("CHILD", afterBreak.play(owner, id).pet().getStage());

        PetService lastSecond = careAt(promotion.plusHours(48).minusSeconds(1));
        assertEquals(promotion, lastSecond.getActivePet(owner).getStageStartedAt());
        assertEquals("CHILD", lastSecond.feed(owner, id).pet().getStage());
        LocalDateTime adultTime = promotion.plusHours(48);
        PetService nextSession = careAt(adultTime);
        assertEquals("ADULT", nextSession.feed(owner, id).pet().getStage());
        assertTrue(nextSession.recentHistory(owner, id).get(0).note().contains("ADULT"));
        assertEquals(adultTime, new PetService().getActivePet(owner).getStageStartedAt());
    }

    @Test
    void legacyStagesStartAtLastInteractionAndMigrationCanRunAgain() throws Exception {
        int owner = owner("demo");
        execute("ALTER TABLE pets DROP COLUMN stage_started_at");
        execute("INSERT INTO pets (owner_id, species_id, name, stage, created_at, last_interact_at) "
                + "SELECT " + owner + ", id, '舊幼體', 'CHILD', '2025-01-01', '2026-11-30 08:00' "
                + "FROM pet_species WHERE name = '圓陸鯊'");
        initialize();
        Pet migrated = pets.getActivePet(owner);
        assertEquals("CHILD", migrated.getStage());
        assertEquals(NOW.minusDays(1), migrated.getStageStartedAt());

        // 照顧會更新最後互動時間。重跑建表腳本仍要保留原本的階段起點。
        careAt(NOW).play(owner, migrated.getId());
        initialize();
        Pet reloaded = pets.getActivePet(owner);
        assertEquals(NOW.minusDays(1), reloaded.getStageStartedAt());
        assertEquals(NOW, reloaded.getLastInteractAt());
    }

    private PetService careAt(LocalDateTime now) {
        // 離線事件固定抽到食物，讓這個案例只測成長門檻。
        return new PetService(Clock.fixed(now.toInstant(ZoneOffset.UTC), ZoneOffset.UTC), new Random() {
            @Override public int nextInt(int bound) { return 0; }
        });
    }

    @Test
    void everyIdBasedOperationChecksTheOwner() throws Exception {
        int owner = owner("demo");
        int stranger = owner("admin");
        Pet egg = pets.createEgg(owner, "私人的蛋");
        int id = egg.getId();
        assertNull(pets.getActivePet(stranger));
        assertThrows(IllegalStateException.class, () -> pets.refresh(stranger, id));
        assertThrows(IllegalStateException.class, () -> pets.feed(stranger, id));
        assertThrows(IllegalStateException.class, () -> pets.bathe(stranger, id));
        assertThrows(IllegalStateException.class, () -> pets.play(stranger, id));
        assertThrows(IllegalStateException.class, () -> pets.recentHistory(stranger, id));
        assertThrows(IllegalStateException.class, () -> pets.renamePet(stranger, id, "冒名"));
        assertThrows(IllegalStateException.class, () -> pets.deletePet(stranger, id, "私人的蛋"));
        assertTrue(pets.getActivePet(owner).isEgg());
        assertEquals("私人的蛋", pets.getActivePet(owner).getName());
        assertTrue(pets.recentHistory(owner, id).isEmpty());
    }

    @Test
    void aLogFailureRollsBackPetChangesAndRetryAppliesExactlyOnce() throws Exception {
        int owner = owner("demo");
        int id = pets.createEgg(owner, "泡泡").getId();
        pets.feed(owner, id);
        execute("UPDATE pets SET hunger = 20, mood = 40, last_interact_at = '2026-12-01 07:00' WHERE id = " + id);
        String before = snapshot(id);
        // 刻意讓餵食紀錄寫不進去。失敗後再查一次，飽食度和先寫進去的離線紀錄都要回到餵食前的樣子。
        execute("ALTER TABLE interaction_logs ADD CONSTRAINT fixture_reject_feed CHECK (action <> 'FEED')");
        assertThrows(DataAccessException.class, () -> pets.feed(owner, id));
        assertEquals(before, snapshot(id));
        assertEquals(List.of("HATCH"), pets.recentHistory(owner, id).stream().map(log -> log.action()).toList());
        execute("ALTER TABLE interaction_logs DROP CONSTRAINT fixture_reject_feed");
        Pet retried = pets.feed(owner, id).pet();
        assertEquals(35, retried.getHunger());
        assertEquals(37, retried.getMood());
        assertEquals(List.of("FEED", "SYSTEM_DECAY", "HATCH"),
                pets.recentHistory(owner, id).stream().map(log -> log.action()).toList());
    }

    @Test
    void offlineRunawayPreventsCareAndCanBeReplacedByANewEgg() throws Exception {
        int owner = owner("demo");
        int id = pets.createEgg(owner, "原來的").getId();
        pets.feed(owner, id);
        execute("UPDATE pets SET hunger = 5, mood = 3, last_interact_at = '2026-12-01 07:00' WHERE id = " + id);
        assertTrue(pets.play(owner, id).pet().isRunaway());
        assertNull(pets.getActivePet(owner));
        assertEquals(id, pets.getLatestPet(owner).getId());
        assertThrows(IllegalStateException.class, () -> pets.feed(owner, id));
        assertEquals(List.of("SYSTEM_DECAY", "HATCH"),
                pets.recentHistory(owner, id).stream().map(log -> log.action()).toList());
        int newId = pets.createEgg(owner, "新朋友").getId();
        assertNotEquals(id, newId);
        assertEquals(newId, pets.getActivePet(owner).getId());
        pets.deletePet(owner, id, "原來的");
        assertEquals(newId, pets.getActivePet(owner).getId());
    }

    @Test
    void emptyHatchPoolLeavesEggAndHistoryUntouchedWithCommonFallbackOnRetry() throws Exception {
        int owner = owner("demo");
        int id = pets.createEgg(owner, "等一下").getId();
        execute("DELETE FROM pet_species");
        assertThrows(IllegalStateException.class, () -> pets.feed(owner, id));
        assertTrue(pets.getActivePet(owner).isEgg());
        assertTrue(pets.recentHistory(owner, id).isEmpty());
        execute("INSERT INTO pet_species (name, icon, rarity) VALUES ('候補', '🐾', 'COMMON')");
        assertEquals("候補", pets.feed(owner, id).pet().getSpecies().getName());
        assertEquals(1, pets.recentHistory(owner, id).size());
    }

    @Test
    void historyReturnsTheTenNewestRowsEvenWhenTimestampsTie() throws Exception {
        int owner = owner("demo");
        int id = pets.createEgg(owner, "紀錄").getId();
        execute("INSERT INTO interaction_logs (pet_id, action, note, created_at) SELECT "
                + id + ", 'PLAY', n::text, TIMESTAMP '2026-12-01' FROM generate_series(1, 12) n");
        assertEquals(List.of("12", "11", "10", "9", "8", "7", "6", "5", "4", "3"),
                pets.recentHistory(owner, id).stream().map(log -> log.note()).toList());
    }

    @Test
    void feedWaitingForHatchReadsTheCommittedSpecies() throws Exception {
        int owner = owner("demo");
        int id = pets.createEgg(owner, "等孵化").getId();
        int speciesId = Integer.parseInt(scalar("SELECT id FROM pet_species WHERE name = '圓陸鯊'"));
        var worker = Executors.newSingleThreadExecutor();
        try (Connection hatching = openTestConnection(); Statement sql = hatching.createStatement()) {
            hatching.setAutoCommit(false);
            sql.executeUpdate("UPDATE pets SET stage = 'BABY', species_id = " + speciesId + " WHERE id = " + id);
            int hatchingPid;
            try (var row = sql.executeQuery("SELECT pg_backend_pid()")) {
                row.next();
                hatchingPid = row.getInt(1);
            }
            var feeding = worker.submit(() -> pets.feed(owner, id).pet());
            // 先確認餵食真的在等孵化那筆交易，再讓孵化完成。這樣測到的就是兩個視窗剛好撞在一起的情況。
            String blocked = "SELECT EXISTS (SELECT FROM pg_stat_activity WHERE "
                    + hatchingPid + " = ANY(pg_blocking_pids(pid)))";
            long deadline = System.nanoTime() + TimeUnit.SECONDS.toNanos(10);
            while (!"t".equals(scalar(blocked))) {
                assertTrue(System.nanoTime() < deadline, "餵食交易沒有進入等待狀態");
                Thread.sleep(20);
            }
            hatching.commit();
            Pet fed = feeding.get(10, TimeUnit.SECONDS);
            assertEquals(100, fed.getHunger());
            assertEquals("圓陸鯊", fed.getSpecies().getName());
        } finally {
            worker.shutdownNow();
        }
    }

    @Test
    void concurrentCreationProducesOneActiveEgg() throws Exception {
        int owner = owner("demo");
        var workers = Executors.newFixedThreadPool(2);
        var ready = new CountDownLatch(2);
        var start = new CountDownLatch(1);
        java.util.concurrent.Callable<Boolean> create = () -> {
            ready.countDown();
            if (!start.await(5, TimeUnit.SECONDS)) throw new AssertionError("Start timed out");
            try {
                pets.createEgg(owner, "一起建立");
                return true;
            } catch (IllegalStateException duplicate) {
                return false;
            }
        };
        try {
            var first = workers.submit(create);
            var second = workers.submit(create);
            assertTrue(ready.await(5, TimeUnit.SECONDS));
            start.countDown();
            assertNotEquals(first.get(10, TimeUnit.SECONDS), second.get(10, TimeUnit.SECONDS));
            assertEquals("1", scalar("SELECT count(*) FROM pets WHERE owner_id = " + owner));
        } finally {
            start.countDown();
            workers.shutdownNow();
        }
    }

    private int owner(String name) throws Exception {
        return Integer.parseInt(scalar("SELECT id FROM users WHERE username = '" + name + "'"));
    }

    private String snapshot(int id) throws Exception {
        return scalar("SELECT row_to_json(p)::text FROM pets p WHERE id = " + id);
    }
}
