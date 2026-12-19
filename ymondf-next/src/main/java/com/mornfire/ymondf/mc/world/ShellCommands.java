package com.mornfire.ymondf.mc.world;

import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import com.mornfire.ymondf.mc.entity.ModArenaEntities;
import com.mornfire.ymondf.mc.entity.ShellEntity;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.EntityType;

public final class ShellCommands {

    private ShellCommands() {
    }

    public static int spawn(CommandContext<CommandSourceStack> context)
            throws CommandSyntaxException {
        CommandSourceStack source = context.getSource();
        var player = source.getPlayerOrException();
        if (!(player.level() instanceof ServerLevel level)) {
            return 0;
        }
        EntityType<ShellEntity> type = ModArenaEntities.SHELL.get();
        ShellEntity shell = type.create(level);
        if (shell == null) {
            return 0;
        }
        shell.moveTo(player.getX() + 6.0D, player.getY(), player.getZ() + 6.0D,
                player.getYRot() + 180.0F, 0.0F);
        level.addFreshEntity(shell);
        source.sendSuccess(() -> Component.translatable("ymondf.shell.spawned"), true);
        return 1;
    }
}
