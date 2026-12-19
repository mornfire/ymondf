package org.jcodec.common.model;

public final class ColorSpace {
    public static final ColorSpace RGB = new ColorSpace(3);

    public final int nComp;

    private ColorSpace(int nComp) {
        this.nComp = nComp;
    }
}
