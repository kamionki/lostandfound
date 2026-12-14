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

public class LostAndFoundGui implements InventoryHolder {
    public static final int PREVIEW_SLOT = 11;
    public static final int COMPASS_SLOT = 13;

    private final Inventory inventory;
    private final DeathRecord record;

    public DeathRecord getRecord() {
        return record;
    }

    @Override
    public Inventory getInventory() {
        return inventory;
    }

    public LostAndFoundGui(DeathRecord record) {
        this.record = record;
        this.inventory = Bukkit.createInventory(this, 27, Component.text("Lost and Found"));

        int x = (int) Math.floor(record.x());
        int y = (int) Math.floor(record.y());
        int z = (int) Math.floor(record.z());

        ItemStack barrier = ItemStack.of(Material.BARRIER);

        barrier.setData(DataComponentTypes.ITEM_NAME,
                Component.text("Too Far From Death!", NamedTextColor.RED));

        barrier.setData(DataComponentTypes.LORE, ItemLore.lore()
                .addLine(Component.text("Coordinates: " + x + ", " + y + ", " + z, NamedTextColor.GRAY)
                        .decoration(TextDecoration.ITALIC, false))
                .addLine(Component.text("Dimension: " + record.dimensionName(), NamedTextColor.GRAY)
                        .decoration(TextDecoration.ITALIC, false))
                .build());

        for (int i = 0; i < inventory.getSize(); i++) {
            inventory.setItem(i, barrier);
        }

        int totalItems = record.slotItems().size() + record.extraItems().size();
        ItemStack previewButton = ItemStack.of(Material.CHEST);

        previewButton.setData(DataComponentTypes.ITEM_NAME,
                Component.text("Preview Lost Items", NamedTextColor.AQUA));

        previewButton.setData(DataComponentTypes.LORE, ItemLore.lore()
                .addLine(Component.text("Click to inspect your lost gear", NamedTextColor.GRAY)
                        .decoration(TextDecoration.ITALIC, false))
                .addLine(Component.text(totalItems + " item stacks stored", NamedTextColor.YELLOW)
                        .decoration(TextDecoration.ITALIC, false))
                .build());

        inventory.setItem(PREVIEW_SLOT, previewButton);

        ItemStack compassButton = ItemStack.of(Material.COMPASS);

        compassButton.setData(DataComponentTypes.ITEM_NAME,
                Component.text("Get Death Compass", NamedTextColor.GOLD));

        compassButton.setData(DataComponentTypes.LORE, ItemLore.lore()
                .addLine(Component.text("Click to receive a compass", NamedTextColor.YELLOW)
                        .decoration(TextDecoration.ITALIC, false))
                .addLine(Component.text("pointing to your death!", NamedTextColor.YELLOW)
                        .decoration(TextDecoration.ITALIC, false))
                .build());

        inventory.setItem(COMPASS_SLOT, compassButton);
    }
}
