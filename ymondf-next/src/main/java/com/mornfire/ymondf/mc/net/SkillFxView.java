package com.mornfire.ymondf.mc.net;

import net.minecraft.world.phys.Vec3;

public interface SkillFxView {
    void add(int kind, Vec3 at, Vec3 to, int color, float size, int life, float param);

    final class Holder {
        private static volatile SkillFxView view;

        public static void set(SkillFxView value) {
            view = value;
        }

        public static boolean available() {
            return view != null;
        }

        public static void add(int kind, Vec3 at, Vec3 to, int color, float size, int life,
                               float param) {
            SkillFxView current = view;
            if (current != null) {
                current.add(kind, at, to, color, size, life, param);
            }
        }

        private Holder() {
        }
    }
}
