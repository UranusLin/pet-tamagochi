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
        Pet child = pets.bathe(owner, id).pet();
        assertEquals(90, child.getMood());
        assertEquals("CHILD", child.getStage());
        Pet adult = pets.play(owner, id).pet();
        assertEquals(100, adult.getMood());
        assertEquals("ADULT", adult.getStage());
        assertTrue(pets.recentHistory(owner, id).get(0).note().contains("ADULT"));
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
        // Existing HATCH is valid. SYSTEM_DECAY may be inserted before FEED fails.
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
            // 等第二個連線真的被第一個擋住，再放行，才能驗到這個先後順序。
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
