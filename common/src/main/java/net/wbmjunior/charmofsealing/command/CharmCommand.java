package net.wbmjunior.charmofsealing.command;

import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.context.CommandContext;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.permissions.PermissionCheck;
import net.minecraft.server.permissions.Permissions;
import net.wbmjunior.charmofsealing.CharmOfSealing;
import net.wbmjunior.charmofsealing.config.CharmConfig;

/** /charmofsealing reload: rereads the config file without a restart. Needs op level 3, like /suc reload. */
public final class CharmCommand {
    /** How many times the command has reloaded the config. The self-test runs it and checks this. */
    public static int reloads;

    private CharmCommand() {}

    public static void register(CommandDispatcher<CommandSourceStack> dispatcher) {
        dispatcher.register(Commands.literal(CharmOfSealing.MOD_ID)
                .requires(Commands.hasPermission(new PermissionCheck.Require(Permissions.COMMANDS_ADMIN)))
                .then(Commands.literal("reload").executes(CharmCommand::reload)));
    }

    private static int reload(CommandContext<CommandSourceStack> ctx) {
        String problem = CharmConfig.reload();
        reloads++;
        for (ServerPlayer player : ctx.getSource().getServer().getPlayerList().getPlayers()) {
            CharmOfSealing.sendRules(player);
        }
        if (problem != null) {
            ctx.getSource().sendFailure(Component.literal("Reloaded " + CharmConfig.FILE_NAME + ", but: " + problem));
            return 0;
        }
        ctx.getSource().sendSuccess(() -> Component.literal("Reloaded " + CharmConfig.FILE_NAME), true);
        return 1;
    }
}
