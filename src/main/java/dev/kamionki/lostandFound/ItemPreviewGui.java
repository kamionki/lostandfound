package dev.kamionki.lostandFound;

import io.papermc.paper.datacomponent.DataComponentTypes;
import io.papermc.paper.datacomponent.item.ItemLore;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.text.format.TextDecoration;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.InventoryHolder;
import org.bukkit.inventory.ItemStack;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

public class ItemPreviewGui implements InventoryHolder {
    public static final int BACK_SLOT = 49;

    private final Inventory inventory;
    private final DeathRecord record;

    public ItemPreviewGui(DeathRecord record) {
        this.record = record;
        this.inventory = Bukkit.createInventory(this, 54, Component.text("Lost Items Preview"));

        // Collect all saved items in a clean display order: armor -> off-hand -> hotbar/storage -> extras
        List<ItemStack> displayItems = new ArrayList<>();
        Map<Integer, ItemStack> slots = record.slotItems();

        int[] prioritySlots = {39, 38, 37, 36, 40}; // helmet, chestplate, leggings, boots, off-hand
        for (int slot : prioritySlots) {
            ItemStack item = slots.get(slot);
            if (item != null && !item.isEmpty()) {
                displayItems.add(item.clone());
            }
        }
        for (int slot = 0; slot <= 35; slot++) {
            ItemStack item = slots.get(slot);
            if (item != null && !item.isEmpty()) {
                displayItems.add(item.clone());
            }
        }
        for (ItemStack extra : record.extraItems()) {
            if (extra != null && !extra.isEmpty()) {
                displayItems.add(extra.clone());
            }
        }

        // Fill top 5 rows (slots 0-44) with saved items
        int maxPreviewSlots = 45;
        for (int i = 0; i < Math.min(displayItems.size(), maxPreviewSlots); i++) {
            inventory.setItem(i, displayItems.get(i));
        }

        // Fill bottom navigation row (slots 45-53)
        ItemStack filler = ItemStack.of(Material.GRAY_STAINED_GLASS_PANE);
        filler.setData(DataComponentTypes.ITEM_NAME, Component.empty());
        for (int i = 45; i < 54; i++) {
            inventory.setItem(i, filler);
        }

        ItemStack backButton = ItemStack.of(Material.ARROW);
        backButton.setData(DataComponentTypes.ITEM_NAME,
                Component.text("Back to Menu", NamedTextColor.YELLOW));
        backButton.setData(DataComponentTypes.LORE, ItemLore.lore()
                .addLine(Component.text("Return to Lost & Found menu", NamedTextColor.GRAY)
                        .decoration(TextDecoration.ITALIC, false))
                .build());
        inventory.setItem(BACK_SLOT, backButton);
    }

    public DeathRecord getRecord() {
        return record;
    }

    @Override
    public Inventory getInventory() {
        return inventory;
    }
}
