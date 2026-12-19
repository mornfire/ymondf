package com.mornfire.ymondf.mc.archive;

import com.mornfire.ymondf.content.archive.ArchivePages;
import com.mornfire.ymondf.content.archive.CredentialSegments;
import com.mornfire.ymondf.content.archive.DossierData;
import com.mornfire.ymondf.content.fragment.FragmentArticle;
import com.mornfire.ymondf.content.fragment.FragmentLibrary;
import com.mornfire.ymondf.mc.config.YmondfConfig;
import com.mornfire.ymondf.mc.net.DossierService;
import com.mornfire.ymondf.mc.progress.StoryProgressFlags;
import com.mornfire.ymondf.mc.registry.ModDataComponents;
import com.mornfire.ymondf.mc.registry.ModItems;
import com.mornfire.ymondf.sim.archive.ArchiveLedger;
import com.mornfire.ymondf.sim.archive.ConfirmRule;
import com.mornfire.ymondf.sim.archive.CredentialLedger;
import com.mornfire.ymondf.sim.archive.PageLedger;
import com.mornfire.ymondf.sim.progress.ProgressKeys;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.item.ItemStack;

public final class DossierArchive implements DossierService {

    public static final int KEEPER_FIRST = 109;
    public static final int KEEPER_LAST = 116;

    private static final int PROLOGUE_PAGE_INDEX = 1;

    private static final DossierData EMPTY = new DossierData(false, false, List.of());

    private final FragmentLibrary library;

    public DossierArchive(FragmentLibrary library) {
        this.library = library;
        DossierService.Holder.set(this);
    }

    public View view(ServerPlayer player) {
        return new View(pages(player), collected(player), canConfirm(player));
    }

    @Override
    public void markPageSeen(ServerPlayer player, int pageIndex) {
        if (pageIndex < 0 || pageIndex >= pages(player).size()) {
            return;
        }
        StoryProgressFlags flags = StoryProgressFlags.of(player);

        String key = ProgressKeys.pageSeen(pageIndex);
        if (flags.counter(key) == 0) {
            flags.setCounter(key, 1);
        }

        if (pageIndex != PROLOGUE_PAGE_INDEX || flags.has(ProgressKeys.PROLOGUE_READ)) {
            return;
        }
        flags.set(ProgressKeys.PROLOGUE_READ, true);
        flags.setCounter(ProgressKeys.PROLOGUE_DAY, (int) (player.serverLevel().getDayTime() / 24000L));
    }

    @Override
    public View confirm(ServerPlayer player, BlockPos pos) {
        ConfirmRule.Outcome outcome = ConfirmRule.decide(input(player));
        if (outcome == ConfirmRule.Outcome.CONFIRM) {
            ItemStack dossier = dossier(player);
            DossierData data = dossier.getOrDefault(ModDataComponents.DOSSIER.get(), EMPTY);
            dossier.set(ModDataComponents.DOSSIER.get(), data.confirm());
            player.inventoryMenu.broadcastChanges();
            player.level().playSound(null, pos, SoundEvents.AMETHYST_BLOCK_CHIME,
                    SoundSource.PLAYERS, 0.6F, 1.4F);
        } else if (outcome == ConfirmRule.Outcome.NOT_GRANTED
                || outcome == ConfirmRule.Outcome.TOO_FAR) {

            player.displayClientMessage(Component.translatable("ymondf.dossier.confirm"), true);
        }
        return view(player);
    }

    private List<Component> pages(ServerPlayer player) {
        StoryProgressFlags flags = StoryProgressFlags.of(player);
        DossierData data = dossierData(player);
        ArchiveLedger.Progress progress = ArchiveLedger.Progress.of(flags, data.confirmed(),
                data.checkpoint());
        BlockPos reception = ReceptionSites.getOrNull(flags);
        boolean windlessCleared = flags.has(ArchiveLedger.FLAG_WINDLESS_DEFEATED);

        boolean[] parts = CredentialParts.present(player);
        boolean partsComplete = CredentialLedger.complete(parts);
        if (partsComplete && !flags.has(ArchiveLedger.FLAG_CREDENTIAL_OPEN)) {
            flags.set(ArchiveLedger.FLAG_CREDENTIAL_OPEN, true);
            player.playNotifySound(
                    com.mornfire.ymondf.mc.registry.ModSounds.event("well.resonate"),
                    net.minecraft.sounds.SoundSource.PLAYERS, 1.0F, 1.0F);
        }
        boolean credentialFull = partsComplete;
        String code = credentialFull ? CredentialSegments.fullCode() : CredentialLedger.code(parts);

        List<Component> pages = new ArrayList<>();
        for (ArchiveLedger.Page page : ArchiveLedger.pages(progress)) {
            pages.add(switch (page) {
                case TRANSFER -> ArchivePages.transfer(reception);
                case OBSERVATION -> ArchivePages.observation(
                        player.getGameProfile().getName(),
                        player.level().getDayTime() / 24000L,
                        player.blockPosition(),
                        player.level().getDifficulty().getKey());
                case WINDLESS_RECORD -> ArchivePages.windlessRecord(windlessCleared);
                case WINDLESS_LEAD -> ArchivePages.windlessLead(windlessCleared);
                case CREDENTIAL -> ArchivePages.credential(credentialFull,
                        CredentialLedger.found(parts), CredentialSegments.PARTS.size(), code,
                        YmondfConfig.CREDENTIAL_URL.get());
                case RECEIPT -> ArchivePages.receipt();
            });
        }
        List<Integer> collectedPages = collected(player);
        for (int threshold : new int[] {18, 36, 54}) {
            if (collectedPages.size() >= threshold) {
                pages.add(ArchivePages.milestone(threshold, collectedPages.size()));
            }
        }
        for (int number : collectedPages) {
            library.byNumber(number).ifPresent(article -> pages.add(
                    Component.translatable(article.titleKey())
                            .append(Component.literal("\n\n"))
                            .append(Component.translatable(article.bodyKey()))));
        }
        return List.copyOf(pages);
    }

    private ConfirmRule.Input input(ServerPlayer player) {
        StoryProgressFlags flags = StoryProgressFlags.of(player);
        ItemStack dossier = dossier(player);
        boolean holds = !dossier.isEmpty();
        DossierData data = holds
                ? dossier.getOrDefault(ModDataComponents.DOSSIER.get(), EMPTY) : EMPTY;
        BlockPos reception = ReceptionSites.getOrNull(flags);
        double distanceSqr = reception == null ? Double.NaN
                : ReceptionSites.distanceSqr(player.blockPosition(), reception);
        return ConfirmRule.Input.of(flags, data.confirmed(), holds, distanceSqr);
    }

    public int archivedKeeperPages(ServerPlayer player) {
        PageLedger ledger = new PageLedger(StoryProgressFlags.of(player));
        int found = 0;
        for (int number = KEEPER_FIRST; number <= KEEPER_LAST; number++) {
            if (ledger.archived(number)) {
                found++;
            }
        }
        return found;
    }

    private List<Integer> collected(ServerPlayer player) {
        PageLedger ledger = new PageLedger(StoryProgressFlags.of(player));
        List<Integer> numbers = new ArrayList<>();
        for (FragmentArticle article : library.all()) {
            if (ledger.archived(article.number())) {
                numbers.add(article.number());
            }
        }
        return List.copyOf(numbers);
    }

    private boolean canConfirm(ServerPlayer player) {
        return ConfirmRule.canConfirm(input(player));
    }

    private static DossierData dossierData(ServerPlayer player) {
        ItemStack stack = dossier(player);
        return stack.isEmpty() ? EMPTY : stack.getOrDefault(ModDataComponents.DOSSIER.get(), EMPTY);
    }

    private static ItemStack dossier(ServerPlayer player) {
        for (int slot = 0; slot < player.getInventory().getContainerSize(); slot++) {
            ItemStack stack = player.getInventory().getItem(slot);
            if (stack.is(ModItems.DOSSIER.get())) {
                return stack;
            }
        }
        return ItemStack.EMPTY;
    }
}
