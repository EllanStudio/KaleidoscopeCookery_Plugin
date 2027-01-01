package net.kaleidoscope.cookery.block.behavior;

import net.kaleidoscope.cookery.block.entity.KitchenShelfController;
import net.kaleidoscope.cookery.item.listener.RecipeBinderListener;
import net.kaleidoscope.cookery.util.InteractGuard;
import net.kaleidoscope.cookery.util.InventoryUtils;
import net.kaleidoscope.cookery.util.RecipeUtils;
import net.momirealms.craftengine.bukkit.block.behavior.BukkitBlockBehavior;
import net.momirealms.craftengine.bukkit.util.ItemStackUtils;
import net.momirealms.craftengine.core.block.BlockDefinition;
import net.momirealms.craftengine.core.block.ImmutableBlockState;
import net.momirealms.craftengine.core.block.behavior.BlockBehaviorFactory;
import net.momirealms.craftengine.core.block.behavior.EntityBlock;
import net.momirealms.craftengine.core.block.entity.BlockEntity;
import net.momirealms.craftengine.core.block.entity.BlockEntityController;
import net.momirealms.craftengine.core.block.property.Property;
import net.momirealms.craftengine.core.entity.player.InteractionHand;
import net.momirealms.craftengine.core.entity.player.InteractionResult;
import net.momirealms.craftengine.core.util.Direction;
import net.momirealms.craftengine.core.world.context.UseOnContext;
import org.bukkit.persistence.PersistentDataType;

import java.util.HashSet;

public final class KitchenShelfBehavior extends BukkitBlockBehavior implements EntityBlock {
    public static final BlockBehaviorFactory<KitchenShelfBehavior> FACTORY =
            (block, section) -> new KitchenShelfBehavior(block);
    private final Property<Direction> facing;
    private int controllerId;

    private KitchenShelfBehavior(BlockDefinition block) {
        super(block);
        facing = BlockBehaviorFactory.getOptionalProperty(block, "facing", Direction.class);
    }

    @Override public void initControllerId(int id) { controllerId = id; }

    @Override
    public BlockEntityController createBlockEntityController(BlockEntity entity) {
        return new KitchenShelfController(entity, facing);
    }

    @Override
    public InteractionResult useOnBlock(UseOnContext context, ImmutableBlockState state) {
        var player = context.getPlayer();
        var pos = context.getClickedPos();
        if (player == null || context.getHand() != InteractionHand.MAIN_HAND
                || !InteractGuard.canInteract(player, context.getLevel(), pos)) return InteractionResult.PASS;
        BlockEntity be = context.getLevel().storageWorld().getBlockEntityAtIfLoaded(pos);
        var shelf = be == null ? null : be.controller.get(KitchenShelfController.class, controllerId);
        if (shelf == null) return InteractionResult.PASS;
        var held = player.getItemInHand(context.getHand());
        if (held.isEmpty()) {
            var taken = shelf.take(player.isSecondaryUseActive());
            if (taken.isEmpty()) return InteractionResult.PASS;
            InventoryUtils.giveOrHold(player, context.getHand(), taken);
        } else {
            var card = ItemStackUtils.getBukkitStack(held);
            if (RecipeBinderListener.isBinder(held)) {
                card = RecipeBinderListener.selected(card);
                if (card == null) return InteractionResult.SUCCESS_AND_CANCEL;
            }
            if (RecipeUtils.hasRecipe(card)) {
                var data = card.getItemMeta().getPersistentDataContainer();
                String ids = data.getOrDefault(RecipeUtils.RECIPE_INGREDIENTS_KEY, PersistentDataType.STRING, "");
                if (!ids.isBlank() && ids.length() <= 2048) {
                    var needed = new HashSet<>(java.util.Arrays.asList(ids.split(",", 10)));
                    shelf.dispenseRow((org.bukkit.entity.Player) player.platformPlayer(), needed);
                }
            } else {
                int accepted = shelf.store(held);
                if (accepted == 0) return InteractionResult.PASS;
                InventoryUtils.shrinkHeld(player, held, accepted);
            }
        }
        player.swingHand(context.getHand());
        return InteractionResult.SUCCESS_AND_CANCEL;
    }
}
