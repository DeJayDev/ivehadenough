package dev.dejay.ivehadenough.network;

import io.netty.buffer.Unpooled;
import net.minecraft.network.FriendlyByteBuf;
import org.bukkit.entity.Player;
import org.bukkit.plugin.Plugin;

import java.util.List;
import java.util.function.Consumer;

/** Packets sent from the server to JEI clients. */
public final class ClientPackets {
    private final Plugin plugin;

    public ClientPackets(Plugin plugin) {
        this.plugin = plugin;
    }

    public void cheatPermission(Player player, boolean hasPermission, List<String> allowedMethods) {
        send(player, JeiChannel.CHEAT_PERMISSION, buf -> {
            buf.writeBoolean(hasPermission);
            buf.writeVarInt(allowedMethods.size());
            allowedMethods.forEach(buf::writeUtf);
        });
    }

    public void transferResult(Player player, int transferId, boolean successful) {
        send(player, JeiChannel.RECIPE_TRANSFER_RESULT, buf -> {
            buf.writeVarInt(transferId);
            buf.writeBoolean(successful);
        });
    }

    private void send(Player player, JeiChannel channel, Consumer<FriendlyByteBuf> writer) {
        FriendlyByteBuf buf = new FriendlyByteBuf(Unpooled.buffer());
        try {
            writer.accept(buf);
            byte[] bytes = new byte[buf.readableBytes()];
            buf.readBytes(bytes);
            player.sendPluginMessage(plugin, channel.id(), bytes);
        } finally {
            buf.release();
        }
    }
}
