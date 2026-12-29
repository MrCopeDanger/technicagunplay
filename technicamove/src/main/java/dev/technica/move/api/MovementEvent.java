package dev.technica.move.api;

import net.minecraft.world.entity.player.Player;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;

/** Fired on NeoForge.EVENT_BUS: on the server for every player, on the client for the local player. */
public abstract class MovementEvent extends PlayerEvent {
    private final int chainCount;

    protected MovementEvent(Player player, int chainCount) {
        super(player);
        this.chainCount = chainCount;
    }

    public int getChainCount() {
        return chainCount;
    }

    public static class SlideStart extends MovementEvent {
        public SlideStart(Player p, int chain) { super(p, chain); }
    }

    public static class SlideEnd extends MovementEvent {
        public SlideEnd(Player p, int chain) { super(p, chain); }
    }

    /** Fired together with SlideStart when the slide continues a chain. */
    public static class Chain extends MovementEvent {
        public Chain(Player p, int chain) { super(p, chain); }
    }

    public static class Dive extends MovementEvent {
        public Dive(Player p) { super(p, 0); }
    }
}
