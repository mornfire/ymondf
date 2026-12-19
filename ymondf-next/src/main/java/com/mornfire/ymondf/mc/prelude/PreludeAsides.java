package com.mornfire.ymondf.mc.prelude;

import com.mornfire.gmld.cutscene.Cutscenes;
import com.mornfire.gmld.dialogue.Dialogues;
import com.mornfire.ymondf.content.story.StoryContext;
import com.mornfire.ymondf.core.ModId;
import com.mornfire.ymondf.mc.progress.StoryProgressFlags;
import com.mornfire.ymondf.mc.story.McStoryContext;
import com.mornfire.ymondf.mc.world.SiteLocatorImpl;
import com.mornfire.ymondf.sim.progress.PlayerFlags;
import com.mornfire.ymondf.sim.progress.ProgressKeys;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.Level;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;

@EventBusSubscriber(modid = ModId.MOD_ID)
public final class PreludeAsides {
    private static final String NODE_DOOR = "ymondf:node.aside_door";
    private static final String NODE_PAPER = "ymondf:node.aside_paper";
    private static final String NODE_COUNT = "ymondf:node.aside_count";
    private static final String NODE_WELL = "ymondf:node.aside_well";
    private static final String NODE_THREE = "ymondf:node.aside_three";

    @SubscribeEvent
    public static void onPlayerTick(PlayerTickEvent.Post event) {
        if (!(event.getEntity() instanceof ServerPlayer player) || player.isSpectator()) {
            return;
        }
        if (player.tickCount % 20 != 0) {
            return;
        }
        if (!(player.level() instanceof ServerLevel level) || level.dimension() != Level.OVERWORLD) {
            return;
        }

        if (Cutscenes.isPlaying(player) || Dialogues.isTalking(player)) {
            return;
        }
        StoryContext context = new McStoryContext(player, level, new SiteLocatorImpl(level));
        PlayerFlags flags = StoryProgressFlags.of(player);
        if (!context.hasFlag(ProgressKeys.MUTATION)) {
            return;
        }
        if (near(context, "station_a", 40.0D)) {
            playOnce(player, flags, NODE_PAPER, "prelude_aside_paper");
        }
        if (!context.night()) {
            playOnce(player, flags, NODE_DOOR, "prelude_aside_door");
        }
        if (context.sanity() <= 80) {
            playOnce(player, flags, NODE_COUNT, "prelude_aside_count");
        }
        if (!context.night() && near(context, "well", 64.0D)) {
            playOnce(player, flags, NODE_WELL, "prelude_aside_well");
        }
        if (context.hasFlag("ymondf:npc_a_corridor")
                && context.hasFlag("ymondf:npc_b_corridor")
                && context.hasFlag("ymondf:npc_c_corridor")) {
            playOnce(player, flags, NODE_THREE, "prelude_aside_three");
        }
    }

    private static boolean near(StoryContext context, String site, double radius) {
        StoryContext.Pos at = context.site(site);
        StoryContext.Pos here = context.position();
        double dx = here.x() - at.x();
        double dz = here.z() - at.z();
        return dx * dx + dz * dz <= radius * radius;
    }

    private static void playOnce(ServerPlayer player, PlayerFlags flags, String nodeFlag,
            String dialogueId) {
        if (!flags.claim(nodeFlag)) {
            return;
        }
        if (!Dialogues.start(player,
                ResourceLocation.fromNamespaceAndPath(ModId.MOD_ID, dialogueId))) {

            flags.set(nodeFlag, false);
        }
    }

    private PreludeAsides() {
    }
}
