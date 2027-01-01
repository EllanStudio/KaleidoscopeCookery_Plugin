package net.kaleidoscope.cookery.item.listener;

import net.kaleidoscope.cookery.item.ItemKeys;
import net.kaleidoscope.cookery.item.ItemMatch;
import net.kaleidoscope.cookery.util.RecipeUtils;
import net.kyori.adventure.text.Component;
import net.momirealms.craftengine.bukkit.item.BukkitItemManager;
import net.momirealms.craftengine.core.item.Item;
import net.momirealms.craftengine.core.util.Key;
import org.bukkit.NamespacedKey;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.inventory.ClickType;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.PlayerInventory;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.persistence.PersistentDataContainer;
import org.bukkit.persistence.PersistentDataType;

import java.util.ArrayList;
import java.util.List;

/** The binder stores actual written cards. A page change never consumes a card. */
public final class RecipeBinderListener implements Listener {
    private static final Key ID = Key.of("kaleidoscopecookery:recipe_binder");
    private static final NamespacedKey INDEX = key("page");
    private static final int CAPACITY = 32;

    private static NamespacedKey key(String name) {
        return new NamespacedKey("kaleidoscopecookery", "binder/" + name);
    }

    public static boolean isBinder(Item item) {
        return ItemMatch.is(item, ID);
    }

    private static boolean written(ItemStack stack) {
        return stack != null && !stack.getType().isAir() && stack.getAmount() == 1
                && ItemMatch.is(BukkitItemManager.instance().wrap(stack), ItemKeys.RECIPE_ITEM_HAS_RECIPE)
                && RecipeUtils.hasRecipe(stack);
    }

    private static int index(PersistentDataContainer data) {
        return Math.floorMod(data.getOrDefault(INDEX, PersistentDataType.INTEGER, 0), CAPACITY);
    }

    private static ItemStack page(PersistentDataContainer data, int slot) {
        byte[] bytes = data.get(key("card_" + slot), PersistentDataType.BYTE_ARRAY);
        if (bytes == null || bytes.length > 16384) return null;
        try {
            ItemStack card = ItemStack.deserializeBytes(bytes);
            return written(card) ? card : null;
        } catch (IllegalArgumentException | IllegalStateException unreadable) {
            return null;
        }
    }

    public static ItemStack selected(ItemStack binder) {
        var data = binder.getItemMeta().getPersistentDataContainer();
        return page(data, index(data));
    }

    private static int find(PersistentDataContainer data, int start, boolean occupied) {
        for (int i = 1; i <= CAPACITY; i++) {
            int next = (start + i) % CAPACITY;
            if (data.has(key("card_" + next)) == occupied) return next;
        }
        return -1;
    }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onClick(InventoryClickEvent event) {
        if (!(event.getClickedInventory() instanceof PlayerInventory)
                || (event.getClick() != ClickType.RIGHT && event.getClick() != ClickType.SHIFT_RIGHT)) return;
        ItemStack stack = event.getCurrentItem();
        if (stack == null || stack.getAmount() != 1 || !isBinder(BukkitItemManager.instance().wrap(stack))) return;
        ItemStack cursor = event.getCursor();
        boolean empty = cursor == null || cursor.getType().isAir();
        ItemMeta meta = stack.getItemMeta();
        var data = meta.getPersistentDataContainer();
        int current = index(data);
        int next;
        ItemStack returned = null;
        if (!empty) {
            if (!written(cursor)) return;
            next = find(data, current, false);
            event.setCancelled(true);
            if (next < 0) return;
            byte[] bytes = cursor.serializeAsBytes();
            if (bytes.length > 16384) return;
            data.set(key("card_" + next), PersistentDataType.BYTE_ARRAY, bytes);
        } else {
            next = find(data, current, true);
            if (next < 0) return;
            event.setCancelled(true);
            if (event.getClick() == ClickType.SHIFT_RIGHT) {
                returned = page(data, current);
                if (returned == null) return;
                data.remove(key("card_" + current));
                next = find(data, current, true);
            }
        }
        data.set(INDEX, PersistentDataType.INTEGER, Math.max(0, next));
        List<Component> lore = new ArrayList<>();
        lore.add(Component.translatable("tooltip.kaleidoscopecookery.binder"));
        if (next >= 0) {
            ItemStack card = page(data, next);
            if (card != null) {
                lore.add(Component.text("▸ " + (next + 1) + " / " + CAPACITY));
                List<Component> detail = card.getItemMeta().lore();
                if (detail != null) lore.addAll(detail);
            }
        }
        meta.lore(lore);
        ItemStack updated = stack.clone();
        if (!updated.setItemMeta(meta)) return;
        event.setCurrentItem(updated);
        event.getView().setCursor(returned);
    }
}
