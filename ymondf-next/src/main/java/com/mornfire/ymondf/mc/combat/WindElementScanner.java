package com.mornfire.ymondf.mc.combat;

import com.mornfire.ymondf.mc.entity.WindlessEntity;
import java.util.EnumSet;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.entity.LightningBolt;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

public final class WindElementScanner {
    public enum Element {
        FIRE(6, 0xFF6A2A), LAVA(10, 0xFF3A00), WATER(2, 0x3AA0FF),
        ORE(4, 0xC8B060), LIGHTNING(15, 0xBFA0FF), CREATURE(5, 0x40D080);

        public final int bonus;
        public final int color;

        Element(int bonus, int color) {
            this.bonus = bonus;
            this.color = color;
        }
    }

    public record Scan(float bonus, EnumSet<Element> elements) {

        public int color() {
            if (elements.isEmpty()) {
                return 0xE8F0FF;
            }
            return elements.iterator().next().color;
        }
    }

    private static final double RADIUS = 1.5D;

    public static Scan scan(ServerLevel level, Vec3 center) {
        float bonus = 0.0F;
        EnumSet<Element> elements = EnumSet.noneOf(Element.class);
        BlockPos origin = BlockPos.containing(center);
        int range = (int) Math.ceil(RADIUS);
        for (BlockPos pos : BlockPos.betweenClosed(origin.offset(-range, -range, -range),
                origin.offset(range, range, range))) {
            BlockState state = level.getBlockState(pos);
            if (state.isAir()) {
                continue;
            }
            if (state.is(Blocks.LAVA)) {
                bonus += Element.LAVA.bonus;
                elements.add(Element.LAVA);
            } else if (state.is(Blocks.FIRE) || state.is(Blocks.SOUL_FIRE)
                    || state.is(Blocks.CAMPFIRE) || state.is(Blocks.SOUL_CAMPFIRE)) {
                bonus += Element.FIRE.bonus;
                elements.add(Element.FIRE);
            } else if (state.is(Blocks.WATER)) {
                bonus += Element.WATER.bonus;
                elements.add(Element.WATER);
            } else if (state.is(BlockTags.COAL_ORES) || state.is(BlockTags.IRON_ORES)
                    || state.is(BlockTags.COPPER_ORES) || state.is(BlockTags.GOLD_ORES)
                    || state.is(BlockTags.REDSTONE_ORES) || state.is(BlockTags.LAPIS_ORES)
                    || state.is(BlockTags.DIAMOND_ORES) || state.is(BlockTags.EMERALD_ORES)) {
                bonus += Element.ORE.bonus;
                elements.add(Element.ORE);
            }
        }
        if (level.isThundering()) {
            bonus += Element.LIGHTNING.bonus;
            elements.add(Element.LIGHTNING);
        }
        List<LightningBolt> bolts = level.getEntitiesOfClass(LightningBolt.class,
                AABB.ofSize(center, 16.0D, 16.0D, 16.0D));
        if (!bolts.isEmpty()) {
            bonus += Element.LIGHTNING.bonus;
            elements.add(Element.LIGHTNING);
        }
        AABB around = AABB.ofSize(center, RADIUS * 2, RADIUS * 2, RADIUS * 2);
        for (LivingEntity living : level.getEntitiesOfClass(LivingEntity.class, around)) {
            if (living instanceof Player || living instanceof WindlessEntity) {
                continue;
            }
            bonus += Element.CREATURE.bonus;
            elements.add(Element.CREATURE);
            break;
        }
        return new Scan(bonus, elements);
    }

    private WindElementScanner() {
    }
}
