package com.mornfire.ymondf.mc.prelude;

import com.mornfire.ymondf.content.archive.DossierData;
import com.mornfire.ymondf.core.ModId;
import com.mornfire.ymondf.mc.progress.StoryProgressFlags;
import com.mornfire.ymondf.mc.registry.ModDataComponents;
import com.mornfire.ymondf.mc.registry.ModItems;
import com.mornfire.ymondf.sim.progress.PlayerFlags;
import com.mornfire.ymondf.sim.progress.ProgressKeys;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;

@EventBusSubscriber(modid = ModId.MOD_ID)
public final class PreludePages {
    public static final int FIRST = 109;
    public static final int LAST = 116;
    public static final int COUNT = LAST - FIRST + 1;

    public static final int REQUIRED = 5;

    public static boolean isPreludePage(int number) {
        return number >= FIRST && number <= LAST;
    }

    public static String titleKey(int number) {
        return "ymondf.fragment." + number + ".title";
    }

    public static String bodyKey(int number) {
        return "ymondf.fragment." + number + ".body";
    }

    public static List<String> titleKeys() {
        List<String> keys = new ArrayList<>(COUNT);
        for (int number = FIRST; number <= LAST; number++) {
            keys.add(titleKey(number));
        }
        return List.copyOf(keys);
    }

    public static List<String> bodyKeys() {
        List<String> keys = new ArrayList<>(COUNT);
        for (int number = FIRST; number <= LAST; number++) {
            keys.add(bodyKey(number));
        }
        return List.copyOf(keys);
    }

    public static int countHeld(Player player) {
        List<Integer> seen = new ArrayList<>();
        for (int slot = 0; slot < player.getInventory().getContainerSize(); slot++) {
            collect(player.getInventory().getItem(slot), seen);
        }
        collect(player.getOffhandItem(), seen);
        return seen.size();
    }

    private static void collect(ItemStack stack, List<Integer> seen) {
        if (stack.isEmpty() || !stack.is(ModItems.FRAGMENT.get())) {
            return;
        }
        Integer number = stack.get(ModDataComponents.FRAGMENT_NUMBER.get());
        if (number != null && isPreludePage(number) && !seen.contains(number)) {
            seen.add(number);
        }
    }

    public static int archivedCount(DossierData data) {
        int found = 0;
        for (int number = FIRST; number <= LAST; number++) {
            if (data.fragments().contains(number)) {
                found++;
            }
        }
        return found;
    }

    public static int countCollected(Player player) {
        int held = countHeld(player);
        if (!(player instanceof ServerPlayer serverPlayer)) {
            return held;
        }
        return Math.max(archivedCount(dossierData(serverPlayer)), held);
    }

    public static boolean hasEnough(Player player) {
        return countCollected(player) >= REQUIRED;
    }

    private static DossierData dossierData(ServerPlayer player) {
        int slot = DossierLedger.findDossier(player);
        if (slot < 0) {
            return new DossierData(false, false, List.of());
        }
        return player.getInventory().getItem(slot)
                .getOrDefault(ModDataComponents.DOSSIER.get(), new DossierData(false, false, List.of()));
    }

    public static void sync(Player player) {
        if (!(player instanceof ServerPlayer serverPlayer)) {
            return;
        }
        PlayerFlags flags = StoryProgressFlags.of(serverPlayer);
        flags.setCounter(ProgressKeys.PAGES, countCollected(serverPlayer));
    }

    @SubscribeEvent
    public static void onPlayerTick(PlayerTickEvent.Post event) {
        if (!(event.getEntity() instanceof ServerPlayer player) || player.tickCount % 20 != 0) {
            return;
        }
        sync(player);
    }

    private PreludePages() {
    }
}
