package dev.kamionki.lostandFound;

import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.inventory.InventoryDragEvent;
import org.bukkit.inventory.InventoryHolder;
import org.bukkit.inventory.ItemStack;

import java.util.Map;

public class GuiListener implements Listener {
    private final CompassHelper compassHelper;

    public GuiListener(CompassHelper compassHelper) {
        this.compassHelper = compassHelper;
    }

    @EventHandler
    public void onInventoryClick(InventoryClickEvent event) {
        InventoryHolder holder = event.getInventory().getHolder(false);

        if (holder instanceof LostAndFoundGui gui) {
            event.setCancelled(true);

            if (event.getClickedInventory() != gui.getInventory()) return;
            if (!(event.getWhoClicked() instanceof Player player)) return;

            if (event.getSlot() == LostAndFoundGui.PREVIEW_SLOT) {
                player.openInventory(new ItemPreviewGui(gui.getRecord()).getInventory());
                return;
            }

            if (event.getSlot() == LostAndFoundGui.COMPASS_SLOT) {
                ItemStack compass = compassHelper.createDeathCompass(gui.getRecord());

                Map<Integer, ItemStack> leftovers = player.getInventory().addItem(compass);
                for (ItemStack leftover : leftovers.values()) {
                    player.getWorld().dropItemNaturally(player.getLocation(), leftover);
                }

                player.closeInventory();
                player.sendMessage(Component.text(
                        "Death Compass added! Hold it to see a beacon at your death spot.",
                        NamedTextColor.GOLD));
            }
            return;
        }

        if (holder instanceof ItemPreviewGui previewGui) {
            event.setCancelled(true);

            if (event.getClickedInventory() != previewGui.getInventory()) return;
            if (!(event.getWhoClicked() instanceof Player player)) return;

            if (event.getSlot() == ItemPreviewGui.BACK_SLOT) {
                player.openInventory(new LostAndFoundGui(previewGui.getRecord()).getInventory());
            }
        }
    }

    @EventHandler
    public void onInventoryDrag(InventoryDragEvent event) {
        InventoryHolder holder = event.getInventory().getHolder(false);
        if (holder instanceof LostAndFoundGui || holder instanceof ItemPreviewGui) {
            event.setCancelled(true);
        }
    }
}
