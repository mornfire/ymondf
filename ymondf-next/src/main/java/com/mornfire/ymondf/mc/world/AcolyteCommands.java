package com.mornfire.ymondf.mc.world;

import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import com.mojang.brigadier.suggestion.SuggestionProvider;
import com.mornfire.ymondf.mc.entity.AcolyteEntity;
import com.mornfire.ymondf.mc.entity.ModAcolyteEntities;
import java.util.Locale;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EntityType;

/**
 * 三助祭放置命令：{@code /ymondf acolyte spawn qi|lu|feng|all}（权限 2）。
 */
public final class AcolyteCommands {

    public static final SuggestionProvider<CommandSourceStack> SUGGEST =
            (context, builder) -> {
                builder.suggest("qi");
                builder.suggest("lu");
                builder.suggest("feng");
                builder.suggest("all");
                return builder.buildFuture();
            };

    private AcolyteCommands() {
    }

    public static int spawn(CommandContext<CommandSourceStack> context)
            throws CommandSyntaxException {
        CommandSourceStack source = context.getSource();
        ServerPlayer player = source.getPlayerOrException();
        String name = StringArgumentType.getString(context, "who").toLowerCase(Locale.ROOT);
        if (!(player.level() instanceof ServerLevel level)) {
            return 0;
        }
        int placed = 0;
        if (name.equals("all")) {
            placed += place(level, player, ModAcolyteEntities.QI.get(), 3.0D);
            placed += place(level, player, ModAcolyteEntities.LU.get(), 4.2D);
            placed += place(level, player, ModAcolyteEntities.FENG.get(), 5.4D);
        } else {
            EntityType<AcolyteEntity> type = switch (name) {
                case "qi" -> ModAcolyteEntities.QI.get();
                case "lu" -> ModAcolyteEntities.LU.get();
                case "feng" -> ModAcolyteEntities.FENG.get();
                default -> null;
            };
            if (type == null) {
                source.sendFailure(Component.literal(
                        "[ymondf] 未知助祭：" + name + "（qi / lu / feng / all）"));
                return 0;
            }
            placed += place(level, player, type, 3.0D);
        }
        if (placed == 0) {
            return 0;
        }
        final int total = placed;
        source.sendSuccess(() -> Component.literal(
                "[ymondf] 已放置助祭 " + name + "（" + total + " 位）于 " + player.blockPosition().offset(3, 0, 3)),
                true);
        return 1;
    }

    private static int place(ServerLevel level, ServerPlayer player, EntityType<AcolyteEntity> type,
                             double back) {
        AcolyteEntity acolyte = type.create(level);
        if (acolyte == null) {
            return 0;
        }
        double x = player.getX() + back;
        double z = player.getZ() + 3.0D;
        acolyte.moveTo(x, player.getY(), z, player.getYRot() + 180.0F, 0.0F);
        level.addFreshEntity(acolyte);
        return 1;
    }
}
