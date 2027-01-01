package net.kaleidoscope.cookery.api.event;

import org.bukkit.entity.Player;
import org.bukkit.event.HandlerList;
import org.bukkit.event.player.PlayerEvent;

/**
 * Fired whenever a gameplay action is recorded through
 * {@link net.kaleidoscope.cookery.api.KaleidoscopeAdvancements#recordEvent(Player, String)},
 * e.g. {@code stir_fry_in_pot} or {@code lit_the_stove}. Lets other plugins observe cooking
 * gameplay without depending on UltimateAdvancementAPI. Informational only, not cancellable.
 */
public class KaleidoscopeGameplayEvent extends PlayerEvent {
    private static final HandlerList HANDLER_LIST = new HandlerList();
    private final String action;

    /**
     * @param who the player who performed the action
     * @param action the recorded action id
     */
    public KaleidoscopeGameplayEvent(Player who, String action) {
        super(who);
        this.action = action;
    }

    /**
     * @return the recorded action id, e.g. {@code stir_fry_in_pot}
     */
    public String action() {
        return this.action;
    }

    @Override
    public HandlerList getHandlers() {
        return HANDLER_LIST;
    }

    public static HandlerList getHandlerList() {
        return HANDLER_LIST;
    }
}
