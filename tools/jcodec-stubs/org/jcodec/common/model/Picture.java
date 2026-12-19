package org.jcodec.common.model;

public class Picture {
    protected Picture() {
    }

    public static Picture create(int width, int height, ColorSpace colorSpace) {
        throw new UnsupportedOperationException("compile-time stub");
    }

    public int getWidth() {
        throw new UnsupportedOperationException("compile-time stub");
    }

    public int getHeight() {
        throw new UnsupportedOperationException("compile-time stub");
    }

    public byte[] getPlaneData(int plane) {
        throw new UnsupportedOperationException("compile-time stub");
    }
}
