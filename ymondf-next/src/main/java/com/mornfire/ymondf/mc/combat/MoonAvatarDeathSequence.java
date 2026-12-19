package com.mornfire.ymondf.mc.combat;

import com.mornfire.ymondf.content.archive.DossierData;
import com.mornfire.ymondf.content.fragment.FragmentArticle;
import com.mornfire.ymondf.content.fragment.FragmentLibrary;
import com.mornfire.ymondf.mc.YmondfMod;
import com.mornfire.ymondf.mc.entity.MoonAvatarEntity;
import com.mornfire.ymondf.mc.progress.StoryProgressFlags;
import com.mornfire.ymondf.mc.registry.ModDataComponents;
import com.mornfire.ymondf.mc.registry.ModItems;
import com.mornfire.ymondf.sim.archive.PageLedger;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import net.minecraft.core.component.DataComponents;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.CustomModelData;
import net.minecraft.world.level.Level;

public final class MoonAvatarDeathSequence {

    public static final int DEATH_END_AGE = 130;

    public static final String FLAG_CONFIRMED = "ymondf:receiver_confirmed";
    public static final String FLAG_CHECKPOINT = com.mornfire.ymondf.mc.prelude.DossierLedger.FLAG_CHECKPOINT;
    public static final String FLAG_CREDENTIAL_OPEN = "ymondf:credential_opened";

    private static final String SERIES_MOON = "moon";

    private static final Set<ResourceKey<Level>> RUNNING = new HashSet<>();

    public static void begin(MoonAvatarEntity boss, ServerLevel level) {
        if (boss == null || level == null) {
            return;
        }
        RUNNING.add(level.dimension());
    }

    public static void finish(ServerLevel level) {
        if (level == null || !RUNNING.remove(level.dimension())) {
            return;
        }

        for (ServerPlayer player : List.copyOf(level.players())) {
            if (!player.isDeadOrDying()) {

                WindlessRewards.markMoonDefeated(player);
                handOver(player);
            }
        }
    }

    private static void handOver(ServerPlayer player) {
        StoryProgressFlags flags = StoryProgressFlags.of(player);
        flags.set(FLAG_CONFIRMED, true);
        flags.set(FLAG_CHECKPOINT, true);
        flags.set(FLAG_CREDENTIAL_OPEN, true);

        give(player, new ItemStack(ModItems.ABYSSAL_GREATSWORD.get()));
        give(player, new ItemStack(ModItems.MOON_PHASE_DISC.get()));
        give(player, new ItemStack(ModItems.MOON_SHARD.get(), 16 + player.getRandom().nextInt(6)));
        grantMoonFragments(player, 3);
        ensureDossier(player);
    }

    private static void grantMoonFragments(ServerPlayer player, int amount) {
        FragmentLibrary library = YmondfMod.services().get(FragmentLibrary.class);
        PageLedger ledger = new PageLedger(StoryProgressFlags.of(player));
        int granted = 0;
        for (FragmentArticle article : library.all()) {
            if (granted >= amount) {
                break;
            }
            if (!SERIES_MOON.equals(article.series()) || ledger.archived(article.number())
                    || holds(player, article.number())) {
                continue;
            }
            ItemStack stack = new ItemStack(ModItems.FRAGMENT.get());
            stack.set(ModDataComponents.FRAGMENT_NUMBER.get(), article.number());
            stack.set(DataComponents.CUSTOM_MODEL_DATA, new CustomModelData(article.texture()));
            give(player, stack);
            granted++;
        }
    }

    private static boolean holds(ServerPlayer player, int number) {
        for (int slot = 0; slot < player.getInventory().getContainerSize(); slot++) {
            ItemStack stack = player.getInventory().getItem(slot);
            if (stack.is(ModItems.FRAGMENT.get())
                    && stack.getOrDefault(ModDataComponents.FRAGMENT_NUMBER.get(), 0) == number) {
                return true;
            }
        }
        return false;
    }

    private static void ensureDossier(ServerPlayer player) {
        for (int slot = 0; slot < player.getInventory().getContainerSize(); slot++) {
            ItemStack stack = player.getInventory().getItem(slot);
            if (!stack.is(ModItems.DOSSIER.get())) {
                continue;
            }
            DossierData data = stack.getOrDefault(ModDataComponents.DOSSIER.get(),
                    new DossierData(false, false, List.of()));
            stack.set(ModDataComponents.DOSSIER.get(), data.confirm().checkpointed());
            return;
        }
        ItemStack dossier = new ItemStack(ModItems.DOSSIER.get());
        dossier.set(ModDataComponents.DOSSIER.get(), new DossierData(true, true, List.of()));
        give(player, dossier);
    }

    private static void give(ServerPlayer player, ItemStack stack) {
        if (stack.isEmpty()) {
            return;
        }
        if (!player.getInventory().add(stack)) {
            player.drop(stack, false);
        }
    }

    private MoonAvatarDeathSequence() {
    }
}
