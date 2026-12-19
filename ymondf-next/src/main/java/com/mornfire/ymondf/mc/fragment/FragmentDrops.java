package com.mornfire.ymondf.mc.fragment;

import com.mornfire.ymondf.content.fragment.FragmentArticle;
import com.mornfire.ymondf.content.fragment.FragmentLibrary;
import com.mornfire.ymondf.core.ModId;
import com.mornfire.ymondf.mc.YmondfMod;
import com.mornfire.ymondf.mc.progress.StoryProgressFlags;
import com.mornfire.ymondf.mc.registry.ModDataComponents;
import com.mornfire.ymondf.mc.registry.ModItems;
import com.mornfire.ymondf.sim.archive.PageLedger;
import java.util.List;
import java.util.Optional;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.TagKey;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.CustomModelData;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.living.LivingDropsEvent;
import net.neoforged.neoforge.event.entity.player.PlayerWakeUpEvent;
import net.neoforged.neoforge.event.level.BlockEvent;

@EventBusSubscriber(modid = ModId.MOD_ID)
public final class FragmentDrops {
    private static final float MOB_CHANCE = 0.03F;
    private static final float BLOCK_CHANCE = 0.0005F;
    private static final float SLEEP_CHANCE = 0.05F;
    private static final float ELITE_CHANCE = 0.45F;
    private static final float BOSS_CHANCE = 1.0F;

    private static final String SERIES_MOON = "moon";
    private static final String SERIES_GATE = "gate";
    private static final String TIER_BOSS = "boss";

    private static final TagKey<EntityType<?>> ELITE =
            TagKey.create(Registries.ENTITY_TYPE,
                    ResourceLocation.fromNamespaceAndPath(ModId.MOD_ID, "fragment_elite"));
    private static final TagKey<EntityType<?>> BOSS =
            TagKey.create(Registries.ENTITY_TYPE,
                    ResourceLocation.fromNamespaceAndPath(ModId.MOD_ID, "fragment_boss"));

    @SubscribeEvent
    public static void onDrops(LivingDropsEvent event) {
        if (!event.isRecentlyHit() || !(event.getEntity().level() instanceof ServerLevel level)) {
            return;
        }
        if (!(event.getSource().getEntity() instanceof ServerPlayer player)) {
            return;
        }
        boolean key;
        float chance;
        if (event.getEntity().getType().is(BOSS)) {
            chance = BOSS_CHANCE;
            key = true;
        } else if (event.getEntity().getType().is(ELITE)) {
            chance = ELITE_CHANCE;
            key = true;
        } else if (event.getEntity() instanceof Monster) {
            chance = MOB_CHANCE;
            key = false;
        } else {
            return;
        }
        if (level.random.nextFloat() >= chance) {
            return;
        }
        roll(player, key).ifPresent(article -> event.getDrops().add(
                new ItemEntity(level, event.getEntity().getX(), event.getEntity().getY(),
                        event.getEntity().getZ(), fragmentStack(article))));
    }

    @SubscribeEvent
    public static void onBlockBreak(BlockEvent.BreakEvent event) {
        if (!(event.getPlayer() instanceof ServerPlayer player) || player.isCreative()) {
            return;
        }
        if (player.getRandom().nextFloat() >= BLOCK_CHANCE) {
            return;
        }
        roll(player, false).ifPresent(article ->
                player.getInventory().placeItemBackInInventory(fragmentStack(article)));
    }

    @SubscribeEvent
    public static void onWakeUp(PlayerWakeUpEvent event) {
        if (event.wakeImmediately() || !(event.getEntity() instanceof ServerPlayer player)) {
            return;
        }
        if (player.getRandom().nextFloat() >= SLEEP_CHANCE) {
            return;
        }
        roll(player, false).ifPresent(article ->
                player.getInventory().placeItemBackInInventory(fragmentStack(article)));
    }

    public static ItemStack fragmentStack(FragmentArticle article) {
        ItemStack stack = new ItemStack(ModItems.FRAGMENT.get());
        stack.set(ModDataComponents.FRAGMENT_NUMBER.get(), article.number());
        stack.set(DataComponents.CUSTOM_MODEL_DATA, new CustomModelData(article.texture()));
        return stack;
    }

    /** Action drops: the first page of a series the player neither archived nor holds. */
    public static Optional<FragmentArticle> nextOfSeries(ServerPlayer player, String series) {
        FragmentLibrary library = YmondfMod.services().find(FragmentLibrary.class).orElse(null);
        if (library == null) {
            return Optional.empty();
        }
        PageLedger ledger = new PageLedger(StoryProgressFlags.of(player));
        return library.series(series).stream()
                .filter(article -> !ledger.archived(article.number()))
                .filter(article -> !holds(player, article.number()))
                .findFirst();
    }

    public static void give(ServerPlayer player, FragmentArticle article) {
        player.getInventory().placeItemBackInInventory(fragmentStack(article));
    }

    static Optional<FragmentArticle> roll(ServerPlayer player, boolean key) {
        FragmentLibrary library = YmondfMod.services().find(FragmentLibrary.class).orElse(null);
        if (library == null) {
            return Optional.empty();
        }
        PageLedger ledger = new PageLedger(StoryProgressFlags.of(player));
        List<FragmentArticle> pool = library.all().stream()
                .filter(article -> !SERIES_MOON.equals(article.series()))
                .filter(article -> !SERIES_GATE.equals(article.series()))
                .filter(article -> !ledger.archived(article.number()))
                .filter(article -> !holds(player, article.number()))
                .filter(article -> !key || TIER_BOSS.equals(article.tier()))
                .toList();
        if (pool.isEmpty()) {
            return Optional.empty();
        }
        if (key) {
            return Optional.of(pool.get(0));
        }
        return Optional.of(pool.get(player.getRandom().nextInt(pool.size())));
    }

    private static boolean holds(ServerPlayer player, int number) {
        if (isFragment(player.getOffhandItem(), number)) {
            return true;
        }
        for (int slot = 0; slot < player.getInventory().getContainerSize(); slot++) {
            if (isFragment(player.getInventory().getItem(slot), number)) {
                return true;
            }
        }
        return false;
    }

    private static boolean isFragment(ItemStack stack, int number) {
        return stack.is(ModItems.FRAGMENT.get())
                && Integer.valueOf(number).equals(stack.get(ModDataComponents.FRAGMENT_NUMBER.get()));
    }

    private FragmentDrops() {
    }
}
