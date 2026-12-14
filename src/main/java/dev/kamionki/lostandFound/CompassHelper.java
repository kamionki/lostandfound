package dev.kamionki.lostandFound;

import io.papermc.paper.datacomponent.DataComponentTypes;
import io.papermc.paper.datacomponent.item.ItemLore;
import io.papermc.paper.datacomponent.item.LodestoneTracker;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.text.format.TextDecoration;
import org.bukkit.*;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.PlayerInventory;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.plugin.Plugin;

import java.time.Duration;
import java.time.Instant;
import java.util.Optional;

public class CompassHelper {
    private final NamespacedKey deathCompassKey;
    private final NamespacedKey expiresAtKey;
    private final Duration expiryDuration;

    public CompassHelper(Plugin plugin, Duration expiryDuration) {
        this.deathCompassKey = new NamespacedKey(plugin, "death_compass");
        this.expiresAtKey = new NamespacedKey(plugin, "death_compass_expires_at");
        this.expiryDuration = expiryDuration;
    }

    public ItemStack createDeathCompass(DeathRecord record) {
        World world = Bukkit.getWorld(record.worldId());
        Location target = new Location(world, record.x(), record.y(), record.z());

        ItemStack compass = ItemStack.of(Material.COMPASS);

        compass.setData(DataComponentTypes.ITEM_NAME,
                Component.text("Death Compass", NamedTextColor.GOLD));
        compass.setData(DataComponentTypes.LORE, ItemLore.lore()
                .addLine(Component.text("Death coords: " + target.getBlockX() + " " + target.getBlockY() + " " + target.getBlockZ() + " in dimension: " + record.dimensionName(), NamedTextColor.GOLD)
                        .decoration(TextDecoration.ITALIC, false))
                .build());

        if (world != null) {
            compass.setData(DataComponentTypes.LODESTONE_TRACKER,
                    LodestoneTracker.lodestoneTracker(target, false));
        }

        long expiresAtMillis = record.diedAt().plus(expiryDuration).toEpochMilli();
        compass.editPersistentDataContainer(pdc -> {
            pdc.set(deathCompassKey, PersistentDataType.BOOLEAN, true);
            pdc.set(expiresAtKey, PersistentDataType.LONG, expiresAtMillis);
        });
        return compass;
    }

    public boolean isDeathCompass(ItemStack item) {
        return item != null
                && !item.isEmpty()
                && item.getPersistentDataContainer().has(deathCompassKey, PersistentDataType.BOOLEAN);
    }

    public boolean isCompassExpired(ItemStack item) {
        if (!isDeathCompass(item)) {
            return false;
        }
        Long expiresAt = item.getPersistentDataContainer().get(expiresAtKey, PersistentDataType.LONG);
        return expiresAt != null && Instant.now().toEpochMilli() > expiresAt;
    }

    public Optional<ItemStack> getHeldDeathCompass(Player player) {
        ItemStack mainHand = player.getInventory().getItemInMainHand();
        if (isDeathCompass(mainHand)) {
            return Optional.of(mainHand);
        }
        ItemStack offHand = player.getInventory().getItemInOffHand();
        if (isDeathCompass(offHand)) {
            return Optional.of(offHand);
        }
        return Optional.empty();
    }

    public void removeDeathCompasses(Player player) {
        PlayerInventory inventory = player.getInventory();
        for (int i = 0; i < inventory.getSize(); i++) {
            if (isDeathCompass(inventory.getItem(i))) {
                inventory.setItem(i, null);
            }
        }
    }

    public Optional<Location> getCompassTarget(ItemStack item) {
        if (!isDeathCompass(item)) {
            return Optional.empty();
        }

        LodestoneTracker tracker = item.getData(DataComponentTypes.LODESTONE_TRACKER);

        if (tracker == null || tracker.location() == null) {
            return Optional.empty();
        }

        return Optional.of(tracker.location());
    }
}
