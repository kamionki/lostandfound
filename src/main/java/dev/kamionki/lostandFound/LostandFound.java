package dev.kamionki.lostandFound;

import com.mojang.brigadier.Command;
import io.papermc.paper.command.brigadier.Commands;
import io.papermc.paper.plugin.lifecycle.event.types.LifecycleEvents;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.Particle;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.PlayerInventory;
import org.bukkit.plugin.java.JavaPlugin;

import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.OptionalDouble;

public final class LostandFound extends JavaPlugin {

    private static final Duration EXPIRY_DURATION = Duration.ofHours(3);
    private static final double MAX_DISTANCE_BLOCKS = 10.0;

    private final DeathManager deathManager = new DeathManager();
    private CompassHelper compassHelper;
    private HologramManager hologramManager;

    @Override
    public void onEnable() {
        this.compassHelper = new CompassHelper(this, EXPIRY_DURATION);
        this.hologramManager = new HologramManager(this);
        getServer().getPluginManager().registerEvents(new DeathListener(deathManager, hologramManager), this);
        getServer().getPluginManager().registerEvents(new GuiListener(compassHelper), this);
        getServer().getPluginManager().registerEvents(new CompassListener(this, compassHelper), this);

        this.getLifecycleManager().registerEventHandler(LifecycleEvents.COMMANDS, event -> {
            final Commands commands = event.registrar();

            commands.register(
                    Commands.literal("lostandfound")
                            .executes(ctx -> {
                                if (!(ctx.getSource().getSender() instanceof Player player)) {
                                    ctx.getSource().getSender().sendMessage(
                                            Component.text("Only players can use this command.", NamedTextColor.RED));
                                    return Command.SINGLE_SUCCESS;
                                }
                                handleLostAndFound(player, true);
                                return Command.SINGLE_SUCCESS;
                            })
                            .build(),
                    "Recover items from your recent death"
            );
        });

        getServer().getGlobalRegionScheduler().runAtFixedRate(this, task -> {
            for (Player player : Bukkit.getOnlinePlayers()) {
                tickHeldCompass(player);
                tickHologram(player);
            }
        }, 10L, 10L);
    }

    public void handleLostAndFound(Player player, boolean openGuiIfTooFar) {
        Optional<DeathRecord> optionalRecord = deathManager.getDeath(player.getUniqueId());

        if (optionalRecord.isEmpty()) {
            compassHelper.removeDeathCompasses(player);
            hologramManager.removeHologram(player.getUniqueId());
            player.sendMessage(Component.text("There are no items stored.", NamedTextColor.RED));
            return;
        }
        DeathRecord record = optionalRecord.get();

        if (record.isExpired(EXPIRY_DURATION)) {
            deathManager.removeDeath(player.getUniqueId());
            compassHelper.removeDeathCompasses(player);
            hologramManager.removeHologram(player.getUniqueId());
            player.sendMessage(Component.text("Poof! Your items have expired..", NamedTextColor.RED));
            return;
        }

        if (!record.isWithinBlocks(player.getLocation(), MAX_DISTANCE_BLOCKS)) {
            if (openGuiIfTooFar) {
                player.openInventory(new LostAndFoundGui(record).getInventory());
            } else {
                int x = (int) Math.floor(record.x());
                int y = (int) Math.floor(record.y());
                int z = (int) Math.floor(record.z());

                OptionalDouble distanceOpt = record.distanceFrom(player.getLocation());
                if (distanceOpt.isPresent()) {
                    long blocksAway = Math.round(distanceOpt.getAsDouble());
                    player.sendActionBar(Component.text(
                            "Not close enough! " + blocksAway + " blocks away",
                            NamedTextColor.RED));
                } else {
                    player.sendActionBar(Component.text(
                            "Wrong dimension! Head to " + record.dimensionName(),
                            NamedTextColor.RED));
                }

                player.sendMessage(Component.text(
                        "Not close enough! Your items are at: " + x + " " + y + " " + z + " (" + record.dimensionName() + ").",
                        NamedTextColor.RED));
            }
            return;
        }

        deathManager.removeDeath(player.getUniqueId());
        compassHelper.removeDeathCompasses(player);
        hologramManager.removeHologram(player.getUniqueId());

        PlayerInventory inventory = player.getInventory();
        List<ItemStack> overflow = new ArrayList<>();

        // Restore each item into its exact original slot (hotbar, storage, armor, off-hand)
        for (Map.Entry<Integer, ItemStack> entry : record.slotItems().entrySet()) {
            int slot = entry.getKey();
            ItemStack savedItem = entry.getValue().clone();
            ItemStack currentItem = inventory.getItem(slot);

            if (currentItem == null || currentItem.isEmpty()) {
                inventory.setItem(slot, savedItem);
            } else {
                overflow.add(savedItem);
            }
        }
        for (ItemStack extra : record.extraItems()) {
            overflow.add(extra.clone());
        }

        // Put any colliding/extra items into open slots, or drop at feet if inventory is full
        for (ItemStack item : overflow) {
            Map<Integer, ItemStack> leftovers = inventory.addItem(item);
            for (ItemStack leftover : leftovers.values()) {
                player.getWorld().dropItemNaturally(player.getLocation(), leftover);
            }
        }

        player.sendMessage(Component.text("Your items have been returned!", NamedTextColor.GREEN));
    }

    private void tickHeldCompass(Player player) {
        Optional<ItemStack> heldCompassOpt = compassHelper.getHeldDeathCompass(player);
        if (heldCompassOpt.isEmpty()) {
            return;
        }
        ItemStack heldCompass = heldCompassOpt.get();

        Optional<DeathRecord> optionalRecord = deathManager.getDeath(player.getUniqueId());
        boolean recordExpired = optionalRecord.isPresent() && optionalRecord.get().isExpired(EXPIRY_DURATION);
        boolean compassExpired = compassHelper.isCompassExpired(heldCompass);

        if (recordExpired || compassExpired) {
            if (recordExpired) {
                deathManager.removeDeath(player.getUniqueId());
            }
            compassHelper.removeDeathCompasses(player);
            hologramManager.removeHologram(player.getUniqueId());
            Particle.CLOUD.builder()
                    .location(player.getLocation().add(0, 1.0, 0))
                    .count(10)
                    .offset(0.3, 0.3, 0.3)
                    .speed(0.02)
                    .receivers(player)
                    .spawn();
            player.sendMessage(Component.text("Poof! Your items have expired...", NamedTextColor.RED));
            return;
        }

        Optional<Location> targetOpt = compassHelper.getCompassTarget(heldCompass);
        if (targetOpt.isEmpty()) {
            return;
        }

        Location target = targetOpt.get();
        if (target.getWorld() == null || !target.getWorld().equals(player.getWorld())) {
            return;
        }

        for (int dy = 0; dy < 40; dy++) {
            Particle.END_ROD.builder()
                    .location(target.clone().add(0, dy, 0))
                    .count(1)
                    .speed(0)      // 0 velocity so particles stay in a straight vertical line
                    .force(true)   // renders beyond Minecraft's 32-block particle cutoff
                    .receivers(player) // only visible to the player holding the compass
                    .spawn();
        }
    }

    private void tickHologram(Player player) {
        Optional<DeathRecord> optionalRecord = deathManager.getDeath(player.getUniqueId());
        if (optionalRecord.isEmpty()) {
            hologramManager.removeHologram(player.getUniqueId());
            return;
        }

        DeathRecord record = optionalRecord.get();
        if (record.isExpired(EXPIRY_DURATION)) {
            deathManager.removeDeath(player.getUniqueId());
            hologramManager.removeHologram(player.getUniqueId());
            return;
        }

        hologramManager.updateHologram(player, record, EXPIRY_DURATION, MAX_DISTANCE_BLOCKS);
    }

    @Override
    public void onDisable() {
        if (hologramManager != null) {
            hologramManager.removeAll();
        }
    }
}
