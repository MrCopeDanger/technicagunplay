package dev.technica.move.api.client;

import net.minecraft.client.Minecraft;

import java.util.function.BooleanSupplier;

/** For mods that press crouch themselves, such as a controller layout. Client only. */
public final class CrouchInput {
    private static BooleanSupplier held = () -> false;

    /** While true, crouch is down exactly as long as it should be, so "toggle sneak" is ignored. */
    public static void setHeldWhile(BooleanSupplier condition) {
        held = condition;
    }

    /** With "toggle sneak" every press flips the key. */
    public static boolean toggles() {
        return Minecraft.getInstance().options.toggleCrouch().get() && !held.getAsBoolean();
    }

    private CrouchInput() {}
}
