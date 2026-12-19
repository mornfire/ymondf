package com.mornfire.ymondf.mc.block;

import com.mornfire.ymondf.core.ModId;
import com.mornfire.ymondf.mc.registry.RegistryIds;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.RotatedPillarBlock;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.NoteBlockInstrument;
import net.minecraft.world.level.material.MapColor;
import net.neoforged.neoforge.registries.DeferredBlock;
import net.neoforged.neoforge.registries.DeferredItem;
import net.neoforged.neoforge.registries.DeferredRegister;

public final class ModBlocks {
    public static final DeferredRegister.Blocks BLOCKS = DeferredRegister.createBlocks(ModId.MOD_ID);
    public static final DeferredRegister.Items ITEMS = DeferredRegister.createItems(ModId.MOD_ID);

    public static final DeferredBlock<Block> CHALK_LOG =
            pillar(RegistryIds.BLOCK_CHALK_LOG, MapColor.WOOD, MapColor.PODZOL);
    public static final DeferredBlock<Block> CHALK_WOOD =
            pillar(RegistryIds.BLOCK_CHALK_WOOD, MapColor.WOOD, MapColor.WOOD);
    public static final DeferredBlock<Block> CHALK_PLANKS =
            planks(RegistryIds.BLOCK_CHALK_PLANKS, MapColor.WOOD);

    public static final DeferredBlock<Block> SKYRAIN_LOG =
            pillar(RegistryIds.BLOCK_SKYRAIN_LOG, MapColor.COLOR_LIGHT_GRAY, MapColor.COLOR_LIGHT_GRAY);
    public static final DeferredBlock<Block> SKYRAIN_WOOD =
            pillar(RegistryIds.BLOCK_SKYRAIN_WOOD, MapColor.COLOR_LIGHT_GRAY, MapColor.COLOR_LIGHT_GRAY);
    public static final DeferredBlock<Block> SKYRAIN_PLANKS =
            planks(RegistryIds.BLOCK_SKYRAIN_PLANKS, MapColor.COLOR_LIGHT_GRAY);

    public static final DeferredBlock<Block> ROEMOOR_LOG =
            pillar(RegistryIds.BLOCK_ROEMOOR_LOG, MapColor.COLOR_BROWN, MapColor.COLOR_BROWN);
    public static final DeferredBlock<Block> ROEMOOR_WOOD =
            pillar(RegistryIds.BLOCK_ROEMOOR_WOOD, MapColor.COLOR_BROWN, MapColor.COLOR_BROWN);
    public static final DeferredBlock<Block> ROEMOOR_PLANKS =
            planks(RegistryIds.BLOCK_ROEMOOR_PLANKS, MapColor.COLOR_BROWN);

    public static final DeferredItem<BlockItem> CHALK_LOG_ITEM =
            blockItem(CHALK_LOG, RegistryIds.ITEM_CHALK_LOG);
    public static final DeferredItem<BlockItem> CHALK_WOOD_ITEM =
            blockItem(CHALK_WOOD, RegistryIds.ITEM_CHALK_WOOD);
    public static final DeferredItem<BlockItem> CHALK_PLANKS_ITEM =
            blockItem(CHALK_PLANKS, RegistryIds.ITEM_CHALK_PLANKS);

    public static final DeferredItem<BlockItem> SKYRAIN_LOG_ITEM =
            blockItem(SKYRAIN_LOG, RegistryIds.ITEM_SKYRAIN_LOG);
    public static final DeferredItem<BlockItem> SKYRAIN_WOOD_ITEM =
            blockItem(SKYRAIN_WOOD, RegistryIds.ITEM_SKYRAIN_WOOD);
    public static final DeferredItem<BlockItem> SKYRAIN_PLANKS_ITEM =
            blockItem(SKYRAIN_PLANKS, RegistryIds.ITEM_SKYRAIN_PLANKS);

    public static final DeferredItem<BlockItem> ROEMOOR_LOG_ITEM =
            blockItem(ROEMOOR_LOG, RegistryIds.ITEM_ROEMOOR_LOG);
    public static final DeferredItem<BlockItem> ROEMOOR_WOOD_ITEM =
            blockItem(ROEMOOR_WOOD, RegistryIds.ITEM_ROEMOOR_WOOD);
    public static final DeferredItem<BlockItem> ROEMOOR_PLANKS_ITEM =
            blockItem(ROEMOOR_PLANKS, RegistryIds.ITEM_ROEMOOR_PLANKS);

    public static final DeferredBlock<Block> PASSAGE_SOCKET =
            stone(RegistryIds.BLOCK_PASSAGE_SOCKET);
    public static final DeferredBlock<Block> PASSAGE_SOCKET_MIRRORED =
            stone(RegistryIds.BLOCK_PASSAGE_SOCKET_MIRRORED);
    public static final DeferredBlock<Block> STATION_INLAY =
            stone(RegistryIds.BLOCK_STATION_INLAY);
    public static final DeferredBlock<Block> STATION_INLAY_MIRRORED =
            stone(RegistryIds.BLOCK_STATION_INLAY_MIRRORED);
    public static final DeferredBlock<Block> WELL_RIM =
            stone(RegistryIds.BLOCK_WELL_RIM);
    public static final DeferredBlock<Block> WELL_RIM_MIRRORED =
            stone(RegistryIds.BLOCK_WELL_RIM_MIRRORED);
    public static final DeferredBlock<Block> WELL_SOCKET =
            stone(RegistryIds.BLOCK_WELL_SOCKET);
    public static final DeferredBlock<Block> WELL_SOCKET_MIRRORED =
            stone(RegistryIds.BLOCK_WELL_SOCKET_MIRRORED);

    public static final List<DeferredItem<BlockItem>> BUILDING_ITEMS = List.of(
            CHALK_LOG_ITEM, CHALK_WOOD_ITEM, CHALK_PLANKS_ITEM,
            SKYRAIN_LOG_ITEM, SKYRAIN_WOOD_ITEM, SKYRAIN_PLANKS_ITEM,
            ROEMOOR_LOG_ITEM, ROEMOOR_WOOD_ITEM, ROEMOOR_PLANKS_ITEM);

    private static DeferredBlock<Block> pillar(String name, MapColor top, MapColor side) {
        return BLOCKS.registerBlock(name, Pillar::new,
                BlockBehaviour.Properties.of()
                        .mapColor(state -> state.getValue(RotatedPillarBlock.AXIS) == Direction.Axis.Y
                                ? top : side)
                        .instrument(NoteBlockInstrument.BASS)
                        .strength(2.0F)
                        .sound(SoundType.WOOD)
                        .ignitedByLava());
    }

    private static DeferredBlock<Block> planks(String name, MapColor color) {
        return BLOCKS.registerBlock(name, Planks::new,
                BlockBehaviour.Properties.of()
                        .mapColor(color)
                        .instrument(NoteBlockInstrument.BASS)
                        .strength(2.0F, 3.0F)
                        .sound(SoundType.WOOD)
                        .ignitedByLava());
    }

    private static DeferredBlock<Block> stone(String name) {
        return BLOCKS.registerBlock(name, Block::new,
                BlockBehaviour.Properties.of()
                        .mapColor(MapColor.STONE)
                        .requiresCorrectToolForDrops()
                        .strength(3.5F, 9.0F)
                        .sound(SoundType.STONE));
    }

    private static DeferredItem<BlockItem> blockItem(DeferredBlock<Block> block, String name) {
        return ITEMS.registerItem(name, properties -> new BlockItem(block.get(), properties),
                new Item.Properties());
    }

    private static final class Pillar extends RotatedPillarBlock {
        private Pillar(Properties properties) {
            super(properties);
        }

        @Override
        public int getFireSpreadSpeed(BlockState state, BlockGetter level, BlockPos pos,
                                      Direction direction) {
            return 5;
        }

        @Override
        public int getFlammability(BlockState state, BlockGetter level, BlockPos pos,
                                   Direction direction) {
            return 5;
        }
    }

    private static final class Planks extends Block {
        private Planks(Properties properties) {
            super(properties);
        }

        @Override
        public int getFireSpreadSpeed(BlockState state, BlockGetter level, BlockPos pos,
                                      Direction direction) {
            return 5;
        }

        @Override
        public int getFlammability(BlockState state, BlockGetter level, BlockPos pos,
                                   Direction direction) {
            return 20;
        }
    }

    private ModBlocks() {
    }
}
