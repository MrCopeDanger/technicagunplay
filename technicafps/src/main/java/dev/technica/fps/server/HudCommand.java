package dev.technica.fps.server;

import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import dev.technica.fps.FpsConfig;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.arguments.EntityArgument;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;

import java.util.Collection;
import java.util.List;

import static net.minecraft.commands.Commands.argument;
import static net.minecraft.commands.Commands.literal;

/**
 * /hud, /hud on, /hud off: your own HUD. Anyone in their own singleplayer world, cheats or not, and operators. Others
 * can only switch a HUD they already have.
 * /hud on|off players, /hud everyone|goggles: operators.
 */
public final class HudCommand {
    public static void register(CommandDispatcher<CommandSourceStack> dispatcher) {
        dispatcher.register(literal("hud")
                .executes(c -> self(c.getSource(), !ServerHud.state(c.getSource().getPlayerOrException()).active()))
                .then(literal("on").executes(c -> self(c.getSource(), true))
                        .then(argument("players", EntityArgument.players()).requires(s -> s.hasPermission(2))
                                .executes(c -> set(c.getSource(), EntityArgument.getPlayers(c, "players"), true))))
                .then(literal("off").executes(c -> self(c.getSource(), false))
                        .then(argument("players", EntityArgument.players()).requires(s -> s.hasPermission(2))
                                .executes(c -> set(c.getSource(), EntityArgument.getPlayers(c, "players"), false))))
                .then(literal("everyone").requires(HudCommand::isAdmin)
                        .executes(c -> access(c.getSource(), FpsConfig.Access.EVERYONE)))
                .then(literal("goggles").requires(HudCommand::isAdmin)
                        .executes(c -> access(c.getSource(), FpsConfig.Access.GOGGLES))));
    }

    private static boolean isAdmin(CommandSourceStack s) {
        return s.hasPermission(2) || s.getPlayer() != null && s.getServer().isSingleplayerOwner(s.getPlayer().getGameProfile());
    }

    private static int self(CommandSourceStack s, boolean on) throws CommandSyntaxException {
        ServerPlayer player = s.getPlayerOrException();
        if (isAdmin(s)) return set(s, List.of(player), on);
        if (ServerHud.setOn(player, on)) return 1;
        s.sendFailure(Component.literal("You need HUD goggles for that"));
        return 0;
    }

    private static int set(CommandSourceStack s, Collection<ServerPlayer> players, boolean on) {
        for (ServerPlayer player : players) ServerHud.setGranted(player, on);
        s.sendSuccess(() -> Component.literal("HUD " + (on ? "on" : "off") + " for "
                + (players.size() == 1 ? players.iterator().next().getScoreboardName() : players.size() + " players")), true);
        return players.size();
    }

    private static int access(CommandSourceStack s, FpsConfig.Access access) {
        FpsConfig.ACCESS.set(access);
        FpsConfig.ACCESS.save();
        s.sendSuccess(() -> Component.literal(access == FpsConfig.Access.EVERYONE
                ? "Every player has the HUD now, no goggles needed" : "Only players with HUD goggles have the HUD now"), true);
        return 1;
    }

    private HudCommand() {}
}
