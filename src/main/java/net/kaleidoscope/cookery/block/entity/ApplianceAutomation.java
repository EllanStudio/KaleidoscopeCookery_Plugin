package net.kaleidoscope.cookery.block.entity;

import net.kaleidoscope.cookery.util.FoliaUtil;
import net.momirealms.craftengine.bukkit.api.BukkitAdaptor;
import net.momirealms.craftengine.bukkit.item.BukkitItemManager;
import net.momirealms.craftengine.bukkit.util.BlockStateUtils;
import net.momirealms.craftengine.bukkit.util.ItemStackUtils;
import net.momirealms.craftengine.bukkit.util.LocationUtils;
import net.momirealms.craftengine.core.block.entity.BlockEntity;
import net.momirealms.craftengine.core.item.Item;
import net.momirealms.craftengine.core.util.ItemUtils;
import net.momirealms.craftengine.core.world.BlockPos;
import net.momirealms.craftengine.proxy.minecraft.world.level.LevelProxy;
import org.bukkit.Material;
import org.bukkit.World;
import org.bukkit.block.Block;
import org.bukkit.block.BlockFace;
import org.bukkit.block.Hopper;
import org.bukkit.block.data.Directional;
import org.bukkit.inventory.ItemStack;
import org.bukkit.util.BoundingBox;

/** Called only by synchronous CE block entity tickers on their owning region. */
public final class ApplianceAutomation {
    private static volatile boolean enabled;
    private static final BlockFace[] INPUTS = {BlockFace.UP, BlockFace.NORTH, BlockFace.EAST,
            BlockFace.SOUTH, BlockFace.WEST};

    public interface Device {
        int signal();
        boolean accept(Item one);
        default void pulse(Block block) {}
    }

    private int lastSignal = -1;
    private Boolean powered;

    public static void configure(boolean active) {
        enabled = active;
    }

    public static boolean enabled() {
        return enabled;
    }

    public static boolean local(Block block) {
        return block.getWorld().isChunkLoaded(block.getX() >> 4, block.getZ() >> 4)
                && (!FoliaUtil.isFolia() || org.bukkit.Bukkit.isOwnedByCurrentRegion(block));
    }

    public static BlockEntity entity(Block block) {
        if (!local(block)) return null;
        var world = BukkitAdaptor.adapt(block.getWorld()).storageWorld();
        return world == null ? null : world.getBlockEntityAtIfLoaded(
                new BlockPos(block.getX(), block.getY(), block.getZ()));
    }

    public static int comparator(Object[] args, Class<? extends Device> type, int order) {
        if (!enabled || !LevelProxy.CLASS.isInstance(args[1])) return 0;
        var world = BukkitAdaptor.adapt(LevelProxy.INSTANCE.getWorld(args[1])).storageWorld();
        if (world == null) return 0;
        BlockEntity be = world.getBlockEntityAtIfLoaded(LocationUtils.fromBlockPos(args[2]));
        Device device = be == null ? null : be.controller.get(type, order);
        return device == null ? 0 : device.signal();
    }

    public void tick(BlockEntity be, Device device) {
        if (!enabled || be.world == null) return;
        World world = (World) be.world.world().platformWorld();
        Block block = world.getBlockAt(be.pos.x(), be.pos.y(), be.pos.z());
        if (!(device instanceof FruitBasketController)) {
            boolean now = block.isBlockPowered() || block.isBlockIndirectlyPowered();
            boolean rising = Boolean.FALSE.equals(powered) && now;
            powered = now;
            if (rising) device.pulse(block);
        }
        if (((world.getGameTime() + block.getX() * 3L + block.getZ()) & 7) == 0) {
            if (!pull(block, device)) collect(block, device);
            if (device instanceof FruitBasketController basket) eject(block, basket);
        }
        int signal = device.signal();
        if (signal != lastSignal) {
            lastSignal = signal;
            LevelProxy.INSTANCE.updateNeighbourForOutputSignal(be.world.world().minecraftWorld(),
                    LocationUtils.toBlockPos(be.pos), BlockStateUtils.getBlockOwner(be.blockState.customBlockState().minecraftState()));
        }
    }

    private static boolean hopper(Block block) {
        return local(block) && block.getType() == Material.HOPPER
                && block.getBlockData() instanceof org.bukkit.block.data.type.Hopper data && data.isEnabled();
    }

    private static boolean pull(Block block, Device device) {
        for (BlockFace face : INPUTS) {
            Block adjacent = block.getRelative(face);
            if (!hopper(adjacent) || ((Directional) adjacent.getBlockData()).getFacing() != face.getOppositeFace()) continue;
            var inventory = ((Hopper) adjacent.getState(false)).getInventory();
            for (int i = 0; i < inventory.getSize(); i++) {
                ItemStack stack = inventory.getItem(i);
                if (stack == null || stack.getType().isAir()) continue;
                Item one = BukkitItemManager.instance().wrap(stack).copyWithCount(1);
                if (!device.accept(one)) continue;
                stack.setAmount(stack.getAmount() - 1);
                inventory.setItem(i, stack);
                return true;
            }
        }
        return false;
    }

    private static void collect(Block block, Device device) {
        var area = new BoundingBox(block.getX(), block.getY() + 0.4, block.getZ(),
                block.getX() + 1, block.getY() + 1.25, block.getZ() + 1);
        for (var entity : block.getWorld().getNearbyEntities(area)) {
            if (!(entity instanceof org.bukkit.entity.Item drop) || !drop.isValid() || drop.getOwner() != null
                    || (FoliaUtil.isFolia() && !org.bukkit.Bukkit.isOwnedByCurrentRegion(drop))) continue;
            ItemStack stack = drop.getItemStack();
            if (!device.accept(BukkitItemManager.instance().wrap(stack).copyWithCount(1))) continue;
            if (stack.getAmount() <= 1) drop.remove();
            else {
                stack.setAmount(stack.getAmount() - 1);
                drop.setItemStack(stack);
            }
            return;
        }
    }

    private static void eject(Block block, FruitBasketController basket) {
        Block below = block.getRelative(BlockFace.DOWN);
        if (!hopper(below)) return;
        Item one = basket.peekOne();
        if (ItemUtils.isEmpty(one)) return;
        var target = ((Hopper) below.getState(false)).getInventory();
        if (target.addItem(ItemStackUtils.getBukkitStack(one)).isEmpty()) basket.consumeOne();
    }
}
