package dev.dejay.ivehadenough.network;

import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.world.item.ItemStack;
import org.bukkit.craftbukkit.inventory.CraftItemStack;

/** The one place that turns wire-format item stacks into Bukkit stacks (Paper has no API for it). */
public final class Stacks {
    private Stacks() {}

    public static org.bukkit.inventory.ItemStack read(RegistryFriendlyByteBuf buf) {
        return CraftItemStack.asBukkitCopy(ItemStack.STREAM_CODEC.decode(buf));
    }
}
