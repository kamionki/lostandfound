package dev.kamionki.lostandFound;

import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.Location;
import org.bukkit.enchantments.Enchantment;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.PlayerDeathEvent;
import org.bukkit.inventory.ItemStack;

import java.time.Instant;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

public class DeathListener implements Listener {
    private final DeathManager deathManager;
    private final HologramManager hologramManager;

    public DeathListener(DeathManager deathManager, HologramManager hologramManager) {
        this.deathManager = deathManager;
        this.hologramManager = hologramManager;
    }

    @EventHandler
    public void onPlayerDeath(PlayerDeathEvent event) {
        if (event.getKeepInventory() || event.getDrops().isEmpty()) {
            return;
        }

        Player player = event.getPlayer();
        SafeLocationFinder.SafeResult safeResult = SafeLocationFinder.findSafeLocation(player.getLocation());
        Location loc = safeResult.location();

        // Snapshot every inventory slot (0-35 hotbar/storage, 36-39 armor, 40 off-hand)
        Map<Integer, ItemStack> slotItems = new HashMap<>();
        ItemStack[] contents = player.getInventory().getContents();
        for (int slot = 0; slot < contents.length; slot++) {
            ItemStack item = contents[slot];
            if (item == null || item.isEmpty()) {
                continue;
            }
            if (item.getEnchantmentLevel(Enchantment.VANISHING_CURSE) > 0) {
                continue;
            }
            slotItems.put(slot, item.clone());
        }

        // Also capture an item held on the mouse cursor if the player died with an inventory open
        List<ItemStack> extraItems = new ArrayList<>();
        ItemStack cursor = player.getItemOnCursor();
        if (!cursor.isEmpty() && cursor.getEnchantmentLevel(Enchantment.VANISHING_CURSE) == 0) {
            extraItems.add(cursor.clone());
        }

        if (slotItems.isEmpty() && extraItems.isEmpty()) {
            return;
        }

        event.getDrops().clear();

        String dimension = switch (loc.getWorld().getEnvironment()) {
            case NORMAL -> "Overworld";
            case NETHER -> "The Nether";
            case THE_END -> "The End";
            default -> loc.getWorld().getKey().asString();
        };

        DeathRecord record = new DeathRecord(
                loc.getWorld().getUID(),
                dimension,
                loc.getX(),
                loc.getY(),
                loc.getZ(),
                slotItems,
                extraItems,
                Instant.now()
        );

        // Remove any previous death hologram before recording the new death
        hologramManager.removeHologram(player.getUniqueId());
        deathManager.recordDeath(player.getUniqueId(), record);

        String shiftedNote = safeResult.shifted() ? " (moved to nearest safe spot)" : "";
        player.sendMessage(Component.text(
                "You have died at: " + loc.getBlockX() + " " + loc.getBlockY() + " " + loc.getBlockZ()
                        + " (" + dimension + ")" + shiftedNote + ". Your items have been stored.",
                NamedTextColor.RED));
    }
}
