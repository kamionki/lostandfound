package dev.kamionki.lostandFound;

import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.text.format.TextDecoration;
import org.bukkit.Bukkit;
import org.bukkit.Color;
import org.bukkit.Location;
import org.bukkit.World;
import org.bukkit.entity.Display;
import org.bukkit.entity.Player;
import org.bukkit.entity.TextDisplay;
import org.bukkit.plugin.Plugin;

import java.time.Duration;
import java.time.Instant;
import java.util.HashMap;
import java.util.Map;
import java.util.OptionalDouble;
import java.util.UUID;

public class HologramManager {
    private final Plugin plugin;
    private final Map<UUID, TextDisplay> holograms = new HashMap<>();

    public HologramManager(Plugin plugin) {
        this.plugin = plugin;
    }

    public void updateHologram(Player owner, DeathRecord record, Duration maxAge, double claimRange) {
        World world = Bukkit.getWorld(record.worldId());
        if (world == null) {
            return;
        }

        int blockX = (int) Math.floor(record.x());
        int blockZ = (int) Math.floor(record.z());

        // Wait until the death chunk is loaded so we never force-load distant chunks
        if (!world.isChunkLoaded(blockX >> 4, blockZ >> 4)) {
            removeHologram(owner.getUniqueId());
            return;
        }

        Component text = buildDisplayText(owner, record, maxAge, claimRange);
        TextDisplay display = holograms.get(owner.getUniqueId());

        if (display == null || !display.isValid()) {
            Location hologramLoc = new Location(world, record.x(), record.y() + 1.5, record.z());
            display = world.spawn(hologramLoc, TextDisplay.class, td -> {
                td.text(text);
                td.setBillboard(Display.Billboard.CENTER);
                td.setShadowed(true);
                td.setSeeThrough(true);
                td.setBackgroundColor(Color.fromARGB(140, 0, 0, 0));
                td.setViewRange(2.0f);
                td.setVisibleByDefault(false); // Hidden from everyone else — packets only sent to owner
                td.setPersistent(false);       // Never saved to world chunks on disk
            });
            holograms.put(owner.getUniqueId(), display);
            owner.showEntity(plugin, display);
            return;
        }

        display.text(text);
        if (!owner.canSee(display)) {
            owner.showEntity(plugin, display);
        }
    }

    public void removeHologram(UUID playerId) {
        TextDisplay display = holograms.remove(playerId);
        if (display != null && display.isValid()) {
            display.remove();
        }
    }

    public void removeAll() {
        for (TextDisplay display : holograms.values()) {
            if (display != null && display.isValid()) {
                display.remove();
            }
        }
        holograms.clear();
    }

    private Component buildDisplayText(Player owner, DeathRecord record, Duration maxAge, double claimRange) {
        Duration remaining = Duration.between(Instant.now(), record.diedAt().plus(maxAge));
        if (remaining.isNegative()) {
            remaining = Duration.ZERO;
        }

        NamedTextColor timerColor = remaining.toSeconds() <= 60
                ? NamedTextColor.RED
                : NamedTextColor.YELLOW;

        Component distanceLine;
        OptionalDouble distanceOpt = record.distanceFrom(owner.getLocation());
        if (distanceOpt.isEmpty()) {
            distanceLine = Component.text("In " + record.dimensionName(), NamedTextColor.GRAY);
        } else if (distanceOpt.getAsDouble() <= claimRange) {
            distanceLine = Component.text("Within range! Use /lostandfound", NamedTextColor.GREEN);
        } else {
            long blocksAway = Math.round(distanceOpt.getAsDouble());
            distanceLine = Component.text("Distance: " + blocksAway + " blocks", NamedTextColor.AQUA);
        }

        return Component.text("☠ Lost & Found", NamedTextColor.GOLD, TextDecoration.BOLD)
                .appendNewline()
                .append(Component.text("Expires in: " + formatDuration(remaining), timerColor))
                .appendNewline()
                .append(distanceLine);
    }

    private String formatDuration(Duration duration) {
        long totalSeconds = duration.toSeconds();
        long hours = totalSeconds / 3600;
        long minutes = (totalSeconds % 3600) / 60;
        long seconds = totalSeconds % 60;

        if (hours > 0) {
            return "%dh %02dm %02ds".formatted(hours, minutes, seconds);
        }
        if (minutes > 0) {
            return "%dm %02ds".formatted(minutes, seconds);
        }
        return "%ds".formatted(seconds);
    }
}
