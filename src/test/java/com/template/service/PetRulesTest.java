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

    @Test
    void eggAgeDoesNotCountTowardBabysFirst24Hours() {
        Pet pet = pet("EGG", 80, 80);
        LocalDateTime hatchTime = START.plusDays(10);
        pet.hatch(SPECIES, hatchTime);
        pet.feed(hatchTime);
        pet.play(hatchTime);
        LocalDateTime almostReady = hatchTime.plusHours(24).minusNanos(1);
        pet.play(almostReady);
        assertEquals("BABY", pet.getStage());
        assertEquals(hatchTime, pet.getStageStartedAt());
        assertEquals(1, pet.growthGoal(almostReady).remainingMinutes());

        LocalDateTime ready = hatchTime.plusHours(24);
        assertEquals(0, pet.growthGoal(ready).remainingMinutes());
        pet.bathe(ready);
        assertEquals("CHILD", pet.getStage());
        assertEquals(ready, pet.getStageStartedAt());
    }

    @Test
    void childNeeds48HoursFromTheCareThatActuallyPromotedIt() {
        Pet pet = pet("BABY", 100, 100);
        LocalDateTime promotion = START.plusDays(10);
        pet.feed(promotion);
        pet.play(promotion);
        assertEquals("CHILD", pet.getStage());
        assertEquals(promotion, pet.getStageStartedAt());
        assertEquals(48 * 60, pet.growthGoal(promotion).remainingMinutes());

        LocalDateTime almostReady = promotion.plusHours(48).minusNanos(1);
        pet.bathe(almostReady);
        assertEquals("CHILD", pet.getStage());
        assertEquals(1, pet.growthGoal(almostReady).remainingMinutes());
        pet.feed(promotion.plusHours(48));
        assertEquals("ADULT", pet.getStage());
        assertEquals(promotion.plusHours(48), pet.getStageStartedAt());
        assertNull(pet.growthGoal(promotion.plusHours(48)));
    }

    @ParameterizedTest
    @CsvSource({"BABY,24,90,CHILD", "CHILD,48,100,ADULT"})
    void oldEnoughPetMustMeetBothStatThresholds(String stage, int hours, int threshold, String nextStage) {
        LocalDateTime ready = START.plusHours(hours);
        Pet justEnough = pet(stage, threshold - 20, threshold);
        justEnough.feed(ready);
        assertEquals(threshold, justEnough.getHunger());
        assertEquals(threshold, justEnough.getMood());
        assertEquals(nextStage, justEnough.getStage());

        Pet hungry = pet(stage, threshold - 1, threshold);
        hungry.play(ready);
        assertEquals(stage, hungry.getStage());
        hungry.feed(ready);
        assertEquals(nextStage, hungry.getStage());

        Pet lonely = pet(stage, threshold, threshold - 1);
        lonely.feed(ready);
        assertEquals(stage, lonely.getStage());
        lonely.play(ready);
        assertEquals(nextStage, lonely.getStage());
    }

    private static Pet pet(String stage, int hunger, int mood) {
        return new Pet(1, 1, stage.equals("EGG") ? null : SPECIES, "茶茶", stage, hunger, mood,
                START, START, START);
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
