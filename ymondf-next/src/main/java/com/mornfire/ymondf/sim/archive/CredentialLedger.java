package com.mornfire.ymondf.sim.archive;

import com.mornfire.ymondf.content.archive.CredentialSegments;

/**
 * Pure assembly rules for the dossier credential.
 *
 * <p>A missing segment is rendered as {@link CredentialSegments#MASK}, so the page can show
 * partial progress without pretending the code is complete.</p>
 */
public final class CredentialLedger {

    public static boolean[] none() {
        return new boolean[CredentialSegments.PARTS.size()];
    }

    public static int found(boolean[] present) {
        int found = 0;
        for (int index = 0; index < present.length; index++) {
            if (present[index]) {
                found++;
            }
        }
        return found;
    }

    public static boolean complete(boolean[] present) {
        return found(present) == CredentialSegments.PARTS.size();
    }

    public static String code(boolean[] present) {
        StringBuilder code = new StringBuilder(CredentialSegments.PARTS.size() * 4);
        for (int index = 0; index < CredentialSegments.PARTS.size(); index++) {
            if (index > 0) {
                code.append(CredentialSegments.SEPARATOR);
            }
            boolean has = index < present.length && present[index];
            code.append(has ? CredentialSegments.PARTS.get(index).segment() : CredentialSegments.MASK);
        }
        return code.toString();
    }

    private CredentialLedger() {
    }
}
