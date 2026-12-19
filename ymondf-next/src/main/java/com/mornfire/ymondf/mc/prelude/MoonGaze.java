package com.mornfire.ymondf.mc.prelude;

import com.mornfire.ymondf.core.ModId;
import com.mornfire.ymondf.mc.progress.StoryProgressFlags;
import com.mornfire.ymondf.mc.registry.ModAttachments;
import com.mornfire.ymondf.sim.prelude.MoonGazeCharge;
import com.mornfire.ymondf.sim.progress.ProgressKeys;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;

@EventBusSubscriber(modid = ModId.MOD_ID)
public final class MoonGaze {

    private static final int STARING = 60;
    private static final int COOLDOWN = 200;
    private static final int BLIND_TICKS = 60;
    private static final int SLOW_TICKS = 40;
    private static final int SLOW_AMPLIFIER = 3;
    private static final float VOLUME = 0.9F;

    private static final double ALIGNMENT = 0.985D;
    private static final ResourceLocation BREATH_ID =
            ResourceLocation.fromNamespaceAndPath(ModId.MOD_ID, "prelude_breath");

    @SubscribeEvent
    public static void onPlayerTick(PlayerTickEvent.Post event) {
        if (!(event.getEntity() instanceof ServerPlayer player)) {
            return;
        }
        if (!Level.OVERWORLD.equals(player.level().dimension())) {
            return;
        }
        if (!StoryProgressFlags.of(player).has(ProgressKeys.MUTATION)) {
            return;
        }
        if (!player.level().isNight()) {
            return;
        }
        MoonGazeCharge state = player.getData(ModAttachments.MOON_GAZE);
        if (state.cooldown > 0) {
            state.tick();
            state.charge = 0;
            return;
        }
        if (!facingMoon(player)) {
            state.charge = 0;
            return;
        }
        state.charge++;
        if (state.charge < STARING) {
            return;
        }
        state.charge = 0;
        state.cooldown = COOLDOWN;
        player.addEffect(new MobEffectInstance(MobEffects.BLINDNESS, BLIND_TICKS, 0, false, false));
        player.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, SLOW_TICKS,
                SLOW_AMPLIFIER, false, false));
        SoundEvent breath = BuiltInRegistries.SOUND_EVENT.get(BREATH_ID);
        if (breath != null) {
            player.playNotifySound(breath, SoundSource.AMBIENT, VOLUME, 1.0F);
        }
    }

    private static Vec3 moonDirection(Level level) {
        double angle = (level.getTimeOfDay(1.0F) - 0.75D) * Math.PI * 2.0D;
        return new Vec3(-Math.sin(angle), Math.cos(angle), 0.0D);
    }

    private static boolean facingMoon(ServerPlayer player) {
        Vec3 moon = moonDirection(player.level());
        return player.getViewVector(1.0F).normalize().dot(moon) > ALIGNMENT;
    }

    private MoonGaze() {
    }
}
