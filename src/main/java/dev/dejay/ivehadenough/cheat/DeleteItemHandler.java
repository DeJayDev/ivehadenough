package dev.dejay.ivehadenough.cheat;

import dev.dejay.ivehadenough.network.PacketHandler;
import dev.dejay.ivehadenough.network.Stacks;
import net.minecraft.network.RegistryFriendlyByteBuf;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;

public record DeleteItemHandler(CheatPermissions permissions) implements PacketHandler {
    @Override
    public void handle(Player player, RegistryFriendlyByteBuf packet) {
        ItemStack stack = Stacks.read(packet);
        if (permissions.require(player) && player.getItemOnCursor().getType() == stack.getType()) {
            player.setItemOnCursor(null);
        }
    }
}
