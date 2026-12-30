package dev.dejay.ivehadenough.transfer;

import dev.dejay.ivehadenough.network.ClientPackets;
import dev.dejay.ivehadenough.network.PacketHandler;
import dev.dejay.ivehadenough.network.WireLists;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.Slot;
import org.bukkit.craftbukkit.entity.CraftPlayer;
import org.bukkit.entity.Player;

import java.util.List;

/**
 * Handles all four recipe transfer packet variants:
 * "counted" ones carry a per-operation count, "with result" ones carry an id and get a reply.
 */
public record RecipeTransferHandler(ClientPackets clientPackets, boolean counted, boolean withResult) implements PacketHandler {
    @Override
    public void handle(Player player, RegistryFriendlyByteBuf packet) {
        List<RecipeTransfer.TransferOperation> operations = WireLists.read(packet, this::readOperation);
        List<Integer> craftingIds = WireLists.read(packet, RegistryFriendlyByteBuf::readVarInt);
        List<Integer> inventoryIds = WireLists.read(packet, RegistryFriendlyByteBuf::readVarInt);
        boolean maxTransfer = packet.readBoolean();
        boolean requireCompleteSets = packet.readBoolean();
        int transferId = withResult ? packet.readVarInt() : 0;

        ServerPlayer handle = ((CraftPlayer) player).getHandle();
        List<Slot> crafting = slots(handle.containerMenu, craftingIds);
        List<Slot> inventory = slots(handle.containerMenu, inventoryIds);
        boolean success = crafting != null && inventory != null
            && RecipeTransfer.setItemsWithResult(handle, operations, crafting, inventory, maxTransfer, requireCompleteSets);

        if (withResult) {
            clientPackets.transferResult(player, transferId, success);
        }
    }

    private RecipeTransfer.TransferOperation readOperation(RegistryFriendlyByteBuf buf) {
        int inventorySlot = buf.readVarInt();
        int craftingSlot = buf.readVarInt();
        int count = counted ? buf.readVarInt() : 1;
        if (count < 1) {
            throw new IllegalArgumentException("transfer count must be positive");
        }
        return new RecipeTransfer.TransferOperation(inventorySlot, craftingSlot, count);
    }

    private static List<Slot> slots(AbstractContainerMenu menu, List<Integer> ids) {
        return ids.stream().allMatch(id -> id >= 0 && id < menu.slots.size())
            ? ids.stream().map(menu::getSlot).toList()
            : null;
    }
}
