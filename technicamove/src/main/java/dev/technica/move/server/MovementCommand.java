package dev.technica.move.server;

import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.builder.RequiredArgumentBuilder;
import com.mojang.brigadier.context.CommandContext;
import dev.technica.move.config.MoveConfig;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.SharedSuggestionProvider;
import net.minecraft.network.chat.Component;

import static net.minecraft.commands.Commands.argument;
import static net.minecraft.commands.Commands.literal;

/** /movement reload, get [setting], set setting value. */
final class MovementCommand {
    static void register(CommandDispatcher<CommandSourceStack> dispatcher) {
        dispatcher.register(literal("movement").requires(s -> s.hasPermission(2))
                .then(literal("reload").executes(MovementCommand::reload))
                .then(literal("get").executes(MovementCommand::getAll).then(setting().executes(MovementCommand::get)))
                .then(literal("set").then(setting()
                        .then(argument("value", StringArgumentType.word()).executes(MovementCommand::set)))));
    }

    private static RequiredArgumentBuilder<CommandSourceStack, String> setting() {
        return argument("setting", StringArgumentType.word())
                .suggests((c, b) -> SharedSuggestionProvider.suggest(MoveConfig.settings(), b));
    }

    private static int reload(CommandContext<CommandSourceStack> c) {
        try {
            var corrected = MoveConfig.reload();
            say(c, corrected.isEmpty() ? "Movement values reloaded"
                    : "Movement values reloaded. These were invalid and were corrected: "
                            + String.join(", ", corrected.stream().map(n -> n + " = " + MoveConfig.lookup(n)).toList()));
            return 1;
        } catch (Exception e) {
            return fail(c, "The file can't be read, NeoForge will back it up and restore the defaults: " + e.getMessage());
        }
    }

    private static int getAll(CommandContext<CommandSourceStack> c) {
        MoveConfig.settings().forEach(name -> say(c, name + " = " + MoveConfig.get(name)));
        return 1;
    }

    private static int get(CommandContext<CommandSourceStack> c) {
        String name = StringArgumentType.getString(c, "setting");
        try {
            say(c, name + " = " + MoveConfig.get(name) + "\n" + MoveConfig.describe(name));
            return 1;
        } catch (IllegalArgumentException e) {
            return fail(c, e.getMessage());
        }
    }

    private static int set(CommandContext<CommandSourceStack> c) {
        String name = StringArgumentType.getString(c, "setting");
        try {
            String before = MoveConfig.get(name);
            MoveConfig.set(name, StringArgumentType.getString(c, "value"));
            c.getSource().sendSuccess(() -> Component.literal(name + ": " + before + " -> " + MoveConfig.get(name)), true);
            say(c, MoveConfig.describe(name));
            return 1;
        } catch (IllegalArgumentException e) {
            return fail(c, e.getMessage());
        }
    }

    private static void say(CommandContext<CommandSourceStack> c, String text) {
        c.getSource().sendSuccess(() -> Component.literal(text), false);
    }

    private static int fail(CommandContext<CommandSourceStack> c, String text) {
        c.getSource().sendFailure(Component.literal(text));
        return 0;
    }

    private MovementCommand() {}
}
