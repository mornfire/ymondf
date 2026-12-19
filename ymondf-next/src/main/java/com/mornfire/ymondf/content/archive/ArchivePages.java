package com.mornfire.ymondf.content.archive;

import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.network.chat.Style;

public final class ArchivePages {

    public static final String OBSERVATION_LINE = "ymondf.dossier.observation";
    public static final String CREDENTIAL_LINE = "ymondf.dossier.credential";
    public static final String CREDENTIAL_UNLOCKED_LINE = "ymondf.dossier.credential.full";
    public static final String CREDENTIAL_PARTS_LINE = "ymondf.dossier.credential.parts";
    public static final String CREDENTIAL_URL_LINE = "ymondf.dossier.credential.url";

    private static final String UNKNOWN_POINT = "—";
    private static final int TITLE_COLOR = 0x2E2A26;
    private static final int BODY_COLOR = 0x3A342C;
    private static final int CODE_COLOR = 0xB0863A;

    public static Component transfer(BlockPos reception) {
        return Component.empty()
                .append(title("ymondf.dossier.transfer.title"))
                .append(nl())
                .append(nl())
                .append(field("ymondf.dossier.line.no", Component.literal("YMONDF-01")))
                .append(field("ymondf.dossier.line.source",
                        Component.translatable("ymondf.dossier.transfer.redacted")))
                .append(field("ymondf.dossier.line.receiver",
                        Component.translatable("ymondf.dossier.transfer.receiver")))
                .append(field("ymondf.dossier.line.point",
                        Component.literal(reception == null ? UNKNOWN_POINT : formatPos(reception))))
                .append(field("ymondf.dossier.line.status",
                        Component.translatable("ymondf.dossier.transfer.status")))
                .append(field("ymondf.dossier.line.manifest",
                        Component.translatable("ymondf.dossier.transfer.manifest")))
                .append(nl())

                .append(line("ymondf.dossier.transfer.note.1"))
                .append(line("ymondf.dossier.transfer.note.2"))
                .append(line("ymondf.dossier.transfer.note.3"))
                .append(nl())
                .append(line("ymondf.dossier.transfer.footer"));
    }

    public static Component observation(String observer, long day, BlockPos pos, String difficulty) {
        return Component.empty()
                .append(title("ymondf.dossier.observation.title"))
                .append(nl())
                .append(nl())
                .append(field("ymondf.dossier.observation.observer", Component.literal(observer)))
                .append(field("ymondf.dossier.observation.day", Component.literal(Long.toString(day))))
                .append(field("ymondf.dossier.observation.position",
                        Component.literal(pos == null ? UNKNOWN_POINT : formatPos(pos))))
                .append(field("ymondf.dossier.observation.difficulty", Component.literal(difficulty)))
                .append(nl())
                .append(line(OBSERVATION_LINE));
    }

    public static Component milestone(int archived) {
        int threshold = archived >= 54 ? 54 : archived >= 36 ? 36 : 18;
        return milestone(threshold, archived);
    }

    public static Component milestone(int threshold, int archived) {
        return Component.empty()
                .append(title("ymondf.dossier.milestone.title"))
                .append(nl())
                .append(nl())
                .append(body(Component.translatable("ymondf.dossier.milestone.body",
                        Component.literal(Integer.toString(threshold)),
                        Component.literal(Integer.toString(archived)))));
    }

    public static Component windlessLead(boolean reached) {
        return line(reached ? "ymondf.dossier.four.reached" : "ymondf.dossier.four.before");
    }

    public static Component windlessRecord(boolean cleared) {
        return line(cleared ? "ymondf.dossier.five.after" : "ymondf.dossier.five.before");
    }

    public static Component credential(boolean full, int found, int total, String code, String url) {
        MutableComponent text = Component.empty();
        if (!full) {
            text.append(body(Component.translatable(CREDENTIAL_PARTS_LINE,
                    Component.literal(Integer.toString(found)),
                    Component.literal(Integer.toString(total)))));
            text.append(nl()).append(nl());
        }
        text.append(body(Component.translatable(full ? CREDENTIAL_UNLOCKED_LINE : CREDENTIAL_LINE,
                codeLine(code))));
        if (full && url != null && !url.isBlank()) {
            text.append(nl()).append(nl());
            text.append(body(Component.translatable(CREDENTIAL_URL_LINE, Component.literal(url))));
        }
        return text;
    }

    public static Component receipt() {
        return Component.empty()
                .append(title("ymondf.dossier.receipt.title"))
                .append(nl())
                .append(nl())
                .append(body(Component.translatable("ymondf.dossier.receipt.line")));
    }

    private static Component body(Component component) {
        return component.copy().withStyle(Style.EMPTY.withColor(BODY_COLOR));
    }

    private static Component codeLine(String code) {
        return Component.literal(code).withStyle(Style.EMPTY.withColor(CODE_COLOR).withBold(true));
    }

    private static Component title(String key) {
        return Component.translatable(key).withStyle(Style.EMPTY.withColor(TITLE_COLOR));
    }

    private static Component field(String key, Component value) {
        return Component.translatable(key, value)
                .withStyle(Style.EMPTY.withColor(BODY_COLOR)).append(nl());
    }

    private static Component nl() {
        return Component.literal("\n");
    }

    private static String formatPos(BlockPos pos) {
        return pos.getX() + " " + pos.getY() + " " + pos.getZ();
    }

    private static MutableComponent line(String key) {
        return Component.translatable(key).withStyle(Style.EMPTY.withColor(BODY_COLOR));
    }

    private ArchivePages() {
    }
}
