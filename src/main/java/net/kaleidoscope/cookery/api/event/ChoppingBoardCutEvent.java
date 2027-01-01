package net.kaleidoscope.cookery.api.event;

import org.bukkit.Location;
import org.bukkit.entity.Player;
import org.bukkit.event.Cancellable;
import org.bukkit.event.Event;
import org.bukkit.event.HandlerList;
import org.jetbrains.annotations.Nullable;

/** One cut attempt. Automated actions have a null player. Counts are one-based. */
public abstract class ChoppingBoardCutEvent extends Event {
    private final Player player;
    private final Location location;
    private final int count;

    private ChoppingBoardCutEvent(@Nullable Player player, Location location, int count) {
        this.player = player;
        this.location = location.clone();
        this.count = count;
    }

    public @Nullable Player player() { return player; }
    public Location location() { return location.clone(); }
    public int count() { return count; }

    public static final class Pre extends ChoppingBoardCutEvent implements Cancellable {
        private static final HandlerList HANDLERS = new HandlerList();
        private boolean cancelled;

        public Pre(@Nullable Player player, Location location, int count) {
            super(player, location, count);
        }

        @Override public boolean isCancelled() { return cancelled; }
        @Override public void setCancelled(boolean value) { cancelled = value; }
        @Override public HandlerList getHandlers() { return HANDLERS; }
        public static HandlerList getHandlerList() { return HANDLERS; }
    }

    public static final class Post extends ChoppingBoardCutEvent {
        private static final HandlerList HANDLERS = new HandlerList();

        public Post(@Nullable Player player, Location location, int count) {
            super(player, location, count);
        }

        @Override public HandlerList getHandlers() { return HANDLERS; }
        public static HandlerList getHandlerList() { return HANDLERS; }
    }
}
