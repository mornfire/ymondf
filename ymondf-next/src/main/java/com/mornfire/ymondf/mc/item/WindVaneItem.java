package com.mornfire.ymondf.mc.item;

import com.mornfire.ymondf.content.quest.QuestObjectives;
import com.mornfire.ymondf.mc.registry.RegistryIds;
import com.mornfire.ymondf.mc.world.WindlessArena;
import java.util.List;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.Level;

public class WindVaneItem extends Item {
    private static final int COOLDOWN_TICKS = 40;
    private static final int BEARING_SEGMENTS = 8;
    private static final double BEARING_SEGMENT_DEGREES = 45.0D;

    private static final double BEARING_OFFSET_DEGREES = 450.0D;
    private static final double FULL_TURN_DEGREES = 360.0D;
    private static final float SOUND_VOLUME = 0.8F;
    private static final float SOUND_PITCH = 1.6F;

    private static final String[] BEARING_KEYS = {
            "ymondf.wind_vane.dir.n", "ymondf.wind_vane.dir.ne",
            "ymondf.wind_vane.dir.e", "ymondf.wind_vane.dir.se",
            "ymondf.wind_vane.dir.s", "ymondf.wind_vane.dir.sw",
            "ymondf.wind_vane.dir.w", "ymondf.wind_vane.dir.nw"};
    private static final String BLOCKS_KEY = "ymondf.wind_vane.blocks";

    private static final QuestObjectives.BlockPoint WIND_SITE =
            QuestObjectives.defaults().dropPoints().get("mw_34");

    public WindVaneItem(Properties properties) {
        super(properties);
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> lines,
                                TooltipFlag flag) {
        lines.add(Component.translatable("tooltip.ymondf." + RegistryIds.ITEM_WIND_VANE)
                .withStyle(ChatFormatting.GRAY));
    }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        if (player instanceof ServerPlayer server) {
            Site site = site(server.serverLevel());
            double dx = site.x() - server.getX();
            double dz = site.z() - server.getZ();
            int distance = (int) Math.round(Math.sqrt(dx * dx + dz * dz));
            server.displayClientMessage(Component.translatable("ymondf.wind_vane.use"), true);
            server.displayClientMessage(reading(bearing(dx, dz), distance), true);
            level.playSound(null, player.blockPosition(), SoundEvents.ITEM_FRAME_ROTATE_ITEM,
                    SoundSource.PLAYERS, SOUND_VOLUME, SOUND_PITCH);
            player.getCooldowns().addCooldown(this, COOLDOWN_TICKS);
        }
        return InteractionResultHolder.success(stack);
    }

    private static Site site(ServerLevel level) {
        try {
            WindlessArena.Spec spec = WindlessArena.spec(level);
            return new Site(spec.siteX(), spec.siteZ());
        } catch (RuntimeException ignored) {

        }
        return new Site(WIND_SITE.x(), WIND_SITE.z());
    }

    private record Site(double x, double z) {
    }

    private static Component reading(int bearing, int distance) {
        return Component.empty()
                .append(Component.translatable(BEARING_KEYS[bearing]))
                .append("  ")
                .append(Integer.toString(distance))
                .append(" ")
                .append(Component.translatable(BLOCKS_KEY));
    }

    private static int bearing(double dx, double dz) {
        double degrees = (Math.toDegrees(Math.atan2(dz, dx)) + BEARING_OFFSET_DEGREES) % FULL_TURN_DEGREES;
        return (int) Math.round(degrees / BEARING_SEGMENT_DEGREES) % BEARING_SEGMENTS;
    }
}
