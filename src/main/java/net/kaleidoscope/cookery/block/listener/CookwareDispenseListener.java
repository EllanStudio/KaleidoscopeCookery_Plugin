package net.kaleidoscope.cookery.block.listener;

import net.kaleidoscope.cookery.block.entity.ApplianceAutomation;
import net.kaleidoscope.cookery.block.entity.PotController;
import net.kaleidoscope.cookery.block.entity.StockpotController;
import net.kaleidoscope.cookery.item.FruitSkewer;
import net.kaleidoscope.cookery.item.ItemKeys;
import net.kaleidoscope.cookery.item.KitchenShovel;
import net.kaleidoscope.cookery.recipe.SoupBaseRegistry;
import net.kaleidoscope.cookery.util.FoliaUtil;
import net.kaleidoscope.cookery.util.InventoryUtils;
import net.momirealms.craftengine.bukkit.item.BukkitItemManager;
import net.momirealms.craftengine.bukkit.util.ItemStackUtils;
import net.momirealms.craftengine.core.block.entity.BlockEntity;
import net.momirealms.craftengine.core.item.Item;
import net.momirealms.craftengine.core.util.Key;
import org.bukkit.Material;
import org.bukkit.block.Block;
import org.bukkit.block.BlockFace;
import org.bukkit.block.Dispenser;
import org.bukkit.block.data.Directional;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.block.BlockDispenseEvent;
import org.bukkit.inventory.ItemStack;

public final class CookwareDispenseListener implements Listener {
    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onDispense(BlockDispenseEvent event) {
        Block source = event.getBlock();
        if (!ApplianceAutomation.enabled() || source.getType() != Material.DISPENSER) return;
        BlockFace face = ((Directional) source.getBlockData()).getFacing();
        Block target = source.getRelative(face);
        BlockEntity be = ApplianceAutomation.entity(target);
        if (be == null) return;
        PotController pot = be.controller.get(PotController.class, 0);
        StockpotController soup = be.controller.get(StockpotController.class, 0);
        if (pot == null && soup == null) return;
        ItemStack expected = event.getItem().clone();
        Item item = BukkitItemManager.instance().wrap(expected);
        if (!matches(pot, soup, item)) return;
        event.setCancelled(true);
        // Bukkit restores the dispensed item after a cancelled event. Wait for that transaction.
        FoliaUtil.runLater(() -> {
            if (!ApplianceAutomation.local(source) || source.getType() != Material.DISPENSER
                    || ((Directional) source.getBlockData()).getFacing() != face
                    || ApplianceAutomation.entity(target) != be) return;
            Block output = target.getRelative(face);
            if (!ApplianceAutomation.local(output)) return;
            var inventory = ((Dispenser) source.getState(false)).getInventory();
            for (int i = 0; i < inventory.getSize(); i++) {
                ItemStack stack = inventory.getItem(i);
                if (stack == null || stack.getAmount() < 1 || !stack.isSimilar(expected)) continue;
                Item one = BukkitItemManager.instance().wrap(stack).copyWithCount(1);
                if (!matches(pot, soup, one)) return;
                Item result;
                boolean consume = true;
                if (pot != null) {
                    result = pot.peekResult();
                    if (result.isEmpty()) return;
                    consume = pot.resultCarrier() != null;
                    pot.consumeResult(1);
                } else if (SoupBaseRegistry.instance().isSoupBase(one.id())) {
                    result = InventoryUtils.createOrEmpty(ItemKeys.BUCKET);
                    if (result.isEmpty() || !soup.addSoupBase(one.id(), true)) return;
                } else if (one.id().equals(ItemKeys.STOCKPOT_LID)) {
                    if (!soup.dispenseLid(one)) return;
                    result = Item.empty();
                } else {
                    result = soup.peekResult();
                    if (result.isEmpty()) return;
                    if (result.id().equals(FruitSkewer.SYRUP)) {
                        Key candied = FruitSkewer.candied(one.id());
                        if (candied == null) return;
                        result = InventoryUtils.createOrEmpty(candied);
                    }
                    if (result.isEmpty() || soup.takeOutResult().isEmpty()) return;
                }
                if (consume) {
                    stack.setAmount(stack.getAmount() - 1);
                    inventory.setItem(i, stack);
                }
                if (!result.isEmpty()) output.getWorld().dropItem(output.getLocation().add(0.5, 0.5, 0.5),
                        ItemStackUtils.getBukkitStack(result));
                return;
            }
        }, 1L, source.getLocation());
    }

    private static boolean matches(PotController pot, StockpotController soup, Item item) {
        if (pot != null) {
            return pot.resultCarrier() == null ? KitchenShovel.is(item, ItemKeys.KITCHEN_SHOVEL)
                    : pot.resultCarrier().equals(item.id());
        }
        if (SoupBaseRegistry.instance().isSoupBase(item.id()) || item.id().equals(ItemKeys.STOCKPOT_LID)) return true;
        Item preview = soup.peekResult();
        if (preview.isEmpty()) return false;
        return preview.id().equals(FruitSkewer.SYRUP) ? FruitSkewer.candied(item.id()) != null
                : item.id().equals(soup.resultCarrier());
    }
}
