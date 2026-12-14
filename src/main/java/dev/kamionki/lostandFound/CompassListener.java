package dev.kamionki.lostandFound;

import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerInteractEvent;

public class CompassListener implements Listener {
    private final LostandFound plugin;
    private final CompassHelper compassHelper;

    public CompassListener(LostandFound plugin, CompassHelper compassHelper) {
        this.plugin = plugin;
        this.compassHelper = compassHelper;
    }

    @EventHandler
    public void onPlayerInteract(PlayerInteractEvent event) {
        if (!event.getAction().isRightClick()) {
            return;
        }
        if (!compassHelper.isDeathCompass(event.getItem())) {
            return;
        }

        event.setCancelled(true);
        plugin.handleLostAndFound(event.getPlayer(), false);
    }
}
