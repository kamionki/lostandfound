package dev.kamionki.lostandFound;

import org.bukkit.Location;
import org.bukkit.inventory.ItemStack;

import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.OptionalDouble;
import java.util.UUID;

public record DeathRecord(
        UUID worldId,
        String dimensionName,
        double x,
        double y,
        double z,
        Map<Integer, ItemStack> slotItems,
        List<ItemStack> extraItems,
        Instant diedAt
) {
    public DeathRecord {
        slotItems = Map.copyOf(slotItems);
        extraItems = List.copyOf(extraItems);
    }

    public boolean isExpired(Duration maxAge) {
        return Instant.now().isAfter(diedAt.plus(maxAge));
    }

    public boolean isWithinBlocks(Location location, double maxDistance) {
        if (location.getWorld() == null || !location.getWorld().getUID().equals(worldId)) {
            return false;
        }

        double dx = location.getX() - x;
        double dy = location.getY() - y;
        double dz = location.getZ() - z;

        return (dx * dx + dy * dy + dz * dz) <= (maxDistance * maxDistance);
    }

    public OptionalDouble distanceFrom(Location location) {
        if (location.getWorld() == null || !location.getWorld().getUID().equals(worldId)) {
            return OptionalDouble.empty();
        }

        double dx = location.getX() - x;
        double dy = location.getY() - y;
        double dz = location.getZ() - z;

        return OptionalDouble.of(Math.sqrt(dx * dx + dy * dy + dz * dz));
    }
}
