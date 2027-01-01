package net.kaleidoscope.cookery.compat;

import net.momirealms.craftengine.core.plugin.network.NetWorkUser;

import java.lang.invoke.MethodHandle;
import java.lang.invoke.MethodHandles;
import java.lang.invoke.MethodType;
import java.util.List;

/** Resolve once. CE 26.12.3 removed the flag and replaced the list overload with an array. */
public final class PacketSender {
    private static final MethodHandle SINGLE;
    private static final MethodHandle MANY;
    private static final boolean ARRAY;

    static {
        MethodHandles.Lookup lookup = MethodHandles.publicLookup();
        MethodHandle single;
        MethodHandle many;
        boolean array;
        try {
            try {
                single = lookup.findVirtual(NetWorkUser.class, "sendPacket", MethodType.methodType(void.class, Object.class));
                many = lookup.findVirtual(NetWorkUser.class, "sendPackets", MethodType.methodType(void.class, Object[].class));
                array = true;
            } catch (NoSuchMethodException legacy) {
                single = MethodHandles.insertArguments(lookup.findVirtual(NetWorkUser.class, "sendPacket",
                        MethodType.methodType(void.class, Object.class, boolean.class)), 2, false);
                many = MethodHandles.insertArguments(lookup.findVirtual(NetWorkUser.class, "sendPackets",
                        MethodType.methodType(void.class, List.class, boolean.class)), 2, false);
                array = false;
            }
        } catch (ReflectiveOperationException unavailable) {
            throw new ExceptionInInitializerError(unavailable);
        }
        SINGLE = single;
        MANY = many;
        ARRAY = array;
    }

    private PacketSender() {}

    public static void send(NetWorkUser user, Object packet) {
        try {
            SINGLE.invokeExact(user, packet);
        } catch (Throwable failure) {
            throw propagate(failure);
        }
    }

    public static void sendMany(NetWorkUser user, List<?> packets) {
        if (packets.isEmpty()) return;
        try {
            if (ARRAY) MANY.invokeExact(user, packets.toArray());
            else MANY.invokeExact(user, packets);
        } catch (Throwable failure) {
            throw propagate(failure);
        }
    }

    private static RuntimeException propagate(Throwable failure) {
        if (failure instanceof Error error) throw error;
        if (failure instanceof RuntimeException runtime) return runtime;
        return new IllegalStateException("Unable to send a CraftEngine packet", failure);
    }
}
