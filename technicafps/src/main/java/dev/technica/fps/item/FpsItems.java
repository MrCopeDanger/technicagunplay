package dev.technica.fps.item;

import dev.technica.fps.TechnicaFps;
import net.minecraft.world.item.CreativeModeTabs;
import net.minecraft.world.item.Item;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.event.BuildCreativeModeTabContentsEvent;
import net.neoforged.neoforge.registries.DeferredItem;
import net.neoforged.neoforge.registries.DeferredRegister;

public final class FpsItems {
    private static final DeferredRegister.Items ITEMS = DeferredRegister.createItems(TechnicaFps.ID);

    public static final DeferredItem<Item> NOSE_BRIDGE = ITEMS.registerSimpleItem("nose_bridge");
    public static final DeferredItem<Item> HUD_LENS = ITEMS.registerSimpleItem("hud_lens");
    public static final DeferredItem<HudGogglesItem> HUD_GOGGLES =
            ITEMS.registerItem("hud_goggles", HudGogglesItem::new, new Item.Properties().stacksTo(1));

    public static void register(IEventBus modBus) {
        // What Create shows on the belt between two steps.
        ITEMS.registerSimpleItem("incomplete_nose_bridge", new Item.Properties().stacksTo(1));
        ITEMS.registerSimpleItem("incomplete_hud_goggles", new Item.Properties().stacksTo(1));
        ITEMS.register(modBus);
        modBus.addListener((BuildCreativeModeTabContentsEvent e) -> {
            if (e.getTabKey() != CreativeModeTabs.TOOLS_AND_UTILITIES) return;
            e.accept(NOSE_BRIDGE);
            e.accept(HUD_LENS);
            e.accept(HUD_GOGGLES);
        });
    }

    private FpsItems() {}
}
