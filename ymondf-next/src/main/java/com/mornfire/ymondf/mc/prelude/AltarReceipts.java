package com.mornfire.ymondf.mc.prelude;

import com.mornfire.gmld.cutscene.Cutscenes;
import com.mornfire.ymondf.core.ModId;
import com.mornfire.ymondf.mc.progress.StoryProgressFlags;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import net.neoforged.neoforge.event.level.BlockEvent;

@EventBusSubscriber(modid = ModId.MOD_ID)
public final class AltarReceipts {
    private static final String NODE_PREFIX = "ymondf:node.";
    private static final String NODE_STONE = "altar_stone";
    private static final String NODE_AMETHYST = "altar_amethyst";
    private static final String SCENE_STONE = "prelude_altar_stone";
    private static final String SCENE_AMETHYST = "prelude_altar_amethyst";

    @SubscribeEvent
    public static void onRightClickBlock(PlayerInteractEvent.RightClickBlock event) {
        if (!(event.getEntity() instanceof ServerPlayer player)) {
            return;
        }
        if (!(event.getLevel() instanceof ServerLevel level) || level.dimension() != Level.OVERWORLD) {
            return;
        }
        if (!AltarSites.nearAltar(level, event.getPos())) {
            return;
        }
        BlockState state = level.getBlockState(event.getPos());
        if (state.is(Blocks.AMETHYST_BLOCK)) {
            receipt(player, NODE_AMETHYST, SCENE_AMETHYST);
        } else if (isStone(state)) {
            receipt(player, NODE_STONE, SCENE_STONE);
        }
    }

    @SubscribeEvent
    public static void onPlace(BlockEvent.EntityPlaceEvent event) {
        if (!(event.getEntity() instanceof ServerPlayer player)) {
            return;
        }
        if (!(player.level() instanceof ServerLevel level) || level.dimension() != Level.OVERWORLD) {
            return;
        }
        BlockState placed = event.getPlacedBlock();
        if (placed.is(Blocks.AMETHYST_BLOCK)) {
            receipt(player, NODE_AMETHYST, SCENE_AMETHYST);
        } else if (isStone(placed)) {
            receipt(player, NODE_STONE, SCENE_STONE);
        }
    }

    private static boolean isStone(BlockState state) {
        return state.is(Blocks.DEEPSLATE) || state.is(Blocks.DEEPSLATE_BRICKS)
                || state.is(Blocks.POLISHED_DEEPSLATE);
    }

    private static void receipt(ServerPlayer player, String node, String scene) {
        String key = NODE_PREFIX + node;
        if (!StoryProgressFlags.of(player).claim(key)) {
            return;
        }
        Cutscenes.play(player, ResourceLocation.fromNamespaceAndPath(ModId.MOD_ID, scene));
    }

    private AltarReceipts() {
    }
}
