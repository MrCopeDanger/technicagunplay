package dev.technica.fps.client;

import java.util.function.IntPredicate;

/** Which hotbar slot the "last weapon" button goes to: another gun as long as there is one, whatever else was in hand. */
final class LastWeapon {
    private static final int SLOTS = 9;
    private int slot = -1, lastSlot = -1, lastGun = -1;

    /** Once a tick, with the slot in hand. */
    void held(int now, IntPredicate gun) {
        if (now == slot) return;
        lastSlot = slot;
        if (slot >= 0 && gun.test(slot)) lastGun = slot;
        slot = now;
    }

    /** The slot to change to, or the one in hand when there is nothing else. */
    int next(int now, IntPredicate gun, IntPredicate filled) {
        if (lastGun >= 0 && lastGun != now && gun.test(lastGun)) return lastGun;
        int other = after(now, gun);
        if (other != now) return other;
        // No other gun: the last item, for tools and the like.
        if (lastSlot >= 0 && lastSlot != now && filled.test(lastSlot)) return lastSlot;
        return after(now, filled);
    }

    private static int after(int now, IntPredicate wanted) {
        for (int i = 1; i < SLOTS; i++) if (wanted.test((now + i) % SLOTS)) return (now + i) % SLOTS;
        return now;
    }

    /** Another world, another hotbar. */
    void reset() { slot = lastSlot = lastGun = -1; }
}
