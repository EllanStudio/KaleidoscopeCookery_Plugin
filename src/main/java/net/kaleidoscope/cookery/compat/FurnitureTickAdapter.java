package net.kaleidoscope.cookery.compat;

import net.momirealms.craftengine.core.entity.furniture.Furniture;
import net.momirealms.craftengine.core.entity.furniture.behavior.FurnitureController;
import net.momirealms.craftengine.core.entity.furniture.tick.FurnitureTicker;

/** Both erased SAM descriptors are needed. A lambda would implement only the compile-time one. */
public record FurnitureTickAdapter(Runnable action) implements FurnitureTicker {
    @Override
    public void tick() {
        action.run();
    }

    // CE 26.9.2 supplies the furniture and controller. The bound action already owns both.
    public void tick(Furniture furniture, FurnitureController controller) {
        tick();
    }
}
