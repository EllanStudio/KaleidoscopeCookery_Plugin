package net.kaleidoscope.cookery.item.listener;

import net.kaleidoscope.cookery.item.ItemKeys;
import net.momirealms.craftengine.bukkit.item.BukkitItemManager;
import net.momirealms.craftengine.core.item.Item;
import net.momirealms.craftengine.core.util.ItemUtils;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.Sound;
import org.bukkit.entity.Ageable;
import org.bukkit.entity.EntityType;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.entity.Projectile;
import org.bukkit.entity.Zombie;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.block.BlockDropItemEvent;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.event.entity.EntityDeathEvent;
import org.bukkit.event.player.PlayerItemConsumeEvent;
import org.bukkit.inventory.ItemStack;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.potion.PotionEffect;
import org.bukkit.potion.PotionEffectType;

import java.util.concurrent.ThreadLocalRandom;

/** Vanilla-client equivalents. Only custom Cookery foods start a timed effect. */
public final class CookeryEffects implements Listener {
    private static final NamespacedKey VITALITY = key("vitality");
    private static final NamespacedKey SMELTING = key("instant_smelting");
    private static final NamespacedKey DODGE = key("projectile_dodge");
    private static final NamespacedKey HINDER = key("hinder");
    private static volatile boolean enabled;

    private static NamespacedKey key(String name) {
        return new NamespacedKey(ItemKeys.NAMESPACE, "effect/" + name);
    }

    public static void configure(boolean active) {
        enabled = active;
    }

    private static long remaining(Player player, NamespacedKey key) {
        if (!enabled) return 0;
        var data = player.getPersistentDataContainer();
        long end = data.getOrDefault(key, PersistentDataType.LONG, 0L);
        if (end == 0) return 0;
        long left = end - System.currentTimeMillis();
        if (left <= 0) data.remove(key);
        return Math.max(0, left);
    }

    private static void grant(Player player, NamespacedKey key, int seconds) {
        if (remaining(player, key) >= seconds * 1000L) return;
        player.getPersistentDataContainer().set(key, PersistentDataType.LONG, System.currentTimeMillis() + seconds * 1000L);
        player.sendActionBar(net.kyori.adventure.text.Component.translatable(
                "effect.kaleidoscopecookery." + key.getKey().substring("effect/".length()) + ".description"));
    }

    public static void afterMeal(Player player, Item item) {
        if (!enabled || ItemUtils.isEmpty(item) || !item.id().namespace().equals(ItemKeys.NAMESPACE)) return;
        switch (item.id().value()) {
            case "barley_tea", "beef_noodle", "hui_noodle", "udon_noodle", "hot_dry_noodles" -> grant(player, VITALITY, 480);
            case "tieguanyin" -> grant(player, SMELTING, 360);
            case "biluochun" -> grant(player, DODGE, 360);
            case "butter_tea" -> grant(player, DODGE, 45);
            case "sakura_fubuki" -> grant(player, HINDER, 360);
        }
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onConsume(PlayerItemConsumeEvent event) {
        if (enabled) afterMeal(event.getPlayer(), BukkitItemManager.instance().wrap(event.getItem()));
    }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void dodge(EntityDamageByEntityEvent event) {
        if (!(event.getEntity() instanceof Player player) || !(event.getDamager() instanceof Projectile)) return;
        long left = remaining(player, DODGE);
        if (left <= 0) return;
        event.setCancelled(true);
        player.getPersistentDataContainer().set(DODGE, PersistentDataType.LONG,
                System.currentTimeMillis() + Math.max(0, left - 10000));
        player.getWorld().playSound(player.getLocation(), Sound.ENTITY_ENDERMAN_TELEPORT, 0.6f, 1.25f);
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onHit(EntityDamageByEntityEvent event) {
        if (!(event.getEntity() instanceof LivingEntity target) || event.getFinalDamage() <= 0) return;
        if (!(event.getDamager() instanceof Player player)) return;
        if (remaining(player, HINDER) > 0) target.addPotionEffect(new PotionEffect(PotionEffectType.SLOWNESS, 100, 1));
        if (event.getCause() != org.bukkit.event.entity.EntityDamageEvent.DamageCause.ENTITY_ATTACK) return;
        ItemStack held = player.getInventory().getItemInMainHand();
        if (held.getType().isAir()) return;
        var id = BukkitItemManager.instance().wrap(held).id();
        if (!id.namespace().equals(ItemKeys.NAMESPACE)) return;
        switch (id.value()) {
            case "candied_glow_berry_skewer" -> target.addPotionEffect(new PotionEffect(PotionEffectType.GLOWING, 100, 0));
            case "candied_caterpillar_skewer" -> target.addPotionEffect(new PotionEffect(PotionEffectType.NAUSEA, 300, 0));
            case "hercules_ham_bat" -> {
                if (player.hasCooldown(held)) return;
                player.setCooldown(held, 160);
                player.setSaturation(Math.max(0, player.getSaturation() - 5));
                player.setFoodLevel(Math.max(0, player.getFoodLevel() - 5));
                double angle = Math.toRadians(player.getLocation().getYaw());
                target.knockback(4, Math.sin(angle), -Math.cos(angle));
                target.getWorld().playSound(target.getLocation(), Sound.BLOCK_ANVIL_LAND, 0.8f, 0.85f);
            }
        }
    }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onOre(BlockDropItemEvent event) {
        if (remaining(event.getPlayer(), SMELTING) <= 0) return;
        Material raw = switch (event.getBlockState().getType()) {
            case IRON_ORE, DEEPSLATE_IRON_ORE -> Material.RAW_IRON;
            case GOLD_ORE, DEEPSLATE_GOLD_ORE -> Material.RAW_GOLD;
            case COPPER_ORE, DEEPSLATE_COPPER_ORE -> Material.RAW_COPPER;
            default -> null;
        };
        if (raw == null) return;
        for (var drop : event.getItems()) {
            var stack = drop.getItemStack();
            if (stack.getType() != raw || stack.hasItemMeta()) continue;
            Material ingot = switch (raw) {
                case RAW_IRON -> Material.IRON_INGOT;
                case RAW_GOLD -> Material.GOLD_INGOT;
                default -> Material.COPPER_INGOT;
            };
            drop.setItemStack(new ItemStack(ingot, stack.getAmount()));
        }
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onKill(EntityDeathEvent event) {
        var victim = event.getEntity();
        Player killer = victim.getKiller();
        if (killer == null || remaining(killer, VITALITY) <= 0) return;
        if (!(victim instanceof Ageable ageable) || !ageable.isAdult()) return;
        EntityType type = victim instanceof Zombie && ThreadLocalRandom.current().nextInt(20) == 0
                ? EntityType.VILLAGER : victim.getType();
        Class<?> species = type.getEntityClass();
        if (type.isSpawnable() && species != null && Ageable.class.isAssignableFrom(species)) {
            victim.getWorld().spawn(victim.getLocation(), species.asSubclass(Ageable.class), Ageable::setBaby);
        }
    }
}
