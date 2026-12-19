package com.mornfire.ymondf.mc.fragment;

import com.mornfire.ymondf.content.fragment.FragmentArticle;
import com.mornfire.ymondf.content.fragment.FragmentLibrary;
import com.mornfire.ymondf.core.ModId;
import com.mornfire.ymondf.mc.YmondfMod;
import com.mornfire.ymondf.mc.archive.CredentialParts;
import com.mornfire.ymondf.mc.progress.StoryProgressFlags;
import com.mornfire.ymondf.mc.registry.ModItems;
import com.mornfire.ymondf.mc.world.SiteData;
import com.mornfire.ymondf.sim.archive.ArchiveLedger;
import java.util.List;
import java.util.Optional;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.BedBlock;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.item.ItemTossEvent;
import net.neoforged.neoforge.event.entity.living.LivingDeathEvent;
import net.neoforged.neoforge.event.entity.player.ItemEntityPickupEvent;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import net.neoforged.neoforge.event.entity.player.PlayerWakeUpEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;

/**
 * The twelve designed action drops (design 10, "掉落"): each fires once per save, always for
 * the first still-unarchived page of its series. Actions are deliberate player behaviour, so
 * the design calls for 100% instead of a roll — otherwise a miss reads as "not implemented".
 */
@EventBusSubscriber(modid = ModId.MOD_ID)
public final class FragmentActions {

    private static final String PREFIX = "ymondf:frag_action.";
    private static final String SLEEPS = "ymondf:frag_sleeps";
    private static final String LAST_OPEN_DAY = "ymondf:frag_last_open_day";
    private static final String DOSSIER_TOSSED = "ymondf:frag_dossier_tossed";
    private static final String LOOK_TICKS = "ymondf:frag_well_look";
    private static final String STILL_TICKS = "ymondf:frag_station_still";
    private static final String INVALID_DELIVERY = "ymondf:frag_invalid_delivery";

    private static final String SERIES_RETURN = "return";
    private static final String SERIES_SURVEY = "survey";

    private static final int SLEEPS_FOR_CUMULATIVE = 9;
    private static final int LOOK_TICKS_REQUIRED = 1200;
    private static final int STILL_TICKS_REQUIRED = 6000;
    private static final int INVALID_DELIVERY_REQUIRED = 20;

    private static final BlockPos WELL_FALLBACK = new BlockPos(420, 0, -380);
    private static final BlockPos STATION_C_FALLBACK = new BlockPos(-320, 0, 120);

    public static void onDossierOpened(ServerPlayer player) {
        StoryProgressFlags flags = StoryProgressFlags.of(player);
        long day = player.serverLevel().getDayTime() / 24000L;
        int lastDay = flags.counter(LAST_OPEN_DAY);
        if (lastDay > 0 && day - lastDay >= 3) {
            grant(player, "three_days_closed", SERIES_RETURN);
        }
        flags.setCounter(LAST_OPEN_DAY, (int) day);

        if (player.serverLevel().isRainingAt(player.blockPosition())) {
            grant(player, "rain", SERIES_RETURN);
        }
        long timeOfDay = player.serverLevel().getDayTime() % 24000L;
        if (timeOfDay >= 18000L && timeOfDay <= 23000L) {
            grant(player, "night_shift", SERIES_RETURN);
        }
        if (!Level.OVERWORLD.equals(player.serverLevel().dimension())) {
            grant(player, "wrong_dimension", SERIES_RETURN);
        }
        boolean[] parts = CredentialParts.present(player);
        if (CredentialParts.count(parts) == CredentialParts.count() && !flags.has(ArchiveLedger.FLAG_CREDENTIAL_OPEN)) {
            grant(player, "parts_ready", SERIES_RETURN);
        }
    }

    @SubscribeEvent
    public static void onWakeUp(PlayerWakeUpEvent event) {
        if (!(event.getEntity() instanceof ServerPlayer player) || event.wakeImmediately()) {
            return;
        }
        StoryProgressFlags flags = StoryProgressFlags.of(player);
        flags.addCounter(SLEEPS, 1);
        if (flags.counter(SLEEPS) >= SLEEPS_FOR_CUMULATIVE) {
            grant(player, "sleep_total", SERIES_RETURN);
        }
        if (insideWell(player)) {
            grant(player, "well_sleep", SERIES_RETURN);
        }
    }

    @SubscribeEvent
    public static void onToss(ItemTossEvent event) {
        if (!(event.getPlayer() instanceof ServerPlayer player)) {
            return;
        }
        if (event.getEntity().getItem().is(ModItems.DOSSIER.get())) {
            StoryProgressFlags.of(player).set(DOSSIER_TOSSED, true);
        }
    }

    @SubscribeEvent
    public static void onPickup(ItemEntityPickupEvent.Post event) {
        if (!(event.getPlayer() instanceof ServerPlayer player)) {
            return;
        }
        if (!event.getOriginalStack().is(ModItems.DOSSIER.get())) {
            return;
        }
        StoryProgressFlags flags = StoryProgressFlags.of(player);
        if (flags.has(DOSSIER_TOSSED) && grant(player, "dossier_tossed", SERIES_RETURN)) {
            flags.set(DOSSIER_TOSSED, false);
        }
    }

    @SubscribeEvent
    public static void onDeath(LivingDeathEvent event) {
        if (!(event.getEntity() instanceof ServerPlayer player)) {
            return;
        }
        if (holdsDossier(player)) {
            grant(player, "died_with_dossier", SERIES_RETURN);
        }
    }

    @SubscribeEvent
    public static void onRightClick(PlayerInteractEvent.RightClickBlock event) {
        if (!(event.getEntity() instanceof ServerPlayer player)) {
            return;
        }
        if (!player.getItemInHand(event.getHand()).is(ModItems.DOSSIER.get())) {
            return;
        }
        if (event.getLevel().getBlockState(event.getPos()).getBlock() instanceof BedBlock) {
            return;
        }
        StoryProgressFlags flags = StoryProgressFlags.of(player);
        flags.addCounter(INVALID_DELIVERY, 1);
        if (flags.counter(INVALID_DELIVERY) >= INVALID_DELIVERY_REQUIRED) {
            grant(player, "invalid_delivery", SERIES_RETURN);
        }
    }

    @SubscribeEvent
    public static void onPlayerTick(PlayerTickEvent.Post event) {
        if (!(event.getEntity() instanceof ServerPlayer player) || player.tickCount % 20 != 0) {
            return;
        }
        if (player.isSpectator() || player.level().isClientSide) {
            return;
        }
        if (player.level() instanceof ServerLevel level) {
            BlockPos well = site(level, "well", WELL_FALLBACK);
            if (lookingDownWell(player, well)) {
                StoryProgressFlags flags = StoryProgressFlags.of(player);
                flags.addCounter(LOOK_TICKS, 20);
                if (flags.counter(LOOK_TICKS) >= LOOK_TICKS_REQUIRED) {
                    grant(player, "well_look", SERIES_SURVEY);
                }
            }
            BlockPos station = site(level, "station_c", STATION_C_FALLBACK);
            if (standingAtStation(player, station)) {
                StoryProgressFlags flags = StoryProgressFlags.of(player);
                flags.addCounter(STILL_TICKS, 20);
                if (flags.counter(STILL_TICKS) >= STILL_TICKS_REQUIRED) {
                    grant(player, "station_still", SERIES_SURVEY);
                }
            }
        }
    }

    public static boolean grant(ServerPlayer player, String action, String series) {
        StoryProgressFlags flags = StoryProgressFlags.of(player);
        String key = PREFIX + action;
        if (flags.has(key)) {
            return false;
        }
        Optional<FragmentArticle> article = FragmentDrops.nextOfSeries(player, series);
        if (article.isEmpty()) {
            return false;
        }
        FragmentDrops.give(player, article.get());
        flags.set(key, true);
        player.level().playSound(null, player.getX(), player.getY(), player.getZ(),
                SoundEvents.ITEM_PICKUP, SoundSource.PLAYERS, 0.55F, 1.35F);
        player.displayClientMessage(Component.translatable("ymondf.fragment.action.page"), true);
        return true;
    }

    private static boolean insideWell(ServerPlayer player) {
        BlockPos well = player.level() instanceof ServerLevel level
                ? site(level, "well", WELL_FALLBACK) : WELL_FALLBACK;
        double dx = player.getX() - well.getX();
        double dz = player.getZ() - well.getZ();
        return dx * dx + dz * dz <= 8.0D * 8.0D && player.getY() <= well.getY() + 1.0D;
    }

    private static boolean lookingDownWell(ServerPlayer player, BlockPos well) {
        double dx = player.getX() - well.getX();
        double dz = player.getZ() - well.getZ();
        return dx * dx + dz * dz <= 8.0D * 8.0D
                && player.getY() >= well.getY()
                && player.getXRot() >= 50.0F;
    }

    private static boolean standingAtStation(ServerPlayer player, BlockPos station) {
        Vec3 motion = player.getDeltaMovement();
        double dx = player.getX() - station.getX();
        double dz = player.getZ() - station.getZ();
        return dx * dx + dz * dz <= 3.5D * 3.5D
                && Math.abs(player.getY() - station.getY()) <= 2.5D
                && motion.horizontalDistanceSqr() < 0.0004D;
    }

    private static BlockPos site(ServerLevel level, String key, BlockPos fallback) {
        SiteData data = SiteData.get(level);
        return data.has(key) ? data.get(key) : fallback;
    }

    private static boolean holdsDossier(Player player) {
        for (int slot = 0; slot < player.getInventory().getContainerSize(); slot++) {
            if (player.getInventory().getItem(slot).is(ModItems.DOSSIER.get())) {
                return true;
            }
        }
        return false;
    }

    private FragmentActions() {
    }
}
