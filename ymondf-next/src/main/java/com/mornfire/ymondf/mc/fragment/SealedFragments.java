package com.mornfire.ymondf.mc.fragment;

import com.mornfire.gmld.cutscene.Cutscenes;
import com.mornfire.ymondf.core.ModId;
import com.mornfire.ymondf.core.TickScheduler;
import com.mornfire.ymondf.mc.YmondfMod;
import com.mornfire.ymondf.mc.progress.StoryProgressFlags;
import com.mornfire.ymondf.mc.registry.ModDataComponents;
import com.mornfire.ymondf.mc.registry.ModItems;
import com.mornfire.ymondf.mc.world.SiteData;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.MapItem;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.saveddata.maps.MapItemSavedData;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.server.ServerStoppingEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;

@EventBusSubscriber(modid = ModId.MOD_ID)
public final class SealedFragments {

    public static final String[] IDS = {"a1", "a2", "b1", "b2", "c1"};
    public static final String FLAG_DONE = "ymondf:sealed_map_done";
    private static final String FLAG_MAP_GIVEN = "ymondf:sealed_map_given";

    private static final String FLAG_JOINED = "ymondf:prelude_joined";

    private static final String FLAG_NODE_JOIN = "ymondf:node.join";
    private static final ResourceLocation PRELUDE_JOIN =
            ResourceLocation.fromNamespaceAndPath(ModId.MOD_ID, "prelude_join");

    private static final int PIECES = 5;
    private static final int STEP_TICKS = 10;
    private static final int STEPS = 12;
    private static final double RADIUS = 1.9D;

    private static final String PIECE_TAG = "ymondf_sealed_piece";

    private static final int MAP_SAMPLES = 14;

    @SubscribeEvent
    public static void onPlayerTick(PlayerTickEvent.Post event) {
        if (!(event.getEntity() instanceof ServerPlayer player) || player.tickCount % 20 != 0) {
            return;
        }
        StoryProgressFlags flags = StoryProgressFlags.of(player);
        if (flags.has(FLAG_DONE)) {
            return;
        }
        List<Integer> slots = heldSeals(player);
        if (slots.size() < PIECES) {
            return;
        }
        begin(player, slots, flags);
    }

    private static List<Integer> heldSeals(ServerPlayer player) {
        List<Integer> slots = new ArrayList<>();
        for (String id : IDS) {
            int slot = find(player, id);
            if (slot < 0) {
                return List.of();
            }
            slots.add(slot);
        }
        return slots;
    }

    private static int find(ServerPlayer player, String id) {
        for (int slot = 0; slot < player.getInventory().getContainerSize(); slot++) {
            ItemStack stack = player.getInventory().getItem(slot);
            if (stack.is(ModItems.FRAGMENT.get())
                    && id.equals(stack.get(ModDataComponents.SEALED_FRAGMENT.get()))) {
                return slot;
            }
        }
        return -1;
    }

    private static void begin(ServerPlayer player, List<Integer> slots, StoryProgressFlags flags) {
        ServerLevel level = player.serverLevel();
        flags.set(FLAG_DONE, true);
        for (int slot : slots) {
            player.getInventory().setItem(slot, ItemStack.EMPTY);
        }
        player.getInventory().setChanged();
        player.displayClientMessage(Component.translatable("ymondf.sealed.begin"), false);
        level.playSound(null, player.blockPosition(), SoundEvents.ENCHANTMENT_TABLE_USE,
                SoundSource.PLAYERS, 1.4F, 1.1F);

        Vec3 facing = player.getLookAngle();
        Vec3 right = new Vec3(-facing.z, 0.0D, facing.x).normalize();
        Vec3 base = player.position().add(facing.scale(2.2D)).add(0.0D, 1.15D, 0.0D);
        List<ItemEntity> pieces = new ArrayList<>();
        for (int index = 0; index < PIECES; index++) {
            double angle = Math.PI * 2.0D * index / PIECES;
            Vec3 at = base.add(right.scale(Math.cos(angle) * RADIUS))
                    .add(0.0D, Math.sin(angle) * 0.45D, 0.0D);
            ItemStack stack = new ItemStack(ModItems.FRAGMENT.get());
            stack.set(ModDataComponents.SEALED_FRAGMENT.get(), IDS[index]);
            ItemEntity entity = new ItemEntity(level, at.x, at.y, at.z, stack);
            entity.setNoGravity(true);
            entity.setInvulnerable(true);
            entity.setNeverPickUp();
            entity.addTag(PIECE_TAG);
            entity.setDeltaMovement(Vec3.ZERO);
            level.addFreshEntity(entity);
            pieces.add(entity);
        }

        TickScheduler scheduler = YmondfMod.services().get(TickScheduler.class);
        for (int step = 0; step < STEPS; step++) {
            int index = step;
            int delay = step * STEP_TICKS;
            if (delay <= 0) {
                style(level, player, pieces, index);
            } else {
                scheduler.after(delay, () -> style(level, player, pieces, index));
            }
        }
        scheduler.after(STEPS * STEP_TICKS, () -> finish(level, player, pieces, flags));
    }

    private static void style(ServerLevel level, ServerPlayer player, List<ItemEntity> pieces,
                              int step) {
        if (abandonIfGone(player, pieces)) {
            return;
        }
        double angle = Math.PI * 2.0D * step / STEPS;
        for (int index = 0; index < pieces.size(); index++) {
            ItemEntity piece = pieces.get(index);
            if (!piece.isAlive()) {
                continue;
            }
            double offset = angle + index * 0.35D;
            piece.setPos(
                    piece.getX() + Math.cos(offset) * 0.12D,
                    piece.getY() + Math.sin(offset) * 0.05D,
                    piece.getZ() + Math.sin(offset) * 0.12D);
            level.sendParticles(ParticleTypes.END_ROD, piece.getX(), piece.getY() + 0.1D,
                    piece.getZ(), 3, 0.1D, 0.1D, 0.1D, 0.01D);
        }
        level.sendParticles(ParticleTypes.ENCHANT, player.getX(), player.getY() + 1.0D,
                player.getZ(), 12, 1.2D, 0.6D, 1.2D, 0.2D);
        if (step == STEPS / 2) {
            level.playSound(null, player.blockPosition(), SoundEvents.AMETHYST_BLOCK_CHIME,
                    SoundSource.PLAYERS, 1.0F, 1.6F);
        }
    }

    private static void finish(ServerLevel level, ServerPlayer player, List<ItemEntity> pieces,
                               StoryProgressFlags flags) {
        if (abandonIfGone(player, pieces)) {
            return;
        }
        for (ItemEntity piece : pieces) {
            if (piece.isAlive()) {
                level.sendParticles(ParticleTypes.POOF, piece.getX(), piece.getY(), piece.getZ(),
                        14, 0.3D, 0.3D, 0.3D, 0.02D);
                piece.discard();
            }
        }
        level.sendParticles(ParticleTypes.FLASH, player.getX(), player.getY() + 1.2D, player.getZ(),
                2, 0.0D, 0.0D, 0.0D, 0.0D);
        level.sendParticles(ParticleTypes.END_ROD, player.getX(), player.getY() + 1.2D,
                player.getZ(), 60, 1.6D, 1.2D, 1.6D, 0.06D);
        level.playSound(null, player.blockPosition(), SoundEvents.ENDER_DRAGON_GROWL,
                SoundSource.PLAYERS, 0.6F, 1.8F);

        giveMap(player, flags);
        playJoinCutscene(player, flags);
        player.displayClientMessage(Component.translatable("ymondf.sealed.done"), false);
    }

    private static void playJoinCutscene(ServerPlayer player, StoryProgressFlags flags) {
        if (flags.has(FLAG_JOINED)) {
            return;
        }
        Cutscenes.play(player, PRELUDE_JOIN);
        flags.set(FLAG_NODE_JOIN, true);
        flags.set(FLAG_JOINED, true);
    }

    private static void giveMap(ServerPlayer player, StoryProgressFlags flags) {
        if (flags.has(FLAG_MAP_GIVEN)) {
            return;
        }
        flags.set(FLAG_MAP_GIVEN, true);
        ServerLevel level = player.serverLevel();
        BlockPos well = SiteData.get(level).get("well");
        ItemStack map = MapItem.create(level, well.getX(), well.getZ(), (byte) 1, false, false);
        fillMapPreview(level, map, well.getX(), well.getZ());
        map.set(DataComponents.CUSTOM_NAME,
                Component.translatable("ymondf.map.joined.title")
                        .withStyle(ChatFormatting.GOLD));
        if (!player.getInventory().add(map)) {
            player.drop(map, false);
        }
    }

    private static boolean abandonIfGone(ServerPlayer player, List<ItemEntity> pieces) {
        if (!player.isRemoved() && !player.hasDisconnected() && !player.isDeadOrDying()) {
            return false;
        }
        for (ItemEntity piece : pieces) {
            if (piece.isAlive()) {
                piece.discard();
            }
        }
        return true;
    }

    private static void reissueMap(ServerPlayer player) {
        StoryProgressFlags flags = StoryProgressFlags.of(player);
        if (!flags.has(FLAG_DONE) || flags.has(FLAG_MAP_GIVEN)) {
            return;
        }
        giveMap(player, flags);
        player.displayClientMessage(Component.translatable("ymondf.sealed.done"), false);
    }

    @SubscribeEvent
    public static void onPlayerLoggedIn(PlayerEvent.PlayerLoggedInEvent event) {
        if (event.getEntity() instanceof ServerPlayer player) {
            reissueMap(player);
        }
    }

    @SubscribeEvent
    public static void onPlayerRespawn(PlayerEvent.PlayerRespawnEvent event) {
        if (event.getEntity() instanceof ServerPlayer player) {
            reissueMap(player);
        }
    }

    @SubscribeEvent
    public static void onServerStopping(ServerStoppingEvent event) {
        for (ServerLevel level : event.getServer().getAllLevels()) {
            for (ItemEntity piece : level.getEntitiesOfClass(ItemEntity.class,
                    AABB.ofSize(new Vec3(0.0D, 64.0D, 0.0D), 3.0E7D, 512.0D, 3.0E7D))) {
                if (piece.getTags().contains(PIECE_TAG)) {
                    piece.discard();
                }
            }
        }
    }

    public static void fillMapPreview(ServerLevel level, ItemStack map, int centerX, int centerZ) {
        MapItemSavedData data = MapItem.getSavedData(map, level);
        if (data == null) {
            return;
        }
        for (int sx = 0; sx < MAP_SAMPLES; sx++) {
            int px0 = sx * 128 / MAP_SAMPLES;
            int px1 = (sx + 1) * 128 / MAP_SAMPLES;

            int samplePx = (px0 + px1 - 1) / 2;
            int x = centerX + (samplePx - 64) * 2;
            for (int sz = 0; sz < MAP_SAMPLES; sz++) {
                int pz0 = sz * 128 / MAP_SAMPLES;
                int pz1 = (sz + 1) * 128 / MAP_SAMPLES;
                int samplePz = (pz0 + pz1 - 1) / 2;
                int z = centerZ + (samplePz - 64) * 2;
                int y = level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, x, z);
                byte color = terrainColor(level.getBlockState(new BlockPos(x, y - 1, z)));
                for (int pz = pz0; pz < pz1; pz++) {
                    for (int px = px0; px < px1; px++) {
                        data.colors[pz * 128 + px] = color;
                    }
                }
            }
        }
        data.setDirty(true);
    }

    private static byte terrainColor(net.minecraft.world.level.block.state.BlockState state) {
        var block = state.getBlock();
        if (block == net.minecraft.world.level.block.Blocks.WATER) {
            return 43;
        }
        if (block == net.minecraft.world.level.block.Blocks.SAND) {
            return 28;
        }
        if (block == net.minecraft.world.level.block.Blocks.GRASS_BLOCK) {
            return 52;
        }
        if (block == net.minecraft.world.level.block.Blocks.STONE) {
            return 11;
        }
        return 25;
    }

    private SealedFragments() {
    }
}
