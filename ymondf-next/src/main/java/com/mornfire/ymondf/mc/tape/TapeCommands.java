package com.mornfire.ymondf.mc.tape;

import com.mojang.brigadier.context.CommandContext;
import com.mornfire.ymondf.content.tape.TapeCatalog;
import com.mornfire.ymondf.mc.YmondfMod;
import com.mornfire.ymondf.mc.net.TapeListPayload;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.ChatFormatting;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.network.PacketDistributor;

/**
 * {@code /ymondf tape open|list}：把审听带卷目发送到客户端。
 */
public final class TapeCommands {
    private TapeCommands() {
    }

    public static int open(CommandContext<CommandSourceStack> context) {
        ServerPlayer player = context.getSource().getPlayer();
        if (player == null) {
            return 0;
        }
        TapeCatalog catalog = YmondfMod.services().find(TapeCatalog.class).orElse(null);
        if (catalog == null || catalog.volumes().isEmpty()) {
            context.getSource().sendFailure(Component.translatable("ymondf.tape.empty"));
            return 0;
        }
        List<String> ids = new ArrayList<>();
        List<Component> titles = new ArrayList<>();
        List<Integer> counts = new ArrayList<>();
        for (TapeCatalog.TapeVolume volume : catalog.volumes()) {
            ids.add(volume.id());
            titles.add(Component.translatable(volume.title()));
            counts.add(volume.lines().size());
        }
        PacketDistributor.sendToPlayer(player, new TapeListPayload(ids, titles, counts));
        return 1;
    }

    public static int list(CommandContext<CommandSourceStack> context) {
        TapeCatalog catalog = YmondfMod.services().find(TapeCatalog.class).orElse(null);
        if (catalog == null || catalog.volumes().isEmpty()) {
            context.getSource().sendFailure(Component.translatable("ymondf.tape.empty"));
            return 0;
        }
        for (TapeCatalog.TapeVolume volume : catalog.volumes()) {
            context.getSource().sendSuccess(() -> Component.translatable("ymondf.tape.list.line",
                    Component.translatable(volume.title()), volume.id(), volume.lines().size()), false);
        }
        return catalog.lineCount() > 0 ? 1 : 0;
    }
}
