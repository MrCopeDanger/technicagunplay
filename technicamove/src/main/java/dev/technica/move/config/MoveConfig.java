package dev.technica.move.config;

import com.electronwill.nightconfig.core.CommentedConfig;
import com.electronwill.nightconfig.toml.TomlParser;
import dev.technica.move.movement.MovementTuning;
import dev.technica.move.server.ServerMovement;
import net.minecraft.server.MinecraftServer;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.ModContainer;
import net.neoforged.fml.config.ModConfig;
import net.neoforged.fml.event.config.ModConfigEvent;
import net.neoforged.neoforge.common.ModConfigSpec;
import net.neoforged.neoforge.server.ServerLifecycleHooks;

import java.io.Reader;
import java.lang.reflect.RecordComponent;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Server config holding every {@link MovementTuning} field under the field's own name.
 * NeoForge only sends server configs at login, so live changes go out in our own payload.
 */
public final class MoveConfig {
    private static final RecordComponent[] FIELDS = MovementTuning.class.getRecordComponents();
    private static final ModConfigSpec.Builder BUILDER = new ModConfigSpec.Builder();
    private static final Map<String, ModConfigSpec.ConfigValue<?>> VALUES = new LinkedHashMap<>();
    private static final Map<String, String> COMMENTS = new HashMap<>();

    static {
        BUILDER.comment("Movement tuning. Speeds are multiples of sprint speed, times are ticks (20 per second).",
                "Changes apply without a restart, on save or with /movement reload.");
        num("slideBoost", 0.5, 4, "Speed at the start of a slide");
        num("slideFriction", 0.5, 1, "Part of the speed KEPT every tick of a slide. 1 loses none, lower stops you sooner");
        num("slideMaxTicks", 1, 200, "Longest slide");
        num("slideCooldownTicks", 0, 200, "Wait between slides. Ignored on a successful chain");
        num("slideJumpRetention", 0, 1.5, "Part of the slide speed kept by a slide jump");
        num("airDrag", 0.5, 1, "Part of the speed KEPT every tick in the air after a slide jump. 1 loses none, 0.5 halves it every tick");
        num("airDragWhileAiming", 0.5, 1, "Same as airDrag, while aiming");
        num("chainWindowTicks", 0, 40, "Ticks after landing in which a slide still chains");
        num("chainBoost", 0.5, 2, "Speed multiplier on a chained slide");
        num("maxHorizontalSpeed", 1, 5, "Speed cap. No boost goes past it");
        num("sidewaysSprintMultiplier", 0.1, 1.5, "Sprint speed when moving sideways");
        num("backwardSprintMultiplier", 0.1, 1.5, "Sprint speed when moving backward");
        bool("slopeBonus", MovementTuning.DEFAULT.slopeBonus(), "Downhill slides gain speed, up to the cap");
        num("slopeAccel", 0, 0.5, "Speed gained per tick on a one block per block slope");
        num("slideBufferTicks", 0, 20, "How long a slide press waits on the ground. Pressed in the air it waits for the landing");
        num("slideMinStartSpeed", 0, 2, "Slowest speed that can start a slide");
        num("slideEndSpeed", 0, 2, "A slide ends below this speed");
        num("slideSteerDegrees", 0, 45, "Steering per tick while sliding, degrees");
        num("airSteerDegrees", 0, 45, "Steering per tick in the air, degrees");
        num("diveBoost", 0.5, 4, "Speed at the start of a dive");
        num("diveUpwardSpeed", 0, 1, "Upward speed of a dive, blocks per tick");
        num("proneRecoveryTicks", 0, 100, "Shortest time prone after a dive lands. Holding dive stays prone longer");
        num("proneFriction", 0, 1, "Part of the speed KEPT every tick while sliding on the belly. 1 loses none");
        num("slideHeight", 0.6, 1.5, "Hitbox height while sliding, blocks");
        num("slideEyeHeight", 0.2, 1.4, "Eye height while sliding, blocks");
        num("speedTolerance", 0, 2, "Slack over the speed cap before the server corrects a player (0.15 is 15%)");
        num("diveDrag", 0.5, 1, "Part of the speed KEPT every tick in the air during a dive. 1 loses none");
        num("proneCrawlSpeed", 0, 1, "Crawling speed while prone");
        num("leanDistance", 0, 0.6, "How far a peek moves your view and shots sideways, blocks");
        num("sprintSpeed", 0.5, 3, "Sprint speed, as a multiple of vanilla's. Slides, dives and the speed cap scale with it, walking does not");
        bool("tacSprintEnabled", MovementTuning.DEFAULT.tacSprintEnabled(), "Tac sprint: press sprint again while sprinting to run faster for a short time");
        num("tacSprintSpeed", 1, 3, "Speed of a tac sprint");
        num("tacSprintTicks", 1, 1200, "Longest tac sprint, from a full charge");
        num("tacSprintRechargeTicks", 1, 6000, "Time to recharge an empty tac sprint. After a shorter one it takes less");
        int i = 0;
        for (String name : VALUES.keySet())
            if (i >= FIELDS.length || !FIELDS[i++].getName().equals(name))
                throw new IllegalStateException("Setting out of step with MovementTuning: " + name);
        if (i != FIELDS.length) throw new IllegalStateException("MovementTuning field without a setting: " + FIELDS[i]);
    }

    private static final ModConfigSpec SPEC = BUILDER.build();

    private static ModConfig config;
    private static volatile MovementTuning local = MovementTuning.DEFAULT;
    /** Set only on a client connected to a server in another process. */
    private static volatile MovementTuning remote;

    public static void register(IEventBus modBus, ModContainer container) {
        container.registerConfig(ModConfig.Type.SERVER, SPEC);
        modBus.addListener(ModConfigEvent.Loading.class, MoveConfig::onLoad);
        modBus.addListener(ModConfigEvent.Reloading.class, MoveConfig::onLoad);
        modBus.addListener(ModConfigEvent.Unloading.class, e -> {
            if (e.getConfig().getSpec() == SPEC) local = MovementTuning.DEFAULT;
        });
    }

    /** Values in force: the server's own on the server, the synced ones on a client. */
    public static MovementTuning tuning() {
        MovementTuning r = remote;
        return r != null ? r : local;
    }

    /** Client only: values sent by a remote server, or null after disconnecting. */
    public static void setRemote(MovementTuning tuning) {
        remote = tuning;
        if (tuning == null && ServerLifecycleHooks.getCurrentServer() == null) local = MovementTuning.DEFAULT;
    }

    /** May run on the config watcher's thread. */
    private static void onLoad(ModConfigEvent event) {
        if (event.getConfig().getSpec() != SPEC) return;
        config = event.getConfig();
        double[] values = new double[FIELDS.length];
        int i = 0;
        for (var value : VALUES.values()) values[i++] = toDouble(value.get());
        MovementTuning next = fromArray(values);
        if (next.equals(local)) return;
        local = next;
        MinecraftServer server = ServerLifecycleHooks.getCurrentServer();
        if (server != null) server.execute(() -> ServerMovement.tuningChanged(server));
    }

    // Commands

    public static Collection<String> settings() {
        return Collections.unmodifiableSet(VALUES.keySet());
    }

    public static String get(String setting) {
        var value = VALUES.get(setting);
        if (value == null) throw new IllegalArgumentException("Unknown setting: " + setting);
        return String.valueOf(value.get());
    }

    /** What a setting does and its default, for people changing it in game. */
    public static String describe(String setting) {
        String text = COMMENTS.getOrDefault(setting, "");
        if (setting.endsWith("Boost") && !setting.equals("chainBoost")
                && Double.parseDouble(get(setting)) > local.maxHorizontalSpeed())
            text += ". Limited to maxHorizontalSpeed, now " + local.maxHorizontalSpeed();
        return text + " (default " + VALUES.get(setting).getDefault() + ")";
    }

    /** Like get, for keys from the file that may not be settings at all. */
    public static String lookup(String key) {
        return VALUES.containsKey(key) ? get(key) : "removed";
    }

    /** Changes one setting, saves the file and tells the clients. Throws IllegalArgumentException with a readable reason. */
    @SuppressWarnings("unchecked")
    public static void set(String setting, String text) {
        var value = VALUES.get(setting);
        if (value == null) throw new IllegalArgumentException("Unknown setting: " + setting);
        if (!SPEC.isLoaded()) throw new IllegalArgumentException("The config is not loaded");
        Object parsed;
        try {
            parsed = switch (value.getDefault()) {
                case Boolean b when text.equals("true") || text.equals("false") -> Boolean.valueOf(text);
                case Integer n -> Integer.valueOf(text);
                case Double d -> Double.valueOf(text);
                default -> throw new NumberFormatException();
            };
        } catch (NumberFormatException e) {
            throw new IllegalArgumentException(setting + " needs a " + switch (value.getDefault()) {
                case Boolean b -> "true or false";
                case Integer n -> "whole number";
                default -> "number";
            });
        }
        var range = value.getSpec().getRange();
        if (range != null && !range.test(parsed))
            throw new IllegalArgumentException(setting + " must be within " + range);
        ((ModConfigSpec.ConfigValue<Object>) value).set(parsed);
        SPEC.save();
    }

    /** Reads the file again now. Returns the keys that were invalid and got corrected. */
    public static List<String> reload() throws Exception {
        if (config == null || !SPEC.isLoaded()) throw new IllegalStateException("The config is not loaded");
        CommentedConfig file;
        try (Reader reader = Files.newBufferedReader(config.getFullPath())) {
            file = new TomlParser().parse(reader);
        }
        List<String> corrected = new ArrayList<>();
        SPEC.correct(file, (action, path, before, after) -> corrected.add(String.join(".", path)));
        VALUES.forEach((name, value) -> copy(value, file.get(name)));
        SPEC.save();
        return corrected;
    }

    @SuppressWarnings("unchecked")
    private static void copy(ModConfigSpec.ConfigValue<?> value, Object raw) {
        Object typed = value.getDefault() instanceof Double ? (Object) ((Number) raw).doubleValue()
                : value.getDefault() instanceof Integer ? (Object) ((Number) raw).intValue() : raw;
        ((ModConfigSpec.ConfigValue<Object>) value).set(typed);
    }

    // Tuning as numbers in field order, for the config and the network

    public static double[] toArray(MovementTuning tuning) {
        try {
            double[] values = new double[FIELDS.length];
            for (int i = 0; i < values.length; i++) values[i] = toDouble(FIELDS[i].getAccessor().invoke(tuning));
            return values;
        } catch (ReflectiveOperationException e) {
            throw new IllegalStateException(e);
        }
    }

    public static MovementTuning fromArray(double[] values) {
        if (values.length != FIELDS.length) throw new IllegalArgumentException("Wrong number of tuning values");
        try {
            Class<?>[] types = new Class<?>[FIELDS.length];
            Object[] args = new Object[FIELDS.length];
            for (int i = 0; i < types.length; i++) {
                types[i] = FIELDS[i].getType();
                args[i] = types[i] == boolean.class ? (Object) (values[i] != 0)
                        : types[i] == int.class ? (Object) (int) values[i] : (Object) values[i];
            }
            return MovementTuning.class.getDeclaredConstructor(types).newInstance(args);
        } catch (ReflectiveOperationException e) {
            throw new IllegalStateException(e);
        }
    }

    private static double toDouble(Object value) {
        return value instanceof Boolean b ? (b ? 1 : 0) : ((Number) value).doubleValue();
    }

    private static void bool(String name, boolean fallback, String comment) {
        COMMENTS.put(name, comment);
        VALUES.put(name, BUILDER.comment(comment).define(name, fallback));
    }

    private static void num(String name, double min, double max, String comment) {
        Object fallback;
        try {
            fallback = MovementTuning.class.getMethod(name).invoke(MovementTuning.DEFAULT);
        } catch (ReflectiveOperationException e) {
            throw new IllegalStateException(e);
        }
        BUILDER.comment(comment);
        COMMENTS.put(name, comment);
        VALUES.put(name, fallback instanceof Integer n
                ? BUILDER.defineInRange(name, n, (int) min, (int) max)
                : BUILDER.defineInRange(name, (double) fallback, min, max));
    }

    private MoveConfig() {}
}
