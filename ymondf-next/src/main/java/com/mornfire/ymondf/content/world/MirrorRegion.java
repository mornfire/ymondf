package com.mornfire.ymondf.content.world;

import java.util.Map;

/**
 * 一个镜像化区域：以某个场地锚点为原点的一块长方体，按方块替换表在原地重写。
 *
 * <p>{@code flipX} 为真时，目标格子的外观取自同一区域里 X 轴镜像位置的原方块，
 * 也就是「同一块地，左右反着长」。
 */
public record MirrorRegion(
        String id,
        String anchor,
        int offsetX, int offsetY, int offsetZ,
        int sizeX, int sizeY, int sizeZ,
        boolean flipX,
        boolean fullTier,
        Map<String, String> replace) {

    public MirrorRegion {
        replace = Map.copyOf(replace);
    }

    public int volume() {
        return sizeX * sizeY * sizeZ;
    }

    public boolean appliesIn(boolean fullMode) {
        return fullMode || !fullTier;
    }
}
