package dev.dejay.ivehadenough.cheat;

import dev.dejay.ivehadenough.network.PacketHandler;
import dev.dejay.ivehadenough.network.Stacks;
import net.minecraft.network.RegistryFriendlyByteBuf;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;

public record SetHotbarHandler(CheatPermissions permissions) implements PacketHandler {
    private static final int HOTBAR_SLOTS = 9;

    @Override
    public void handle(Player player, RegistryFriendlyByteBuf packet) {
        ItemStack stack = Stacks.read(packet);
        int slot = packet.readVarInt();
        if (permissions.require(player) && stack.getType() != Material.AIR && slot >= 0 && slot < HOTBAR_SLOTS) {
            player.getInventory().setItem(slot, stack);
        }
    }
}
