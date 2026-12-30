package dev.dejay.ivehadenough.network;

import net.minecraft.network.RegistryFriendlyByteBuf;
import org.bukkit.entity.Player;

@FunctionalInterface
public interface PacketHandler {
    void handle(Player player, RegistryFriendlyByteBuf packet);
}
