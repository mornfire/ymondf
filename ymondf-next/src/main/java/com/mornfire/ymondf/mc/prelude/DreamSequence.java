package com.mornfire.ymondf.mc.prelude;

import com.mornfire.ymondf.content.archive.DossierData;
import com.mornfire.ymondf.content.fragment.FragmentArticle;
import com.mornfire.ymondf.core.ModId;
import com.mornfire.ymondf.core.TickScheduler;
import com.mornfire.ymondf.mc.YmondfMod;
import com.mornfire.ymondf.mc.net.FadePayload;
import com.mornfire.ymondf.mc.progress.StoryProgressFlags;
import com.mornfire.ymondf.mc.registry.ModDataComponents;
import com.mornfire.ymondf.mc.registry.ModItems;
import com.mornfire.ymondf.sim.archive.PageLedger;
import com.mornfire.ymondf.sim.progress.PlayerFlags;
import com.mornfire.ymondf.sim.progress.ProgressKeys;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.network.Filterable;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.CustomModelData;
import net.minecraft.world.item.component.WrittenBookContent;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LecternBlock;
import net.minecraft.world.level.block.entity.LecternBlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;
import net.neoforged.neoforge.network.PacketDistributor;

@EventBusSubscriber(modid = ModId.MOD_ID)
public final class DreamSequence {
    public static final String FLAG_DREAM_DONE = "ymondf:prelude_dream";

    public static final String FLAG_MUTATION = ProgressKeys.MUTATION;
    private static final String FLAG_DREAM_PAGE = "ymondf:prelude_page_110";
    private static final String FLAG_PENDING = "ymondf:prelude_dream_pending";
    private static final String KEY_RETURN_X = "ymondf:prelude_dream_x";
    private static final String KEY_RETURN_Y = "ymondf:prelude_dream_y";
    private static final String KEY_RETURN_Z = "ymondf:prelude_dream_z";
    private static final String KEY_RETURN_YAW = "ymondf:prelude_dream_yaw";
    private static final String KEY_RETURN_PITCH = "ymondf:prelude_dream_pitch";

    public static final int TIMEOUT_TICKS = 1200;
    private static final int CURTAIN = 0x000000;
    private static final int FADE_IN_TICKS = 16;
    private static final int BLACKOUT_TICKS = 1;
    private static final int ROOM_SPACING = 32;
    private static final int SANITY_MAX = 100;

    private static final int BASE_Y = 250;
    private static final int INNER = 5;
    private static final int INNER_HEIGHT = 4;
    private static final BlockPos LECTERN_OFFSET = new BlockPos(2, 1, 2);
    private static final double ENTRY_X = 2.5D;
    private static final double ENTRY_Y = 1.0D;
    private static final double ENTRY_Z = 3.5D;
    private static final float ENTRY_YAW = 180.0F;

    private record Session(ServerLevel level, BlockPos origin, Map<BlockPos, BlockState> snapshot,
                           BlockPos returnPos, BlockPos anchor, float yaw, float pitch) {
    }

    private static final Map<UUID, Session> SESSIONS = new HashMap<>();
    private static final org.slf4j.Logger LOGGER = com.mojang.logging.LogUtils.getLogger();

    public static boolean inDream(ServerPlayer player) {
        return SESSIONS.containsKey(player.getUUID());
    }

    public static boolean begin(ServerPlayer player, ServerLevel level) {
        return begin(player, level, player.blockPosition());
    }

    public static boolean begin(ServerPlayer player, BlockPos anchor) {
        if (!(player.level() instanceof ServerLevel level)) {
            return false;
        }
        return begin(player, level, anchor);
    }

    public static boolean begin(ServerPlayer player, ServerLevel level, BlockPos anchor) {
        PlayerFlags flags = StoryProgressFlags.of(player);
        if (flags.has(FLAG_DREAM_DONE) || player.isSpectator()
                || SESSIONS.containsKey(player.getUUID()) || level.dimension() != Level.OVERWORLD) {
            return false;
        }
        BlockPos returnPos = player.blockPosition();
        BlockPos receipt = anchor != null ? anchor : returnPos;
        BlockPos origin = avoidOccupied(originFor(returnPos));

        flags.set(FLAG_PENDING, true);
        flags.setCounter(KEY_RETURN_X, returnPos.getX());
        flags.setCounter(KEY_RETURN_Y, returnPos.getY());
        flags.setCounter(KEY_RETURN_Z, returnPos.getZ());
        flags.setCounter(KEY_RETURN_YAW, Math.round(player.getYRot()));
        flags.setCounter(KEY_RETURN_PITCH, Math.round(player.getXRot()));
        Map<BlockPos, BlockState> snapshot = buildRoom(level, origin);
        SESSIONS.put(player.getUUID(), new Session(level, origin, snapshot, returnPos, receipt,
                player.getYRot(), player.getXRot()));

        PacketDistributor.sendToPlayer(player, new FadePayload(1.0F, BLACKOUT_TICKS, CURTAIN));
        TickScheduler scheduler = YmondfMod.services().get(TickScheduler.class);
        scheduler.after(BLACKOUT_TICKS, () -> {
            Session active = SESSIONS.get(player.getUUID());
            if (active == null || player.isRemoved() || player.hasDisconnected()) {
                return;
            }
            Vec3 entry = entryPoint(active.origin());
            player.teleportTo(active.level(), entry.x, entry.y, entry.z, ENTRY_YAW, 0.0F);
            player.setDeltaMovement(Vec3.ZERO);
            player.fallDistance = 0.0F;
        });
        scheduler.after(BLACKOUT_TICKS + 2, () -> {
            if (!player.isRemoved() && !player.hasDisconnected()) {
                PacketDistributor.sendToPlayer(player, new FadePayload(0.0F, FADE_IN_TICKS, CURTAIN));
            }
        });
        scheduler.after(TIMEOUT_TICKS, () -> abort(player.getUUID()));
        return true;
    }

    public static boolean takeBook(ServerPlayer player, ServerLevel level, BlockPos lecternPos) {
        Session session = SESSIONS.get(player.getUUID());
        if (session == null || !session.origin().offset(LECTERN_OFFSET).equals(lecternPos)) {
            return false;
        }
        takeBook(level, lecternPos);
        Vec3 center = center(session.origin());
        level.playSound(null, center.x, center.y, center.z,
                SoundEvents.GLASS_BREAK, SoundSource.BLOCKS, 1.0F, 0.7F);
        level.playSound(null, center.x, center.y, center.z,
                SoundEvents.STONE_BREAK, SoundSource.BLOCKS, 1.0F, 0.55F);
        clear(level, session.origin(), session.snapshot());
        SESSIONS.remove(player.getUUID());
        clearPending(player);
        returnHome(player, session);
        PacketDistributor.sendToPlayer(player, new FadePayload(0.0F, FADE_IN_TICKS, CURTAIN));

        PlayerFlags flags = StoryProgressFlags.of(player);
        flags.set(FLAG_DREAM_DONE, true);
        flags.set(FLAG_MUTATION, true);
        flags.setCounter("ymondf:sanity", SANITY_MAX);
        handOver(player, session.anchor());
        return true;
    }

    private static void abort(UUID id) {
        Session session = SESSIONS.remove(id);
        if (session == null) {
            return;
        }
        clear(session.level(), session.origin(), session.snapshot());
        ServerPlayer player = session.level().getServer().getPlayerList().getPlayer(id);
        if (player == null) {
            return;
        }
        returnHome(player, session);
        clearPending(player);
        PacketDistributor.sendToPlayer(player, new FadePayload(0.0F, FADE_IN_TICKS, CURTAIN));
    }

    public static void forget(ServerPlayer player) {
        Session session = SESSIONS.remove(player.getUUID());
        if (session != null) {
            clear(session.level(), session.origin(), session.snapshot());
        }
        if (player.isDeadOrDying()) {
            clearPending(player);
        }
    }

    public static void recoverOnJoin(ServerPlayer player) {
        PlayerFlags flags = StoryProgressFlags.of(player);
        if (!flags.has(FLAG_PENDING)) {
            return;
        }
        int x = flags.counter(KEY_RETURN_X);
        int y = flags.counter(KEY_RETURN_Y);
        int z = flags.counter(KEY_RETURN_Z);
        float yaw = flags.counter(KEY_RETURN_YAW);
        float pitch = flags.counter(KEY_RETURN_PITCH);
        clearPending(player);
        SESSIONS.remove(player.getUUID());
        if (player.getServer() == null) {
            return;
        }
        ServerLevel overworld = player.getServer().overworld();
        BlockPos returnPos = new BlockPos(x, y, z);
        clearStale(overworld, originFor(returnPos));
        player.teleportTo(overworld, returnPos.getX() + 0.5D, returnPos.getY() + 0.1D,
                returnPos.getZ() + 0.5D, yaw, pitch);
        player.setDeltaMovement(Vec3.ZERO);
        player.fallDistance = 0.0F;
        PacketDistributor.sendToPlayer(player, new FadePayload(0.0F, FADE_IN_TICKS, CURTAIN));
    }

    @SubscribeEvent
    public static void onLogin(PlayerEvent.PlayerLoggedInEvent event) {
        if (event.getEntity() instanceof ServerPlayer player) {
            recoverOnJoin(player);
        }
    }

    @SubscribeEvent
    public static void onServerStopped(ServerStoppedEvent event) {
        SESSIONS.clear();
    }

    public static void reset() {
        SESSIONS.clear();
    }

    private static void clearPending(ServerPlayer player) {
        PlayerFlags flags = StoryProgressFlags.of(player);
        flags.set(FLAG_PENDING, false);
        for (String key : List.of(KEY_RETURN_X, KEY_RETURN_Y, KEY_RETURN_Z,
                KEY_RETURN_YAW, KEY_RETURN_PITCH)) {
            flags.setCounter(key, 0);
        }
    }

    private static void returnHome(ServerPlayer player, Session session) {
        BlockPos pos = session.returnPos();
        player.teleportTo(session.level(), pos.getX() + 0.5D, pos.getY() + 0.1D, pos.getZ() + 0.5D,
                session.yaw(), session.pitch());
        player.setDeltaMovement(Vec3.ZERO);
        player.fallDistance = 0.0F;
    }

    private static void handOver(ServerPlayer player, BlockPos anchor) {
        BlockPos reception = anchor != null ? anchor : player.blockPosition();
        if (anchor == null) {
            LOGGER.warn("[ymondf] prelude dream 没有回程坐标，接待点退回当前位置 {}", reception);
        }

        DossierLedger.grant(player, reception);
        PlayerFlags flags = StoryProgressFlags.of(player);
        if (!flags.claim(FLAG_DREAM_PAGE)) {
            return;
        }
        if (new PageLedger(flags).archived(110)) {
            return;
        }
        var library = YmondfMod.services().find(com.mornfire.ymondf.content.fragment.FragmentLibrary.class)
                .orElse(null);
        if (library == null) {
            return;
        }
        FragmentArticle article = library.byNumber(110).orElse(null);
        if (article == null) {
            return;
        }
        ItemStack page = new ItemStack(ModItems.FRAGMENT.get());
        page.set(ModDataComponents.FRAGMENT_NUMBER.get(), article.number());
        page.set(DataComponents.CUSTOM_MODEL_DATA, new CustomModelData(article.texture()));
        if (!player.getInventory().add(page)) {
            player.drop(page, false);
        }
    }

    private static boolean occupied(BlockPos origin) {
        for (Session session : SESSIONS.values()) {
            if (session.origin().closerThan(origin, ROOM_SPACING)) {
                return true;
            }
        }
        return false;
    }

    private static BlockPos avoidOccupied(BlockPos origin) {
        BlockPos candidate = origin;
        while (occupied(candidate)) {
            candidate = candidate.offset(ROOM_SPACING, 0, 0);
        }
        return candidate;
    }

    private static BlockPos originFor(BlockPos anchor) {
        return new BlockPos(anchor.getX() - 2, BASE_Y, anchor.getZ() - 2);
    }

    private static Vec3 entryPoint(BlockPos origin) {
        return new Vec3(origin.getX() + ENTRY_X, origin.getY() + ENTRY_Y, origin.getZ() + ENTRY_Z);
    }

    private static Vec3 center(BlockPos origin) {
        double half = INNER / 2.0D;
        return new Vec3(origin.getX() + half, origin.getY() + 2.5D, origin.getZ() + half);
    }

    private static Map<BlockPos, BlockState> buildRoom(ServerLevel level, BlockPos origin) {
        level.getChunkAt(origin);
        Map<BlockPos, BlockState> snapshot = new LinkedHashMap<>();
        BlockState shell = Blocks.BLACK_CONCRETE.defaultBlockState();
        BlockState floor = Blocks.OBSIDIAN.defaultBlockState();
        for (int dx = -1; dx <= INNER; dx++) {
            for (int dz = -1; dz <= INNER; dz++) {
                for (int dy = 0; dy <= INNER_HEIGHT + 1; dy++) {
                    BlockPos pos = origin.offset(dx, dy, dz);
                    snapshot.put(pos, level.getBlockState(pos));
                    level.setBlock(pos, shellState(dx, dz, dy, shell, floor), 3);
                }
            }
        }
        placeBook(level, origin.offset(LECTERN_OFFSET));
        return snapshot;
    }

    private static BlockState shellState(int dx, int dz, int dy, BlockState shell, BlockState floor) {
        if (dy == 0) {
            return floor;
        }
        if (dy == INNER_HEIGHT + 1) {
            return shell;
        }
        boolean edge = dx == -1 || dx == INNER || dz == -1 || dz == INNER;
        return edge ? shell : Blocks.AIR.defaultBlockState();
    }

    private static ItemStack book() {
        ItemStack stack = new ItemStack(Items.WRITTEN_BOOK);
        List<Filterable<Component>> pages = new ArrayList<>();
        for (String key : List.of("ymondf.dream.book.page1", "ymondf.dream.book.page2",
                "ymondf.dream.book.page3")) {
            pages.add(Filterable.passThrough(Component.translatable(key)));
        }
        stack.set(DataComponents.WRITTEN_BOOK_CONTENT, new WrittenBookContent(
                Filterable.passThrough("YMONDF-01"), "", 0, List.copyOf(pages), true));
        return stack;
    }

    private static void placeBook(ServerLevel level, BlockPos pos) {
        BlockState lectern = Blocks.LECTERN.defaultBlockState().setValue(LecternBlock.FACING, Direction.NORTH);
        level.setBlock(pos, lectern, 3);
        if (level.getBlockEntity(pos) instanceof LecternBlockEntity entity) {
            entity.setBook(book());
            level.setBlock(pos, lectern.setValue(LecternBlock.HAS_BOOK, Boolean.TRUE), 3);
        }
    }

    private static void takeBook(ServerLevel level, BlockPos pos) {
        if (!(level.getBlockEntity(pos) instanceof LecternBlockEntity entity)) {
            return;
        }
        entity.clearContent();
        BlockState state = level.getBlockState(pos);
        if (state.getBlock() instanceof LecternBlock) {
            level.setBlock(pos, state.setValue(LecternBlock.HAS_BOOK, Boolean.FALSE), 3);
        }
    }

    private static void clear(ServerLevel level, BlockPos origin, Map<BlockPos, BlockState> snapshot) {
        if (snapshot == null || snapshot.isEmpty()) {
            clearStale(level, origin);
            return;
        }
        for (Map.Entry<BlockPos, BlockState> entry : snapshot.entrySet()) {
            if (!level.getBlockState(entry.getKey()).equals(entry.getValue())) {
                level.setBlock(entry.getKey(), entry.getValue(), 3);
            }
        }
    }

    private static void clearStale(ServerLevel level, BlockPos origin) {
        for (int dx = -1; dx <= INNER; dx++) {
            for (int dz = -1; dz <= INNER; dz++) {
                for (int dy = 0; dy <= INNER_HEIGHT + 1; dy++) {
                    BlockPos pos = origin.offset(dx, dy, dz);
                    BlockState state = level.getBlockState(pos);
                    if (state.is(Blocks.OBSIDIAN) || state.is(Blocks.BLACK_CONCRETE)
                            || state.is(Blocks.LECTERN)) {
                        level.setBlock(pos, Blocks.AIR.defaultBlockState(), 3);
                    }
                }
            }
        }
    }

    private DreamSequence() {
    }
}
