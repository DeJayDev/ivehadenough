package dev.dejay.ivehadenough.network;

import net.minecraft.network.FriendlyByteBuf;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Function;

/** Reads a length-prefixed (varint) list, capping the size a client can make us allocate. */
public final class WireLists {
    private static final int MAX_SIZE = 256;

    private WireLists() {}

    public static <B extends FriendlyByteBuf, T> List<T> read(B buf, Function<B, T> element) {
        int size = buf.readVarInt();
        if (size < 0 || size > MAX_SIZE) {
            throw new IllegalArgumentException("list too long: " + size);
        }
        List<T> list = new ArrayList<>(size);
        for (int i = 0; i < size; i++) {
            list.add(element.apply(buf));
        }
        return list;
    }
}
