package net.kaleidoscope.cookery.block.entity;

import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class RedstonePulseTest {
    @Test void chunkReloadAndHeldSignalDoNotDuplicateWork() {
        RedstonePulse pulse = new RedstonePulse();
        assertFalse(pulse.sample(true));
        assertFalse(pulse.sample(true));
        assertFalse(pulse.sample(false));
        assertTrue(pulse.sample(true));
        assertFalse(pulse.sample(true));
    }

    @Test void eachNewEdgeCountsExactlyOnce() {
        RedstonePulse pulse = new RedstonePulse();
        for (int i = 0; i < 10; i++) {
            assertFalse(pulse.sample(false));
            assertTrue(pulse.sample(true));
        }
    }
}
