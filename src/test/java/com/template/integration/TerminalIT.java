package com.template.integration;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.concurrent.TimeUnit;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import static org.junit.jupiter.api.Assertions.*;

class TerminalIT extends PostgresFixture {
    @TempDir Path outputDir;

    @Test
    void registrationCareRestartRenameHistoryAndConfirmedDeletion() throws Exception {
        String first = run("2", "student", "classroom", "1", "student", "classroom", "7", "阿福",
                "1", "1", "2", "3", "4", "福寶", "6", "0", "0");
        assertTrue(first.contains("福寶"), first);
        assertEquals("福寶", scalar("SELECT name FROM pets"));
        assertEquals("ADULT", scalar("SELECT stage FROM pets"));
        assertEquals("HATCH,FEED,BATHE,PLAY",
                scalar("SELECT string_agg(action, ',' ORDER BY id) FROM interaction_logs"));

        // Earlier schemas permit NULL timestamps. A readable history still includes the old entry.
        execute("INSERT INTO interaction_logs (pet_id, action, note, created_at) "
                + "SELECT id, 'PLAY', '舊版紀錄', NULL FROM pets");
        String restart = run("1", "student", "classroom", "6", "5", "名字打錯", "0", "0");
        assertTrue(restart.contains("福寶"), restart);
        assertTrue(restart.contains("舊版紀錄"), restart);
        assertEquals("1", scalar("SELECT count(*) FROM pets"));
        assertEquals("5", scalar("SELECT count(*) FROM interaction_logs"));

        run("1", "student", "classroom", "5", "福寶", "0", "0");
        assertEquals("0", scalar("SELECT count(*) FROM pets"));
        assertEquals("0", scalar("SELECT count(*) FROM interaction_logs"));
    }

    @Test
    void legacyUnnamedRunawayCanBeDeletedOnlyWithItsDisplayedId() throws Exception {
        run("2", "legacy", "classroom", "0");
        execute("INSERT INTO pets (owner_id, name, stage) SELECT id, '', 'RUNAWAY' FROM users");
        String token = "#" + scalar("SELECT id FROM pets");
        String canceled = run("1", "legacy", "classroom", "5", "", "0", "0");
        assertTrue(canceled.contains("輸入「" + token + "」"), canceled);
        assertEquals("1", scalar("SELECT count(*) FROM pets"));
        run("1", "legacy", "classroom", "5", token, "0", "0");
        assertEquals("0", scalar("SELECT count(*) FROM pets"));
    }

    @Test
    void eofAtNestedPromptsExitsCleanlyWithoutPartialWrites() throws Exception {
        run();
        run("2", "abandoned");
        assertEquals("0", scalar("SELECT count(*) FROM users"));
        run("2", "demo", "demo", "1", "demo", "demo", "7");
        assertEquals("0", scalar("SELECT count(*) FROM pets"));
        run("1", "demo", "demo", "7", "阿福", "5");
        assertEquals("阿福", scalar("SELECT name FROM pets"));
    }

    private String run(String... lines) throws Exception {
        String java = Path.of(System.getProperty("java.home"), "bin", "java").toString();
        String classpath = System.getProperty("surefire.test.class.path", System.getProperty("java.class.path"));
        Path output = Files.createTempFile(outputDir, "cli-", ".txt");
        ProcessBuilder launch = new ProcessBuilder(java, "-Dfile.encoding=UTF-8", "-cp", classpath, "com.template.Main");
        launch.environment().put("PET_DB_URL", testUrl);
        Process process = launch.redirectErrorStream(true).redirectOutput(output.toFile()).start();
        try {
            try (var input = process.getOutputStream()) {
                if (lines.length > 0) {
                    input.write((String.join("\n", lines) + "\n").getBytes(StandardCharsets.UTF_8));
                }
            }
            assertTrue(process.waitFor(10, TimeUnit.SECONDS), "CLI did not exit after input closed");
            String transcript = Files.readString(output);
            assertEquals(0, process.exitValue(), transcript);
            assertFalse(transcript.contains("Exception"), transcript);
            assertTrue(transcript.contains("登入"), transcript);
            return transcript;
        } finally {
            if (process.isAlive()) process.destroyForcibly();
        }
    }
}
