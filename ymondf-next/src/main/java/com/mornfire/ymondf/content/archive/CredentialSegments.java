package com.mornfire.ymondf.content.archive;

import java.util.List;
import java.util.Optional;

/**
 * The five three-character segments that together form the dossier credential (page 9).
 *
 * <p>Each segment comes from a different elite, as a physical part the player can hand in.
 * The order here is the order the segments are written into the dossier.</p>
 */
public final class CredentialSegments {

    public record Part(String id, String segment, String nameKey) {
    }

    /** Placeholder used for a segment the player has not found yet. */
    public static final String MASK = "\u25A1\u25A1\u25A1";

    /** Separator between segments, so the player can copy the credential by hand. */
    public static final String SEPARATOR = "-";

    public static final List<Part> PARTS = List.of(
            new Part("moon", "M7K", "ymondf.item.key_part_moon"),
            new Part("gatekeeper", "G4T", "ymondf.item.key_part_gatekeeper"),
            new Part("herald", "H9D", "ymondf.item.key_part_herald"),
            new Part("namer", "N3R", "ymondf.item.key_part_namer"),
            new Part("windless", "W5S", "ymondf.item.key_part_windless"));

    public static Optional<Part> byId(String id) {
        for (Part part : PARTS) {
            if (part.id().equals(id)) {
                return Optional.of(part);
            }
        }
        return Optional.empty();
    }

    public static String fullCode() {
        StringBuilder code = new StringBuilder(PARTS.size() * 3 + PARTS.size() - 1);
        for (int index = 0; index < PARTS.size(); index++) {
            if (index > 0) {
                code.append(SEPARATOR);
            }
            code.append(PARTS.get(index).segment());
        }
        return code.toString();
    }

    private CredentialSegments() {
    }
}
