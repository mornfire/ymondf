package com.mornfire.ymondf.sim.archive;

import com.mornfire.ymondf.sim.progress.PlayerFlags;
import java.util.ArrayList;
import java.util.List;

public final class ArchiveLedger {
    public static final String FLAG_MOON_DEFEATED = "ymondf:moon_first_defeated";
    public static final String FLAG_WINDLESS_DEFEATED = "ymondf:windless_defeated";
    public static final String FLAG_CREDENTIAL_OPEN = "ymondf:credential_opened";
    public static final String FLAG_SHELL_DEFEATED = "ymondf:shell_defeated";

    public enum Page {
        TRANSFER,
        OBSERVATION,
        WINDLESS_LEAD,
        WINDLESS_RECORD,
        CREDENTIAL,
        RECEIPT
    }

    public record Progress(boolean confirmed, boolean checkpoint, boolean moonDefeated,
                           boolean windlessDefeated, boolean credentialOpen, boolean shellDefeated) {

        public static Progress of(PlayerFlags flags, boolean confirmed, boolean checkpoint) {
            return new Progress(confirmed, checkpoint,
                    flags.has(FLAG_MOON_DEFEATED), flags.has(FLAG_WINDLESS_DEFEATED),
                    flags.has(FLAG_CREDENTIAL_OPEN), flags.has(FLAG_SHELL_DEFEATED));
        }
    }

    public static List<Page> pages(Progress progress) {
        List<Page> pages = new ArrayList<>(5);
        pages.add(Page.TRANSFER);
        if (progress.confirmed()) {
            pages.add(Page.OBSERVATION);
        }
        if (progress.moonDefeated()) {
            pages.add(Page.WINDLESS_RECORD);
            pages.add(Page.WINDLESS_LEAD);
        }
        if (progress.checkpoint()) {
            pages.add(Page.CREDENTIAL);
        }
        if (progress.shellDefeated()) {
            pages.add(Page.RECEIPT);
        }
        return List.copyOf(pages);
    }

    private ArchiveLedger() {
    }
}
