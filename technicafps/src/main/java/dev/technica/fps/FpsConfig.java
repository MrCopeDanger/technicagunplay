package dev.technica.fps;

import net.neoforged.neoforge.common.ModConfigSpec;

import java.util.List;

/** Server values say who gets the HUD, client values say how it looks. Both apply without a restart. */
public final class FpsConfig {
    public enum Access {
        /** Players wearing the goggles, or given the HUD with /hud. */
        GOGGLES,
        EVERYONE
    }

    public static final ModConfigSpec SERVER;
    public static final ModConfigSpec.EnumValue<Access> ACCESS;
    public static final ModConfigSpec.BooleanValue LOCK_KEYS;
    public static final ModConfigSpec.DoubleValue MELEE_DAMAGE, MELEE_RANGE;
    public static final ModConfigSpec.IntValue MELEE_COOLDOWN, BELT_ROUNDS;

    public static final ModConfigSpec CLIENT;
    public static final ModConfigSpec.DoubleValue SCALE, PANEL_OPACITY;
    public static final ModConfigSpec.ConfigValue<String> ACCENT;
    public static final ModConfigSpec.BooleanValue CROSSHAIR, HIT_MARKERS, DAMAGE_DIRECTION, COMPASS, HEALTH,
            HEALTH_ONLY_WHEN_HURT, WEAPON, SLOTS, LOW_HEALTH_EDGES, HIDE_JADE, CONTROLLER_LAYOUT, AUTO_RELOAD;
    public static final ModConfigSpec.ConfigValue<List<? extends String>> HIDDEN_LAYERS, ALLOWED_KEYS;

    static {
        var s = new ModConfigSpec.Builder();
        ACCESS = s.comment("GOGGLES: only players wearing HUD goggles, or given the HUD with /hud. EVERYONE: all players, no goggles needed")
                .defineEnum("access", Access.GOGGLES);
        LOCK_KEYS = s.comment("While the HUD is on, normal key bindings stop working and the shooter controls take over")
                .define("lockKeys", true);
        MELEE_DAMAGE = s.comment("Damage of a melee hit with a gun that has no melee attack of its own. A player has 20 health. 0 turns it off")
                .defineInRange("meleeDamage", 10.0, 0.0, 100.0);
        MELEE_RANGE = s.comment("Reach of that hit in blocks").defineInRange("meleeRange", 2.5, 1.0, 6.0);
        MELEE_COOLDOWN = s.comment("Ticks between two of those hits, 20 is a second").defineInRange("meleeCooldown", 15, 1, 100);
        BELT_ROUNDS = s.comment("Rounds a revolver with a belt loads each second. It holds 12. The gun mod's own speed is 1")
                .defineInRange("beltReloadRounds", 4, 1, 12);
        SERVER = s.build();

        var c = new ModConfigSpec.Builder();
        SCALE = c.comment("HUD size, on top of Minecraft's GUI scale").defineInRange("scale", 1.0, 0.5, 2.0);
        ACCENT = c.comment("Accent colour, RRGGBB").define("accentColor", "E0B050",
                o -> o instanceof String t && t.matches("[0-9a-fA-F]{6}"));
        PANEL_OPACITY = c.comment("Darkness of the panels behind text").defineInRange("panelOpacity", 0.5, 0.0, 1.0);
        CROSSHAIR = c.define("crosshair", true);
        HIT_MARKERS = c.define("hitMarkers", true);
        DAMAGE_DIRECTION = c.define("damageDirection", true);
        COMPASS = c.define("compass", true);
        HEALTH = c.define("health", true);
        HEALTH_ONLY_WHEN_HURT = c.define("healthOnlyWhenHurt", false);
        WEAPON = c.define("weapon", true);
        SLOTS = c.define("slots", true);
        LOW_HEALTH_EDGES = c.define("lowHealthEdges", true);
        HIDE_JADE = c.comment("Hide Jade's block and mob tooltip while the HUD is on").define("hideJade", true);
        AUTO_RELOAD = c.comment("Reload by itself when the gun is empty and there is ammo for it, while the HUD is on").define("autoReload", true);
        CONTROLLER_LAYOUT = c.comment("Shooter button layout on controllers while the HUD is on. Off: your own Controlify buttons stay")
                .define("controllerLayout", true);
        HIDDEN_LAYERS = c.comment("HUD layers of Minecraft and other mods to hide while the HUD is on. modid:* hides all of a mod's layers")
                .defineListAllowEmpty("hiddenLayers", List.of(
                        "minecraft:hotbar", "minecraft:crosshair", "minecraft:player_health", "minecraft:armor_level",
                        "minecraft:food_level", "minecraft:air_level", "minecraft:experience_bar",
                        "minecraft:experience_level", "minecraft:selected_item_name", "ntgl:ammo", "appleskin:*"),
                        () -> "", o -> o instanceof String t && t.matches("[a-z0-9_.-]+:(\\*|[a-z0-9_./-]+)"));
        ALLOWED_KEYS = c.comment("Names of normal key bindings that keep working while the HUD is on, unless a shooter control uses the same key")
                .defineListAllowEmpty("allowedKeys", List.of(
                        "key.chat", "key.command", "key.screenshot", "key.fullscreen", "key.push_to_talk", "key.whisper",
                        "key.mute_microphone", "key.technicamove.debug_hud"),
                        () -> "", o -> o instanceof String);
        CLIENT = c.build();
    }

    private FpsConfig() {}
}
