package net.kaleidoscope.cookery.block.entity;

import net.kaleidoscope.cookery.util.BlockEntityNbt;
import net.kaleidoscope.cookery.util.BlockStates;
import net.kaleidoscope.cookery.util.DropUtils;
import net.kaleidoscope.cookery.util.InteractGuard;
import net.momirealms.craftengine.bukkit.util.ItemStackUtils;
import net.momirealms.craftengine.core.block.ImmutableBlockState;
import net.momirealms.craftengine.core.block.entity.BlockEntity;
import net.momirealms.craftengine.core.block.entity.BlockEntityController;
import net.momirealms.craftengine.core.block.entity.tick.BlockEntityTicker;
import net.momirealms.craftengine.core.block.property.Property;
import net.momirealms.craftengine.core.item.Item;
import net.momirealms.craftengine.core.util.Direction;
import net.momirealms.craftengine.core.world.CEWorld;
import net.momirealms.craftengine.libraries.nbt.CompoundTag;
import org.bukkit.World;
import org.bukkit.block.Block;
import org.bukkit.block.BlockFace;
import org.bukkit.entity.Player;

import java.util.Set;

public final class KitchenShelfController extends BlockEntityController {
    private static final String DATA = "kaleidoscopecookery:kitchen_shelf";
    private final Property<Direction> facing;
    private Item stored = Item.empty();
    private Boolean powered;

    public KitchenShelfController(BlockEntity entity, Property<Direction> facing) {
        super(entity);
        this.facing = facing;
    }

    public int store(Item held) {
        if (held.isEmpty() || (!stored.isEmpty() && !stored.isSimilar(held))) return 0;
        int before = stored.isEmpty() ? 0 : stored.count();
        int count = Math.min(held.count(), held.maxStackSize() - before);
        if (count <= 0) return 0;
        stored = held.copyWithCount(before + count);
        blockEntity.world.blockEntityChanged(blockEntity.pos);
        return count;
    }

    public Item take(boolean all) {
        if (stored.isEmpty()) return Item.empty();
        int amount = all ? stored.count() : 1;
        Item result = stored.copyWithCount(amount);
        stored = stored.count() == amount ? Item.empty() : stored.copyWithCount(stored.count() - amount);
        blockEntity.world.blockEntityChanged(blockEntity.pos);
        return result;
    }

    private Block block() {
        var pos = blockEntity.pos;
        return ((World) blockEntity.world.world().platformWorld()).getBlockAt(pos.x(), pos.y(), pos.z());
    }

    private BlockFace front() {
        return BlockFace.valueOf(BlockStates.value(blockEntity.blockState, facing, Direction.NORTH).name());
    }

    public void dispenseRow(Player player, Set<String> needed) {
        Block center = block();
        BlockFace forward = front();
        BlockFace axis = forward.getModX() == 0 ? BlockFace.EAST : BlockFace.SOUTH;
        dispenseIfMatching(player, needed);
        for (BlockFace side : new BlockFace[]{axis, axis.getOppositeFace()}) {
            for (int i = 1; i <= 32; i++) {
                var next = ApplianceAutomation.entity(center.getRelative(side, i));
                var other = next == null ? null : next.controller.get(KitchenShelfController.class, 0);
                if (other == null || other.front() != forward) break;
                other.dispenseIfMatching(player, needed);
            }
        }
    }

    private void dispenseIfMatching(Player player, Set<String> needed) {
        if (!stored.isEmpty() && needed.contains(stored.id().asString())
                && InteractGuard.canInteract(player, block().getLocation())) dispense();
    }

    private void dispense() {
        Block output = block().getRelative(front());
        if (stored.isEmpty() || !ApplianceAutomation.local(output)) return;
        var drop = output.getWorld().dropItem(output.getLocation().add(0.5, 0.5, 0.5),
                ItemStackUtils.getBukkitStack(take(false)));
        drop.setVelocity(front().getDirection().multiply(0.18));
    }

    @Override
    public <C extends BlockEntityController> BlockEntityTicker<C> createBlockEntityTicker(CEWorld world, ImmutableBlockState state) {
        if (!ApplianceAutomation.enabled()) return null;
        return createTickerHelper((w, pos, current, controller) -> {
            Block here = block();
            boolean now = here.isBlockPowered() || here.isBlockIndirectlyPowered();
            if (now && Boolean.FALSE.equals(powered)) dispense();
            powered = now;
        });
    }

    @Override public void saveCustomData(CompoundTag tag) {
        var data = BlockEntityNbt.newData();
        BlockEntityNbt.putItem(data, "item", stored);
        tag.put(DATA, data);
    }

    @Override public void loadCustomData(CompoundTag tag) {
        var data = tag.getCompound(DATA);
        stored = data == null ? Item.empty() : BlockEntityNbt.getItem(data, "item", BlockEntityNbt.dataVersion(data));
    }

    @Override public void onRemove() {
        DropUtils.dropOnRemove(blockEntity, stored);
        stored = Item.empty();
    }
}
