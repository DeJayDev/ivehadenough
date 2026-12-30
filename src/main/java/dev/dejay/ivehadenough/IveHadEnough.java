package dev.dejay.ivehadenough;

import dev.dejay.ivehadenough.cheat.CheatPermissions;
import dev.dejay.ivehadenough.cheat.DeleteItemHandler;
import dev.dejay.ivehadenough.cheat.GiveItemHandler;
import dev.dejay.ivehadenough.cheat.SetHotbarHandler;
import dev.dejay.ivehadenough.network.ClientPackets;
import dev.dejay.ivehadenough.network.JeiChannel;
import dev.dejay.ivehadenough.network.JeiNetwork;
import dev.dejay.ivehadenough.transfer.RecipeTransferHandler;
import org.bukkit.plugin.java.JavaPlugin;

/** Server side of JEI's network protocol, so JEI clients see "JEI is on the server". */
public final class IveHadEnough extends JavaPlugin {
    @Override
    public void onEnable() {
        ClientPackets clientPackets = new ClientPackets(this);
        CheatPermissions permissions = new CheatPermissions(clientPackets);

        new JeiNetwork(this)
            .on(JeiChannel.REQUEST_CHEAT_PERMISSION, (player, packet) -> permissions.sendStatus(player))
            .on(JeiChannel.GIVE_ITEM_STACK, new GiveItemHandler(permissions))
            .on(JeiChannel.DELETE_PLAYER_ITEM, new DeleteItemHandler(permissions))
            .on(JeiChannel.SET_HOTBAR_ITEM_STACK, new SetHotbarHandler(permissions))
            .on(JeiChannel.RECIPE_TRANSFER, new RecipeTransferHandler(clientPackets, false, false))
            .on(JeiChannel.RECIPE_TRANSFER_COUNTED, new RecipeTransferHandler(clientPackets, true, false))
            .on(JeiChannel.RECIPE_TRANSFER_WITH_RESULT, new RecipeTransferHandler(clientPackets, false, true))
            .on(JeiChannel.RECIPE_TRANSFER_COUNTED_WITH_RESULT, new RecipeTransferHandler(clientPackets, true, true))
            .register();
    }
}
