package dev.dejay.ivehadenough.network;

import io.netty.buffer.ByteBuf;
import io.netty.buffer.Unpooled;
import net.minecraft.network.RegistryFriendlyByteBuf;
import org.bukkit.craftbukkit.entity.CraftPlayer;
import org.bukkit.entity.Player;
import org.bukkit.plugin.Plugin;
import org.bukkit.plugin.messaging.Messenger;
import org.bukkit.plugin.messaging.PluginMessageListener;

import java.util.HashMap;
import java.util.Map;

/** Registers JEI's channels with Paper and routes incoming packets to their handlers. */
public final class JeiNetwork implements PluginMessageListener {
    private final Plugin plugin;
    private final Map<String, PacketHandler> handlers = new HashMap<>();

    public JeiNetwork(Plugin plugin) {
        this.plugin = plugin;
    }

    public JeiNetwork on(JeiChannel channel, PacketHandler handler) {
        handlers.put(channel.id(), handler);
        return this;
    }

    public void register() {
        Messenger messenger = plugin.getServer().getMessenger();
        handlers.keySet().forEach(id -> messenger.registerIncomingPluginChannel(plugin, id, this));
        messenger.registerOutgoingPluginChannel(plugin, JeiChannel.CHEAT_PERMISSION.id());
        messenger.registerOutgoingPluginChannel(plugin, JeiChannel.RECIPE_TRANSFER_RESULT.id());
    }

    @Override
    public void onPluginMessageReceived(String channel, Player player, byte[] message) {
        ByteBuf raw = Unpooled.wrappedBuffer(message);
        try {
            var registries = ((CraftPlayer) player).getHandle().level().registryAccess();
            handlers.get(channel).handle(player, new RegistryFriendlyByteBuf(raw, registries));
        } catch (RuntimeException e) {
            plugin.getLogger().warning("Ignoring malformed " + channel + " packet from " + player.getName() + ": " + e);
        } finally {
            raw.release();
        }
    }
}
