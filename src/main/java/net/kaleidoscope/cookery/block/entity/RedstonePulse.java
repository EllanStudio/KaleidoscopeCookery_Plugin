package net.kaleidoscope.cookery.block.entity;

/** A device loaded under constant power must wait for a fresh rising edge. */
final class RedstonePulse {
    private boolean sampled;
    private boolean powered;

    boolean sample(boolean current) {
        boolean rising = sampled && current && !powered;
        sampled = true;
        powered = current;
        return rising;
    }
}
