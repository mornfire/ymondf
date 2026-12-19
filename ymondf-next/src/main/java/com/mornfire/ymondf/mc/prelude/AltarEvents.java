package com.mornfire.ymondf.mc.prelude;

import com.mornfire.gmld.cutscene.Cutscenes;
import com.mornfire.ymondf.content.archive.DossierData;
import com.mornfire.ymondf.core.ModId;
import com.mornfire.ymondf.core.TickScheduler;
import com.mornfire.ymondf.mc.YmondfMod;
import com.mornfire.ymondf.mc.archive.DossierArchive;
import com.mornfire.ymondf.mc.progress.StoryProgressFlags;
import com.mornfire.ymondf.mc.registry.ModDataComponents;
import com.mornfire.ymondf.mc.registry.ModItems;
import java.util.function.Supplier;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;

@EventBusSubscriber(modid = ModId.MOD_ID)
public final class AltarEvents {
    public static final String FLAG_ALTAR_OPEN = "ymondf:prelude_altar";
    public static final String FLAG_ARRIVED = "ymondf:prelude_arrived";
    public static final String FLAG_DIM = "ymondf:prelude_dim";

    public static final String FLAG_LAUNCHING = "ymondf:prelude_altar_launching";

    private static final String NODE_STONE = "ymondf:node.altar_stone";
    private static final String NODE_AMETHYST = "ymondf:node.altar_amethyst";

    private static final int MIDNIGHT = 18000;
    private static final int MIDNIGHT_WINDOW = 200;

    private static final int LAUNCH_DELAY = 340;

    private static final int KEEPER_REQUIRED = 5;

    private static final int[][] ALTAR_SITES = {
        {900, 0}, {-900, 0}, {0, 900}, {0, -900}, {760, -760}
    };
    private static final double ALTAR_RANGE = 96.0D;

    private static Supplier<Boolean> structureCheck;

    public static void setStructureCheck(Supplier<Boolean> check) {
        structureCheck = check;
    }

    @SubscribeEvent
    public static void onRightClickBlock(PlayerInteractEvent.RightClickBlock event) {
        if (!(event.getEntity() instanceof ServerPlayer player)) {
            return;
        }
        if (!(event.getLevel() instanceof ServerLevel level)) {
            return;
        }

        if (level.dimension() != Level.OVERWORLD) {
            return;
        }
        BlockPos pos = event.getPos();
        if (!level.getBlockState(pos).is(Blocks.LODESTONE)) {
            return;
        }
        StoryProgressFlags flags = StoryProgressFlags.of(player);

        if (flags.has(FLAG_ALTAR_OPEN) || flags.has(FLAG_LAUNCHING)) {
            return;
        }
        if (!flags.has(DreamSequence.FLAG_DREAM_DONE)) {
            tell(player, "ymondf.prelude.altar.not_ready");
            return;
        }
        if (!nearAltar(player)) {
            tell(player, "ymondf.prelude.altar.not_ready");
            return;
        }
        ItemStack dossier = heldDossier(player);
        if (dossier.isEmpty()) {
            tell(player, "ymondf.prelude.altar.need_dossier");
            return;
        }
        if (!flags.has(NODE_STONE) || !flags.has(NODE_AMETHYST)) {
            tell(player, "ymondf.prelude.altar.need_records");
            return;
        }

        DossierArchive archive = YmondfMod.services().find(DossierArchive.class).orElse(null);
        if (archive == null || archive.archivedKeeperPages(player) < KEEPER_REQUIRED) {
            tell(player, "ymondf.prelude.altar.need_records");
            return;
        }
        Component reason = structureProblem(level, pos);
        if (reason != null) {
            player.displayClientMessage(reason, true);
            return;
        }
        if (!isMidnight(level)) {
            tell(player, "ymondf.prelude.altar.not_midnight");

            if (!flags.has(FLAG_DIM)) {
                flags.set(FLAG_DIM, true);
                Cutscenes.play(player,
                        ResourceLocation.fromNamespaceAndPath(ModId.MOD_ID, "prelude_dim"));
            }
            return;
        }

        flags.set(FLAG_LAUNCHING, true);

        Cutscenes.play(player,
                ResourceLocation.fromNamespaceAndPath(ModId.MOD_ID, "prelude_altar"));
        YmondfMod.services().get(TickScheduler.class)
                .after(LAUNCH_DELAY, () -> startBlackHole(player, pos));
    }

    private static void startBlackHole(ServerPlayer player, BlockPos pos) {
        if (player.isRemoved() || player.hasDisconnected() || player.isDeadOrDying()) {
            clearLaunching(player);
            return;
        }
        if (!BlackHoleSequence.start(player, pos)) {

            clearLaunching(player);
        }
    }

    @SubscribeEvent
    public static void onPlayerLoggedIn(PlayerEvent.PlayerLoggedInEvent event) {
        if (event.getEntity() instanceof ServerPlayer player) {
            clearLaunching(player);
        }
    }

    @SubscribeEvent
    public static void onPlayerRespawn(PlayerEvent.PlayerRespawnEvent event) {
        if (event.getEntity() instanceof ServerPlayer player) {
            clearLaunching(player);
        }
    }

    public static void clearLaunching(ServerPlayer player) {
        StoryProgressFlags.of(player).set(FLAG_LAUNCHING, false);
    }

    private static boolean isMidnight(Level level) {
        int time = (int) (level.getDayTime() % 24000L);
        return time >= MIDNIGHT && time <= MIDNIGHT + MIDNIGHT_WINDOW;
    }

    private static boolean nearAltar(ServerPlayer player) {
        for (int[] site : ALTAR_SITES) {
            double dx = player.getX() - site[0];
            double dz = player.getZ() - site[1];
            if (dx * dx + dz * dz <= ALTAR_RANGE * ALTAR_RANGE) {
                return true;
            }
        }
        return false;
    }

    private static ItemStack heldDossier(ServerPlayer player) {
        if (player.getMainHandItem().is(ModItems.DOSSIER.get())) {
            return player.getMainHandItem();
        }
        if (player.getOffhandItem().is(ModItems.DOSSIER.get())) {
            return player.getOffhandItem();
        }
        return ItemStack.EMPTY;
    }

    private static Component structureProblem(ServerLevel level, BlockPos lodestone) {
        Supplier<Boolean> external = structureCheck;
        if (external != null) {
            return external.get() ? null : Component.translatable("ymondf.altar.center_not_lodestone");
        }
        int radius = 4;
        for (int x : new int[]{lodestone.getX() - radius, lodestone.getX() + radius}) {
            for (int z : new int[]{lodestone.getZ() - radius, lodestone.getZ() + radius}) {
                if (!level.isLoaded(new BlockPos(x, lodestone.getY(), z))) {
                    return Component.translatable("ymondf.altar.chunk_unloaded");
                }
            }
        }
        if (!level.getBlockState(lodestone).is(Blocks.LODESTONE)) {
            return Component.translatable("ymondf.altar.center_not_lodestone");
        }
        BlockPos.MutableBlockPos cursor = new BlockPos.MutableBlockPos();
        int baseY = lodestone.getY() - 1;
        int missingBase = 0;
        for (int dx = -radius; dx <= radius; dx++) {
            for (int dz = -radius; dz <= radius; dz++) {
                var block = level.getBlockState(cursor.set(lodestone.getX() + dx, baseY,
                        lodestone.getZ() + dz)).getBlock();
                if (block != Blocks.DEEPSLATE && block != Blocks.DEEPSLATE_BRICKS
                        && block != Blocks.POLISHED_DEEPSLATE) {
                    missingBase++;
                }
            }
        }
        int missingCorner = 0;
        for (int sx : new int[]{-radius, radius}) {
            for (int sz : new int[]{-radius, radius}) {
                if (!level.getBlockState(cursor.set(lodestone.getX() + sx, lodestone.getY(),
                        lodestone.getZ() + sz)).is(Blocks.AMETHYST_BLOCK)) {
                    missingCorner++;
                }
            }
        }
        if (missingBase > 0 && missingCorner > 0) {
            return Component.translatable("ymondf.altar.base_and_corners", missingBase, missingCorner);
        }
        if (missingBase > 0) {
            return Component.translatable("ymondf.altar.base_only", missingBase);
        }
        if (missingCorner > 0) {
            return Component.translatable("ymondf.altar.corners_only", missingCorner);
        }
        return null;
    }

    private static void tell(ServerPlayer player, String key) {
        player.displayClientMessage(Component.translatable(key), true);
    }

    private AltarEvents() {
    }
}
