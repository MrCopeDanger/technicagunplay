package dev.technica.move.compat.ntgl;

import com.nukateam.ntgl.common.util.managers.BoundingBoxManager;
import dev.technica.move.TechnicaMove;
import dev.technica.move.compat.AimProviders;
import net.minecraft.world.entity.EntityType;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.event.lifecycle.FMLCommonSetupEvent;

/** Entry point for everything that touches NTGL. Only load this class when NTGL is installed. */
public final class NtglCompat {
    public static void init(IEventBus modBus) {
        AimProviders.add(new NtglAimProvider());
        modBus.addListener(FMLCommonSetupEvent.class, event -> event.enqueueWork(NtglCompat::checkHeadshotBox));
    }

    /** The mixin is optional, so a changed NTGL would drop it silently. Say so once instead. */
    private static void checkHeadshotBox() {
        try {
            if (BoundingBoxManager.getHeadshotBoxes(EntityType.PLAYER) instanceof PoseHeadshotBox) return;
            TechnicaMove.LOG.warn("NTGL headshot boxes were not adjusted: headshots on sliding and prone players will miss");
        } catch (Throwable t) {
            TechnicaMove.LOG.warn("Could not check NTGL's headshot boxes", t);
        }
    }

    private NtglCompat() {}
}
