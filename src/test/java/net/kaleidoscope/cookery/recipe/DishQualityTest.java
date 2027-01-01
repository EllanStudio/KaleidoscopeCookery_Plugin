package net.kaleidoscope.cookery.recipe;

import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.assertEquals;

class DishQualityTest {
    @Test void quantityIsCappedAndDoesNotOverflow() {
        assertEquals(6, DishQuality.SUPERB.servings(2, 64));
        assertEquals(4, DishQuality.EXCELLENT.servings(2, 64));
        assertEquals(2, DishQuality.STANDARD.servings(2, 64));
        assertEquals(2, DishQuality.POOR.servings(2, 64));
        assertEquals(9, DishQuality.SUPERB.servings(4, 9));
        assertEquals(16, DishQuality.SUPERB.servings(Integer.MAX_VALUE, 16));
    }

    @Test void oldRatiosAndThresholdsStayStable() {
        assertEquals(1.2, DishQuality.of(0.95).ratio());
        assertEquals(0.9, DishQuality.of(0.82).ratio());
        assertEquals(0.6, DishQuality.of(0.55).ratio());
        assertEquals(0.3, DishQuality.of(0.54).ratio());
    }
}
