package com.mornfire.ymondf.sim.mirror;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/**
 * 镜像化的纯计算部分：不碰 Minecraft 类型，输入「怎么查方块 id」和区域形状，
 * 输出要写的格子清单。真正的方块读写与存档交给 mc 层。
 */
public final class MirrorPlanner {

    /** 查询方块 id（命名空间形式，例如 {@code minecraft:stone}）。 */
    public interface BlockView {
        String blockId(int x, int y, int z);
    }

    /** 一格要做的替换：{@code from} 是原方块，{@code to} 是替换后的方块。 */
    public record Cell(int x, int y, int z, String from, String to) {
    }

    public static List<Cell> plan(int originX, int originY, int originZ,
                                  int sizeX, int sizeY, int sizeZ,
                                  boolean flipX,
                                  Map<String, String> replace,
                                  BlockView view) {
        List<Cell> cells = new ArrayList<>();
        if (view == null || replace == null || replace.isEmpty()) {
            return cells;
        }
        for (int x = 0; x < sizeX; x++) {
            int sourceX = flipX ? sizeX - 1 - x : x;
            for (int y = 0; y < sizeY; y++) {
                for (int z = 0; z < sizeZ; z++) {
                    int targetX = originX + x;
                    int worldY = originY + y;
                    int worldZ = originZ + z;
                    String from = view.blockId(originX + sourceX, worldY, worldZ);
                    if (from == null) {
                        continue;
                    }
                    String to = replace.get(from);
                    if (to == null || to.equals(from)) {
                        continue;
                    }
                    cells.add(new Cell(targetX, worldY, worldZ, from, to));
                }
            }
        }
        return cells;
    }

    public static int countBySource(List<Cell> cells) {
        return cells.size();
    }

    private MirrorPlanner() {
    }
}
