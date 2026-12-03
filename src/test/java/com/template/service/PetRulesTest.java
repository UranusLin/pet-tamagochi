package com.template.service;

import com.template.model.Pet;
import com.template.model.PetSpecies;
import java.time.LocalDateTime;
import java.util.Random;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import static org.junit.jupiter.api.Assertions.*;

class PetRulesTest {
    private static final LocalDateTime START = LocalDateTime.of(2026, 1, 1, 10, 30);
    private static final PetSpecies SPECIES = new PetSpecies(1, "小火龍", "🔥", "COMMON");

    @ParameterizedTest
    @CsvSource({"0,COMMON", "69,COMMON", "70,RARE", "94,RARE", "95,LEGENDARY", "99,LEGENDARY"})
    void weightedRarityBoundaries(int roll, String expected) {
        assertEquals(expected, PetService.rollRarity(rolls(roll)));
    }

    @Test
    void decayUsesCompletedHoursAndPreservesUnusedMinutesAcrossChecks() {
        Pet pet = pet("BABY", 80, 80);
        assertEquals("", pet.applyOfflineDecay(START.minusHours(5), rolls()));
        assertEquals("", pet.applyOfflineDecay(START.plusMinutes(59), rolls()));
        pet.applyOfflineDecay(START.plusMinutes(91), rolls(99));
        assertEquals(75, pet.getHunger());
        assertEquals(77, pet.getMood());
        assertEquals(START.plusHours(1), pet.getLastInteractAt());
        pet.applyOfflineDecay(START.plusHours(2), rolls(99));
        assertEquals(70, pet.getHunger());
        assertEquals(74, pet.getMood());
    }

    @Test
    void randomEventsClampStatsAfterEachHour() {
        Pet pet = pet("BABY", 99, 6);
        pet.applyOfflineDecay(START.plusHours(3), rolls(9, 3, 24, 4, 25));
        assertEquals(95, pet.getHunger());
        assertEquals(0, pet.getMood());
        assertEquals("BABY", pet.getStage());
    }

    @Test
    void bothEmptyTriggersRunawayAndStopsSimulation() {
        Pet pet = pet("BABY", 5, 3);
        pet.applyOfflineDecay(START.plusHours(3), rolls(25));
        assertTrue(pet.isRunaway());
        assertEquals(0, pet.getHunger());
        assertEquals(0, pet.getMood());
        assertEquals("", pet.applyOfflineDecay(START.plusDays(5), rolls()));
    }

    @Test
    void dormantEggDoesNotDecay() {
        Pet pet = pet("EGG", 80, 80);
        assertEquals("", pet.applyOfflineDecay(START.plusYears(5), rolls()));
        assertTrue(pet.isEgg());
        assertEquals(80, pet.getHunger());
        assertEquals(80, pet.getMood());
    }

    @Test
    void veryLongAbsenceSimulatesAtMostOneWeekAndConsumesCompletedHours() {
        Pet pet = pet("BABY", 80, 80);
        int[] calls = {0};
        Random alwaysFindsFood = new Random() {
            @Override public int nextInt(int bound) {
                calls[0]++;
                return 0;
            }
        };
        LocalDateTime later = START.plusYears(10);
        pet.applyOfflineDecay(later.plusMinutes(15), alwaysFindsFood);
        assertEquals(168 * 2, calls[0]);
        assertEquals(later, pet.getLastInteractAt());
        assertEquals(100, pet.getHunger());
        assertEquals("", pet.applyOfflineDecay(later.plusMinutes(45), rolls()));
    }

    private static Pet pet(String stage, int hunger, int mood) {
        return new Pet(1, 1, stage.equals("EGG") ? null : SPECIES, "茶茶", stage, hunger, mood, START, START);
    }

    // 讓每次抽籤都照指定順序出現，像 69 和 70 剛好就在普通、稀有的分界上。
    private static Random rolls(int... values) {
        return new Random() {
            private int index;
            @Override public int nextInt(int bound) {
                assertTrue(index < values.length, "Unexpected random draw");
                int value = values[index++];
                assertTrue(value >= 0 && value < bound, "Invalid test roll for bound " + bound);
                return value;
            }
        };
    }
}
