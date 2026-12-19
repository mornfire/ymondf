package com.mornfire.ymondf.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mornfire.ymondf.core.ModId;
import com.mornfire.ymondf.mc.world.ArenaBuilder;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientPlayerNetworkEvent;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import org.joml.Matrix4f;

@EventBusSubscriber(modid = ModId.MOD_ID, value = Dist.CLIENT)
public final class WorldMutationRenderer {
    private static final ResourceLocation GLOW =
            ResourceLocation.fromNamespaceAndPath(ModId.MOD_ID, "textures/environment/fx_glow.png");

    private static final int SCAN_INTERVAL = 40;
    private static final double SCAN_RADIUS = 24.0D;
    private static final double RENDER_RANGE = 96.0D;
    private static final int MAX_MARKERS = 2048;

    private static final float ALPHA = 0.30F;

    private static final int COLOR_WALL = 0x3A2A55;
    private static final int COLOR_CAGE = 0x4A6E9E;
    private static final int COLOR_FIRE = 0xFF7A2A;
    private static final int COLOR_SOUL_FIRE = 0x6FB6FF;
    private static final int COLOR_MAGMA = 0xFF4A1A;
    private static final int COLOR_BARRIER = 0xD8D8D8;

    private record Marker(BlockPos pos, int color) {
    }

    private static final List<Marker> MARKERS = new ArrayList<>();
    private static boolean enabled = true;
    private static int scanTick;

    public static void setEnabled(boolean value) {
        enabled = value;
        if (!enabled) {
            MARKERS.clear();
        }
    }

    public static boolean enabled() {
        return enabled;
    }

    public static void toggle() {
        setEnabled(!enabled);
    }

    @SubscribeEvent
    public static void onClientTick(ClientTickEvent.Post event) {
        if (!enabled) {
            MARKERS.clear();
            return;
        }
        Minecraft minecraft = Minecraft.getInstance();
        if (minecraft.level == null || minecraft.player == null
                || !minecraft.level.dimension().location().equals(ArenaBuilder.DIMENSION)) {
            MARKERS.clear();
            return;
        }
        if (++scanTick % SCAN_INTERVAL != 0) {
            return;
        }
        scan(minecraft.level, minecraft.player.position());
    }

    private static void scan(Level level, Vec3 center) {
        MARKERS.clear();
        int minX = (int) Math.floor(center.x - SCAN_RADIUS);
        int maxX = (int) Math.ceil(center.x + SCAN_RADIUS);
        int minY = (int) Math.floor(center.y - SCAN_RADIUS);
        int maxY = (int) Math.ceil(center.y + SCAN_RADIUS);
        int minZ = (int) Math.floor(center.z - SCAN_RADIUS);
        int maxZ = (int) Math.ceil(center.z + SCAN_RADIUS);
        BlockPos.MutableBlockPos cursor = new BlockPos.MutableBlockPos();
        for (int x = minX; x <= maxX; x++) {
            for (int y = minY; y <= maxY; y++) {
                for (int z = minZ; z <= maxZ; z++) {
                    BlockState state = level.getBlockState(cursor.set(x, y, z));
                    int color = colorOf(state);
                    if (color == 0) {
                        continue;
                    }
                    MARKERS.add(new Marker(cursor.immutable(), color));
                    if (MARKERS.size() >= MAX_MARKERS) {
                        return;
                    }
                }
            }
        }
    }

    private static int colorOf(BlockState state) {
        if (state.is(Blocks.BLACK_WOOL)) {
            return COLOR_WALL;
        }
        if (state.is(Blocks.TINTED_GLASS)) {
            return COLOR_CAGE;
        }
        if (state.is(Blocks.FIRE)) {
            return COLOR_FIRE;
        }
        if (state.is(Blocks.SOUL_FIRE)) {
            return COLOR_SOUL_FIRE;
        }
        if (state.is(Blocks.MAGMA_BLOCK)) {
            return COLOR_MAGMA;
        }
        if (state.is(Blocks.BARRIER)) {
            return COLOR_BARRIER;
        }
        return 0;
    }

    @SubscribeEvent
    public static void onRenderLevel(RenderLevelStageEvent event) {
        if (event.getStage() != RenderLevelStageEvent.Stage.AFTER_LEVEL || MARKERS.isEmpty()) {
            return;
        }
        Minecraft minecraft = Minecraft.getInstance();
        PoseStack pose = event.getPoseStack();
        MultiBufferSource buffer = minecraft.renderBuffers().bufferSource();
        Vec3 camera = event.getCamera().getPosition();
        int alpha = (int) (ALPHA * 255.0F);
        for (Marker marker : MARKERS) {
            Vec3 at = Vec3.atCenterOf(marker.pos());
            if (at.distanceToSqr(camera) > RENDER_RANGE * RENDER_RANGE) {
                continue;
            }
            pose.pushPose();
            pose.translate(at.x - camera.x, at.y - camera.y, at.z - camera.z);
            VertexConsumer consumer = buffer.getBuffer(RenderType.entityTranslucentEmissive(GLOW));
            cube(consumer, pose.last().pose(), (alpha << 24) | marker.color());
            pose.popPose();
        }
    }

    private static void cube(VertexConsumer consumer, Matrix4f matrix, int argb) {
        float h = 0.502F;

        face(consumer, matrix, argb, -h, -h, -h, -h, -h, h, -h, h, h, -h, h, -h);
        face(consumer, matrix, argb, h, -h, h, h, -h, -h, h, h, -h, h, h, h);

        face(consumer, matrix, argb, -h, -h, h, -h, -h, -h, h, -h, -h, h, -h, h);
        face(consumer, matrix, argb, -h, h, -h, -h, h, h, h, h, h, h, h, -h);

        face(consumer, matrix, argb, h, -h, -h, -h, -h, -h, -h, h, -h, h, h, -h);
        face(consumer, matrix, argb, -h, -h, h, h, -h, h, h, h, h, -h, h, h);
    }

    private static void face(VertexConsumer consumer, Matrix4f matrix, int argb,
                             float x0, float y0, float z0, float x1, float y1, float z1,
                             float x2, float y2, float z2, float x3, float y3, float z3) {
        vertex(consumer, matrix, x0, y0, z0, argb, 0.0F, 1.0F);
        vertex(consumer, matrix, x1, y1, z1, argb, 1.0F, 1.0F);
        vertex(consumer, matrix, x2, y2, z2, argb, 1.0F, 0.0F);
        vertex(consumer, matrix, x3, y3, z3, argb, 0.0F, 0.0F);
    }

    private static void vertex(VertexConsumer consumer, Matrix4f matrix, float x, float y, float z,
                               int argb, float u, float v) {
        consumer.addVertex(matrix, x, y, z)
                .setColor(argb)
                .setUv(u, v)
                .setOverlay(OverlayTexture.NO_OVERLAY)
                .setLight(LightTexture.FULL_BRIGHT)
                .setNormal(0.0F, 0.0F, 1.0F);
    }

    @SubscribeEvent
    public static void onLoggingOut(ClientPlayerNetworkEvent.LoggingOut event) {
        MARKERS.clear();
    }

    @SubscribeEvent
    public static void onDimensionChange(PlayerEvent.PlayerChangedDimensionEvent event) {
        MARKERS.clear();
    }

    private WorldMutationRenderer() {
    }
}
