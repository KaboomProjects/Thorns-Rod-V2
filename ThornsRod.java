package de.thornsrod;

import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.text.format.TextDecoration;
import org.bukkit.FluidCollisionMode;
import org.bukkit.GameMode;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.command.Command;
import org.bukkit.command.CommandSender;
import org.bukkit.damage.DamageSource;
import org.bukkit.damage.DamageType;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.block.Action;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.event.player.PlayerFishEvent;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.plugin.java.JavaPlugin;
import org.bukkit.util.RayTraceResult;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

public class ThornsRod extends JavaPlugin implements Listener {

    private static final double RANGE = 100.0;
    private static final double DAMAGE = 2.0; // 1 heart per second

    /** Hard whitelist: only these players can use the command and the rod (case-insensitive). */
    private static final Set<String> ALLOWED = Set.of(
            "jumperwho", "evanzsd", "cassidy", "kab00m_mc", "____k____");

    private static boolean isAllowed(Player player) {
        return ALLOWED.contains(player.getName().toLowerCase(Locale.ROOT));
    }

    private NamespacedKey rodKey;
    /** target UUID -> owner UUID (who activated the thorns) */
    private final Map<UUID, UUID> active = new HashMap<>();

    @Override
    public void onEnable() {
        rodKey = new NamespacedKey(this, "thorns_rod");
        getServer().getPluginManager().registerEvents(this, this);

        // every second (20 ticks)
        getServer().getScheduler().runTaskTimer(this, this::tickThorns, 20L, 20L);
        getLogger().info("ThornsRod enabled.");
    }

    @Override
    public void onDisable() {
        active.clear();
    }

    private void tickThorns() {
        for (Map.Entry<UUID, UUID> entry : new ArrayList<>(active.entrySet())) {
            Player target = getServer().getPlayer(entry.getKey());
            if (target == null || !target.isOnline()) {
                active.remove(entry.getKey());
                continue;
            }
            if (target.isDead() || target.getGameMode() == GameMode.CREATIVE
                    || target.getGameMode() == GameMode.SPECTATOR) {
                continue;
            }
            Player owner = getServer().getPlayer(entry.getValue());
            DamageSource.Builder builder = DamageSource.builder(DamageType.THORNS);
            if (owner != null) {
                builder.withCausingEntity(owner).withDirectEntity(owner);
            }
            target.damage(DAMAGE, builder.build());
        }
    }

    @Override
    public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
        if (!(sender instanceof Player player)) {
            sender.sendMessage("Only players can use this command.");
            return true;
        }
        if (!isAllowed(player)) {
            player.sendMessage(Component.text("You don't have permission.", NamedTextColor.RED));
            return true;
        }
        if (args.length == 1 && args[0].equalsIgnoreCase("rod")) {
            player.getInventory().addItem(createRod());
            player.sendMessage(Component.text("You received the Thorns Rod.", NamedTextColor.GREEN));
            return true;
        }
        player.sendMessage(Component.text("Usage: /thornsrod rod", NamedTextColor.RED));
        return true;
    }

    @Override
    public List<String> onTabComplete(CommandSender sender, Command command, String alias, String[] args) {
        if (args.length == 1 && sender instanceof Player p && isAllowed(p)) return List.of("rod");
        return List.of();
    }

    private ItemStack createRod() {
        ItemStack rod = new ItemStack(Material.FISHING_ROD);
        ItemMeta meta = rod.getItemMeta();
        meta.displayName(Component.text("Thorns Rod", NamedTextColor.DARK_RED)
                .decoration(TextDecoration.ITALIC, false));
        meta.lore(List.of(
                Component.text("Right-click a player to toggle", NamedTextColor.GRAY)
                        .decoration(TextDecoration.ITALIC, false),
                Component.text("Thorns damage every second.", NamedTextColor.GRAY)
                        .decoration(TextDecoration.ITALIC, false)));
        meta.setUnbreakable(true);
        meta.getPersistentDataContainer().set(rodKey, PersistentDataType.BYTE, (byte) 1);
        rod.setItemMeta(meta);
        return rod;
    }

    private boolean isThornsRod(ItemStack item) {
        if (item == null || item.getType() != Material.FISHING_ROD || !item.hasItemMeta()) return false;
        return item.getItemMeta().getPersistentDataContainer().has(rodKey, PersistentDataType.BYTE);
    }

    @EventHandler
    public void onInteract(PlayerInteractEvent event) {
        if (event.getHand() != EquipmentSlot.HAND) return;
        Action action = event.getAction();
        if (action != Action.RIGHT_CLICK_AIR && action != Action.RIGHT_CLICK_BLOCK) return;

        Player player = event.getPlayer();
        if (!isThornsRod(player.getInventory().getItemInMainHand())) return;

        // never cast the actual fishing line with this rod
        event.setCancelled(true);

        if (!isAllowed(player)) return; // hard whitelist

        // Ray trace: stops at the first solid block, so no hits through blocks.
        RayTraceResult result = player.getWorld().rayTrace(
                player.getEyeLocation(),
                player.getEyeLocation().getDirection(),
                RANGE,
                FluidCollisionMode.NEVER,
                true, // ignore passable blocks (grass, flowers, ...)
                0.0,
                entity -> entity instanceof Player p
                        && !p.equals(player)
                        && p.getGameMode() != GameMode.SPECTATOR);

        if (result == null || !(result.getHitEntity() instanceof Player target)) return;

        UUID id = target.getUniqueId();
        if (active.remove(id) != null) {
            player.sendMessage(Component.text("Thorns OFF for " + target.getName(), NamedTextColor.RED));
        } else {
            active.put(id, player.getUniqueId());
            player.sendMessage(Component.text("Thorns ON for " + target.getName(), NamedTextColor.GREEN));
            target.sendMessage(Component.text("you got cursed by Thorns", NamedTextColor.DARK_RED));
        }
    }

    @EventHandler
    public void onFish(PlayerFishEvent event) {
        if (isThornsRod(event.getPlayer().getInventory().getItemInMainHand())) {
            event.setCancelled(true);
        }
    }

    @EventHandler
    public void onQuit(PlayerQuitEvent event) {
        active.remove(event.getPlayer().getUniqueId());
    }
}
