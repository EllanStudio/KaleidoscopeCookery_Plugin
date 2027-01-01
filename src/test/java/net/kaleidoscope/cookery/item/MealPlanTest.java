package net.kaleidoscope.cookery.item;

import java.util.List;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.assertArrayEquals;

class MealPlanTest {
    private static final MealPlan.Slot FOOD = new MealPlan.Slot(5, 4, false);
    private static final MealPlan.Slot POTION = new MealPlan.Slot(2, 0, true);

    @Test void fullSkipsFoodAndDrinksOne() {
        assertArrayEquals(new int[]{0, 1, 0}, MealPlan.select(20, List.of(FOOD, POTION, POTION)));
        assertArrayEquals(new int[]{0}, MealPlan.select(20, List.of(FOOD)));
    }

    @Test void stopImmediatelyWhenFull() {
        assertArrayEquals(new int[]{1, 2, 0}, MealPlan.select(13, List.of(POTION, FOOD, POTION)));
        assertArrayEquals(new int[]{1, 0}, MealPlan.select(16, List.of(FOOD, POTION)));
    }

    @Test void insufficientFoodAndEmptySlots() {
        assertArrayEquals(new int[]{0, 1, 1}, MealPlan.select(2, List.of(
                new MealPlan.Slot(0, 5, false), new MealPlan.Slot(1, 2, false), POTION)));
        assertArrayEquals(new int[0], MealPlan.select(0, List.of()));
    }
}
