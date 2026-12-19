package com.mornfire.ymondf.mc.world;

import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import com.mojang.brigadier.suggestion.SuggestionProvider;
import com.mornfire.ymondf.mc.entity.EliteEntity;
import com.mornfire.ymondf.mc.entity.ModEliteEntities;
import java.util.Locale;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.EntityType;

/**
 * 精英召唤调试命令：{@code /ymondf elite spawn gatekeeper|herald|namer}（权限 2）。
 *
 * <p>三只精英没有自然生成，验收时用它把目标摆到玩家跟前，配合
 * {@code /ymondf key status} 检查部件是否掉落。</p>
 */
public final class EliteCommands {

    public static final SuggestionProvider<CommandSourceStack> SUGGEST =
            (context, builder) -> {
                builder.suggest("gatekeeper");
                builder.suggest("herald");
                builder.suggest("namer");
        builder.suggest("namer_second");
                return builder.buildFuture();
            };

    private EliteCommands() {
    }

    public static int spawn(CommandContext<CommandSourceStack> context)
            throws CommandSyntaxException {
        CommandSourceStack source = context.getSource();
        var player = source.getPlayerOrException();
        String name = StringArgumentType.getString(context, "variant").toLowerCase(Locale.ROOT);
        EntityType<EliteEntity> type = switch (name) {
            case "gatekeeper" -> ModEliteEntities.GATEKEEPER.get();
            case "herald" -> ModEliteEntities.HERALD.get();
            case "namer" -> ModEliteEntities.NAMER.get();
            case "namer_second" -> ModEliteEntities.NAMER_SECOND.get();
            default -> null;
        };
        if (type == null) {
            source.sendFailure(Component.literal(
                    "[ymondf] 未知精英：" + name + "（gatekeeper / herald / namer / namer_second）"));
            return 0;
        }
        if (!(player.level() instanceof ServerLevel level)) {
            return 0;
        }
        EliteEntity elite = type.create(level);
        if (elite == null) {
            return 0;
        }
        elite.moveTo(player.getX() + 3.0D, player.getY(), player.getZ() + 3.0D,
                player.getYRot() + 180.0F, 0.0F);
        level.addFreshEntity(elite);
        source.sendSuccess(() -> Component.literal(
                "[ymondf] 已召唤精英 " + name + " 于 " + player.blockPosition().offset(3, 0, 3)),
                true);
        return 1;
    }
}
