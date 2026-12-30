package dev.dejay.ivehadenough.cheat;

import dev.dejay.ivehadenough.network.PacketHandler;
import dev.dejay.ivehadenough.network.Stacks;
import net.minecraft.network.RegistryFriendlyByteBuf;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;

public record GiveItemHandler(CheatPermissions permissions) implements PacketHandler {
    private enum GiveMode { INVENTORY, MOUSE_PICKUP }

    @Override
    public void handle(Player player, RegistryFriendlyByteBuf packet) {
        ItemStack stack = Stacks.read(packet);
        GiveMode mode = GiveMode.values()[packet.readVarInt()]; // JEI writes the enum ordinal as a varint
        if (!permissions.require(player) || stack.getType() == Material.AIR) {
            return;
        }
        switch (mode) {
            case INVENTORY -> toInventory(player, stack);
            case MOUSE_PICKUP -> toCursor(player, stack);
        }
    }

    private static void toInventory(Player player, ItemStack stack) {
        player.getInventory().addItem(stack).values().forEach(leftover ->
            player.getWorld().dropItem(player.getLocation(), leftover, item -> item.setOwner(player.getUniqueId())));
    }

    private static void toCursor(Player player, ItemStack stack) {
        ItemStack cursor = player.getItemOnCursor();
        if (cursor.isSimilar(stack)) {
            cursor.setAmount(Math.min(cursor.getMaxStackSize(), cursor.getAmount() + stack.getAmount()));
            player.setItemOnCursor(cursor);
        } else {
            player.setItemOnCursor(stack);
        }
    }
}
