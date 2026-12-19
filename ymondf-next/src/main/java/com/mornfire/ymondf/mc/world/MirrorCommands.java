package com.mornfire.ymondf.mc.world;

import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.context.CommandContext;
import com.mornfire.gmld.storystate.WorldState;
import com.mornfire.ymondf.content.world.MirrorRegion;
import com.mornfire.ymondf.content.world.MirrorRegionCatalog;
import com.mornfire.ymondf.core.ModId;
import com.mornfire.ymondf.mc.archive.KeyCommands;
import com.mornfire.ymondf.mc.prelude.PreludeCommands;
import com.mornfire.ymondf.mc.prelude.InterludeStage;
import java.util.Map;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.RegisterCommandsEvent;

/**
 * {@code /ymondf mirror ...}：镜像化的开关与检查命令，供调试与实机验收使用。
 *
 * <p>验收时用它代替剧情推进：先 {@code on} 看三处核对点是否换皮，
 * 走到井底看通道深处，再 {@code off} 确认能原样回来。
 */
@EventBusSubscriber(modid = ModId.MOD_ID)
public final class MirrorCommands {

    @SubscribeEvent
    public static void onRegisterCommands(RegisterCommandsEvent event) {
        event.getDispatcher().register(Commands.literal("ymondf")
                .then(Commands.literal("mirror")
                        .requires(source -> source.hasPermission(2))
                        .then(Commands.literal("status").executes(MirrorCommands::status))
                        .then(Commands.literal("on").executes(MirrorCommands::on))
                        .then(Commands.literal("off").executes(MirrorCommands::off))
                        .then(Commands.literal("apply").executes(MirrorCommands::apply))
                        .then(Commands.literal("restore").executes(MirrorCommands::restore)))
                .then(Commands.literal("key")
                        .requires(source -> source.hasPermission(2))
                        .then(Commands.literal("status").executes(KeyCommands::status))
                        .then(Commands.literal("grant")
                                .then(Commands.argument("part", StringArgumentType.word())
                                        .suggests(KeyCommands::suggest)
                                        .executes(KeyCommands::grant))))
                .then(Commands.literal("prelude")
                        .requires(source -> source.hasPermission(2))
                        .then(Commands.literal("reset").executes(PreludeCommands::reset)))
                .then(Commands.literal("elite")
                        .requires(source -> source.hasPermission(2))
                        .then(Commands.literal("spawn")
                                .then(Commands.argument("variant", StringArgumentType.word())
                                        .suggests(EliteCommands.SUGGEST)
                                        .executes(EliteCommands::spawn))))
                .then(Commands.literal("shell")
                        .requires(source -> source.hasPermission(2))
                        .then(Commands.literal("spawn").executes(ShellCommands::spawn)))
                .then(Commands.literal("acolyte")
                        .requires(source -> source.hasPermission(2))
                        .then(Commands.literal("spawn")
                                .then(Commands.argument("who", StringArgumentType.word())
                                        .suggests(AcolyteCommands.SUGGEST)
                                        .executes(AcolyteCommands::spawn))))
                .then(Commands.literal("interlude")
                        .requires(source -> source.hasPermission(2))
                        .then(Commands.literal("place").executes(InterludeStage::placeCommand))
                        .then(Commands.literal("status").executes(InterludeStage::statusCommand)))
                .then(Commands.literal("tape")
                        .then(Commands.literal("open")
                                .executes(com.mornfire.ymondf.mc.tape.TapeCommands::open))
                        .then(Commands.literal("list")
                                .executes(com.mornfire.ymondf.mc.tape.TapeCommands::list))));
    }

    private static int status(CommandContext<CommandSourceStack> context) {
        CommandSourceStack source = context.getSource();
        ServerLevel level = source.getLevel();
        boolean mirrored = WorldState.get(level).hasFlag(MirrorService.FLAG);
        MirrorData data = MirrorData.get(level);
        source.sendSuccess(() -> Component.literal(
                "[ymondf] 镜像化 flag=" + mirrored
                        + " mode=" + MirrorService.mode()
                        + " 夜晚倍率=" + MirrorEvents.nightStretch()
                        + " 待处理任务=" + MirrorService.pendingJobs()), false);

        MirrorRegionCatalog catalog = MirrorService.catalog();
        if (catalog == null) {
            source.sendSuccess(() -> Component.literal("[ymondf] 镜像区域未加载"), false);
            return 0;
        }
        for (MirrorRegion region : catalog.regions().values()) {
            boolean applied = data.isApplied(region.id());
            MirrorData.Applied state = data.applied(region.id());
            int blocks = state == null ? 0 : state.originals().size();
            source.sendSuccess(() -> Component.literal(
                    " - " + region.id()
                            + " anchor=" + region.anchor()
                            + " size=" + region.sizeX() + "x" + region.sizeY() + "x" + region.sizeZ()
                            + " flipX=" + region.flipX()
                            + " tier=" + (region.fullTier() ? "full" : "partial")
                            + " applied=" + applied
                            + " blocks=" + blocks), false);
        }
        return 1;
    }

    private static int on(CommandContext<CommandSourceStack> context) {
        CommandSourceStack source = context.getSource();
        boolean changed = WorldState.get(source.getLevel())
                .setFlag(MirrorService.FLAG, true);
        source.sendSuccess(() -> Component.literal(
                changed ? "[ymondf] 世界已镜像化，区域开始写入" : "[ymondf] 世界本来就是镜像态"), false);
        return 1;
    }

    private static int off(CommandContext<CommandSourceStack> context) {
        CommandSourceStack source = context.getSource();
        boolean changed = WorldState.get(source.getLevel())
                .setFlag(MirrorService.FLAG, false);
        source.sendSuccess(() -> Component.literal(
                changed ? "[ymondf] 镜像已撤销，方块按快照回滚" : "[ymondf] 世界本来就不是镜像态"), false);
        return 1;
    }

    private static int apply(CommandContext<CommandSourceStack> context) {
        CommandSourceStack source = context.getSource();
        WorldState.get(source.getLevel()).setFlag(MirrorService.FLAG, true);
        MirrorService.reconcile(source.getLevel());
        source.sendSuccess(() -> Component.literal("[ymondf] 已按当前模式补写缺失的镜像区域"), false);
        return 1;
    }

    private static int restore(CommandContext<CommandSourceStack> context) {
        CommandSourceStack source = context.getSource();
        ServerLevel level = source.getLevel();
        MirrorData data = MirrorData.get(level);
        int restored = 0;
        for (Map.Entry<String, MirrorData.Applied> entry : data.all().entrySet()) {
            if (entry.getValue().dimension().equals(level.dimension().location())) {
                restored += data.restore(level, entry.getKey());
            }
        }
        int restoredCount = restored;
        source.sendSuccess(() -> Component.literal(
                "[ymondf] 已按快照还原 " + restoredCount + " 格（flag 未改动）"), false);
        return 1;
    }

    private MirrorCommands() {
    }
}
