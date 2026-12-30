package dev.dejay.ivehadenough.cheat;

import dev.dejay.ivehadenough.network.ClientPackets;
import org.bukkit.GameMode;
import org.bukkit.entity.Player;

import java.util.List;

/** JEI cheat mode is for players in creative, or who may use /give (ops by default, or via a permissions plugin). */
public final class CheatPermissions {
    private static final String GIVE_PERMISSION = "minecraft.command.give";
    private static final List<String> ALLOWED_METHODS = List.of(
        "jei.chat.error.no.cheat.permission.creative",
        "jei.chat.error.no.cheat.permission.give"
    );

    private final ClientPackets clientPackets;

    public CheatPermissions(ClientPackets clientPackets) {
        this.clientPackets = clientPackets;
    }

    private boolean allows(Player player) {
        return player.getGameMode() == GameMode.CREATIVE || player.hasPermission(GIVE_PERMISSION);
    }

    /** Returns true if allowed; otherwise tells the client why not and returns false. */
    public boolean require(Player player) {
        if (allows(player)) {
            return true;
        }
        sendStatus(player);
        return false;
    }

    public void sendStatus(Player player) {
        clientPackets.cheatPermission(player, allows(player), ALLOWED_METHODS);
    }
}
