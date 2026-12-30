package dev.technica.fps.compat.controlify;

import dev.isxander.controlify.api.ControlifyApi;
import dev.isxander.controlify.api.bind.InputBinding;
import dev.isxander.controlify.bindings.BindContext;
import dev.isxander.controlify.bindings.ControlifyBindings;
import dev.isxander.controlify.bindings.input.AxisInput;
import dev.isxander.controlify.bindings.input.ButtonInput;
import dev.isxander.controlify.bindings.input.EmptyInput;
import dev.isxander.controlify.bindings.input.Input;
import dev.isxander.controlify.controller.ControllerEntity;
import dev.isxander.controlify.controller.input.ControllerStateView;
import dev.isxander.controlify.controller.input.GamepadInputs;
import dev.technica.fps.client.Pad;
import dev.technica.fps.client.PadControls;
import net.minecraft.resources.ResourceLocation;

import java.util.EnumMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;

/** Client only, and only with Controlify installed. Buttons go by position, so Xbox and PlayStation are the same. */
public final class ControlifyPad implements Pad {
    private static final Map<Button, Set<ResourceLocation>> BUTTONS = new EnumMap<>(Button.class);
    /** Controlify's own actions that stay its job, on the shooter layout's button. */
    private static final Map<String, Input> MOVED = Map.of(
            "jump", new ButtonInput(GamepadInputs.SOUTH_BUTTON),
            "sprint", new ButtonInput(GamepadInputs.LEFT_STICK_BUTTON),
            "attack", new AxisInput(GamepadInputs.RIGHT_TRIGGER_AXIS),
            "use", new AxisInput(GamepadInputs.LEFT_TRIGGER_AXIS),
            "pause", new ButtonInput(GamepadInputs.START_BUTTON));
    /** Sticks and gyro stay as the player set them, so left-handed players can still play. */
    private static final Set<String> KEPT = Set.of("walk_forward", "walk_backward", "strafe_left", "strafe_right",
            "look_up", "look_down", "look_left", "look_right", "gyro");
    private static final Set<ResourceLocation> USED = new HashSet<>();

    static {
        BUTTONS.put(Button.A, Set.of(GamepadInputs.SOUTH_BUTTON));
        BUTTONS.put(Button.B, Set.of(GamepadInputs.EAST_BUTTON));
        BUTTONS.put(Button.X, Set.of(GamepadInputs.WEST_BUTTON));
        BUTTONS.put(Button.Y, Set.of(GamepadInputs.NORTH_BUTTON));
        BUTTONS.put(Button.LB, Set.of(GamepadInputs.LEFT_SHOULDER_BUTTON));
        BUTTONS.put(Button.RB, Set.of(GamepadInputs.RIGHT_SHOULDER_BUTTON));
        BUTTONS.put(Button.LS, Set.of(GamepadInputs.LEFT_STICK_BUTTON));
        BUTTONS.put(Button.RS, Set.of(GamepadInputs.RIGHT_STICK_BUTTON));
        BUTTONS.put(Button.VIEW, Set.of(GamepadInputs.BACK_BUTTON, GamepadInputs.TOUCHPAD_1_BUTTON));
        BUTTONS.put(Button.LEFT, Set.of(GamepadInputs.DPAD_LEFT_BUTTON));
        BUTTONS.put(Button.DOWN, Set.of(GamepadInputs.DPAD_DOWN_BUTTON));
        BUTTONS.values().forEach(USED::addAll);
        MOVED.values().forEach(i -> USED.addAll(i.getRelevantInputs()));
        USED.add(GamepadInputs.DPAD_UP_BUTTON);
        USED.add(GamepadInputs.DPAD_RIGHT_BUTTON);
    }

    /** The input a binding is on right now. Buttons the layout doesn't use, such as paddles, keep what is on them. */
    public static Input swap(InputBinding binding, Input saved) {
        if (!PadControls.buttonsSwapped() || !binding.contexts().contains(BindContext.IN_GAME)) return saved;
        if (binding.id().getNamespace().equals("controlify")) {
            String name = binding.id().getPath();
            if (KEPT.contains(name)) return saved;
            Input moved = MOVED.get(name);
            if (moved != null) return moved;
        }
        return saved.getRelevantInputs().stream().anyMatch(USED::contains) ? EmptyInput.INSTANCE : saved;
    }

    private static ControllerEntity controller() {
        ControlifyApi api = ControlifyApi.get();
        return api.currentInputMode().isController() ? api.getCurrentController().orElse(null) : null;
    }

    @Override
    public Set<Button> down() {
        ControllerEntity controller = controller();
        if (controller == null || controller.input().isEmpty()) return null;
        ControllerStateView state = controller.input().get().stateNow();
        Set<Button> down = java.util.EnumSet.noneOf(Button.class);
        BUTTONS.forEach((button, inputs) -> {
            if (inputs.stream().anyMatch(state::isButtonDown)) down.add(button);
        });
        return down;
    }

    /** Controlify remembers a toggled sneak by itself. */
    @Override
    public void clearSneak() {
        ControllerEntity controller = controller();
        if (controller == null) return;
        InputBinding sneak = ControlifyBindings.SNEAK.onOrNull(controller);
        if (sneak != null) sneak.fakePress();
    }
}
