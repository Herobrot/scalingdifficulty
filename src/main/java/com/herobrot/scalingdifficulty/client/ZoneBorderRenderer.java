package com.herobrot.scalingdifficulty.client;

import com.herobrot.scalingdifficulty.ScalingDifficulty;
import com.herobrot.scalingdifficulty.network.payload.ZoneSyncPayload;
import com.herobrot.scalingdifficulty.zone.ClientZoneTracker;
import com.herobrot.scalingdifficulty.zone.DifficultyZone;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.Camera;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.client.renderer.culling.Frustum;
import net.minecraft.client.renderer.rendertype.RenderSetup;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.resources.Identifier;
import net.minecraft.util.ARGB;
import net.minecraft.util.Mth;
import net.minecraft.util.context.ContextKey;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.client.event.ExtractLevelRenderStateEvent;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;
import org.joml.Matrix4f;

import java.util.ArrayList;
import java.util.List;

public class ZoneBorderRenderer {

    private static final int SPHERE_SEGMENTS = 64;
    private static final int MERIDIAN_COUNT = 32;
    private static final int ALPHA = 160;

    private static final double[] CIRCLE_COS = new double[SPHERE_SEGMENTS + 1];
    private static final double[] CIRCLE_SIN = new double[SPHERE_SEGMENTS + 1];
    private static final Vec3 AXIS_X = new Vec3(1.0, 0.0, 0.0);
    private static final Vec3 AXIS_Y = new Vec3(0.0, 1.0, 0.0);
    private static final Vec3 AXIS_Z = new Vec3(0.0, 0.0, 1.0);

    private static final RenderType ZONE_BORDER_TYPE = RenderType.create(
            ScalingDifficulty.MOD_ID + ":zone_border",
            RenderSetup.builder(RenderPipelines.LINES)
                    .bufferSize(RenderType.SMALL_BUFFER_SIZE)
                    .createRenderSetup()
    );

    static {
        for (int i = 0; i <= SPHERE_SEGMENTS; i++) {
            double angle = (Math.PI * 2.0 * i) / SPHERE_SEGMENTS;
            CIRCLE_COS[i] = Math.cos(angle);
            CIRCLE_SIN[i] = Math.sin(angle);
        }
    }

    public static final ContextKey<ExtractedZoneRenderData> ZONE_RENDER_DATA =
            new ContextKey<>(Identifier.fromNamespaceAndPath(ScalingDifficulty.MOD_ID, "zone_render_data"));

    public record VisibleZone(
            ZoneSyncPayload.ZoneEntry zone,
            AABB bounds
    ) {}

    public record ExtractedZoneRenderData(
            double camX,
            double camY,
            double camZ,
            List<VisibleZone> visibleZones
    ) {}

    public static void extract(ExtractLevelRenderStateEvent event) {
        if (!ScalingDifficulty.CONFIG.hudTesting) return;
        if (ClientZoneTracker.getZones().isEmpty()) return;

        String dimension = event.getLevel().dimension().toString();
        Camera camera = event.getCamera();
        Vec3 camPos = camera.position();
        double camX = camPos.x;
        double camY = camPos.y;
        double camZ = camPos.z;
        Frustum frustum = event.getFrustum();
        double maxDistanceSqr = sq(ScalingDifficulty.CONFIG.renderDistance * 16);

        List<VisibleZone> visibleZones = new ArrayList<>();
        for (ZoneSyncPayload.ZoneEntry zone : ClientZoneTracker.getZones()) {
            if (!zone.dimension().equals(dimension)) continue;
            AABB bounds = zoneBounds(zone);
            if (!withinRenderDistance(bounds, maxDistanceSqr, camX, camY, camZ)) continue;
            if (!frustum.isVisible(bounds)) continue;
            visibleZones.add(new VisibleZone(zone, bounds));
        }

        event.getRenderState().setRenderData(
                ZONE_RENDER_DATA,
                new ExtractedZoneRenderData(camX, camY, camZ, visibleZones)
        );
    }

    public static void render(RenderLevelStageEvent.AfterTranslucentBlocks event) {
        if (!ScalingDifficulty.CONFIG.hudTesting) return;

        ExtractedZoneRenderData data = event.getLevelRenderState().getRenderData(ZONE_RENDER_DATA);
        if (data == null || data.visibleZones().isEmpty()) return;

        Minecraft client = Minecraft.getInstance();
        PoseStack poseStack = event.getPoseStack();
        MultiBufferSource.BufferSource bufferSource = client.renderBuffers().bufferSource();
        VertexConsumer consumer = bufferSource.getBuffer(ZONE_BORDER_TYPE);
        Matrix4f matrix = poseStack.last().pose();

        for (VisibleZone entry : data.visibleZones()) {
            ZoneSyncPayload.ZoneEntry zone = entry.zone();
            AABB bounds = entry.bounds();
            int color = zoneColor(zone);
            if (zone.shape() == DifficultyZone.Shape.BOX)
                renderBox(consumer, matrix, bounds, color, data.camX(), data.camY(), data.camZ());
            else
                renderSphere(consumer, matrix, bounds, color, data.camX(), data.camY(), data.camZ());
        }
        bufferSource.endBatch(ZONE_BORDER_TYPE);
    }

    private static double sq(double v) { return v * v; }

    private static boolean withinRenderDistance(AABB bounds, double maxDistanceSqr, double camX, double camY, double camZ) {
        double dx = Math.max(Math.max(bounds.minX - camX, 0.0), camX - bounds.maxX);
        double dy = Math.max(Math.max(bounds.minY - camY, 0.0), camY - bounds.maxY);
        double dz = Math.max(Math.max(bounds.minZ - camZ, 0.0), camZ - bounds.maxZ);
        return dx * dx + dy * dy + dz * dz <= maxDistanceSqr;
    }

    private static AABB zoneBounds(ZoneSyncPayload.ZoneEntry zone) {
        if (zone.shape() == DifficultyZone.Shape.BOX)
            return new AABB(zone.minX(), zone.minY(), zone.minZ(), zone.maxX() + 1, zone.maxY() + 1, zone.maxZ() + 1);
        double cx = zone.minX() + 0.5;
        double cy = zone.minY() + 0.5;
        double cz = zone.minZ() + 0.5;
        return new AABB(cx - zone.radius(), cy - zone.radius(), cz - zone.radius(),
                cx + zone.radius(), cy + zone.radius(), cz + zone.radius());
    }

    private static void renderBox(VertexConsumer consumer, Matrix4f matrix, AABB bounds, int color, double camX, double camY, double camZ) {
        float x1 = (float) (bounds.minX - camX);
        float x2 = (float) (bounds.maxX - camX);
        float y1 = (float) (bounds.minY - camY);
        float y2 = (float) (bounds.maxY - camY);
        float z1 = (float) (bounds.minZ - camZ);
        float z2 = (float) (bounds.maxZ - camZ);

        for (int i = 0; i < 4; i++) {
            float x = (i & 1) == 0 ? x1 : x2;
            float z = (i & 2) == 0 ? z1 : z2;
            line(consumer, matrix, color, x, y1, z, x, y2, z);
        }
        rectangle(consumer, matrix, color, x1, x2, z1, z2, y1);
        rectangle(consumer, matrix, color, x1, x2, z1, z2, y2);
    }

    private static void renderSphere(VertexConsumer consumer, Matrix4f matrix, AABB bounds,
                                     int color, double camX, double camY, double camZ) {
        double cx = (bounds.minX + bounds.maxX) * 0.5;
        double cy = (bounds.minY + bounds.maxY) * 0.5;
        double cz = (bounds.minZ + bounds.maxZ) * 0.5;
        double radius = (bounds.maxX - bounds.minX) * 0.5;

        // Ecuador: plano XZ
        drawCircle(consumer, matrix, color, cx, cy, cz, radius, AXIS_X, AXIS_Z, camX, camY, camZ);

        // Meridianos: planos que contienen el eje Y girados cada 180/MERIDIAN_COUNT grados
        for (int m = 0; m < MERIDIAN_COUNT; m++) {
            double angle = (Math.PI * m) / MERIDIAN_COUNT;
            Vec3 horizontal = new Vec3(Math.cos(angle), 0.0, Math.sin(angle));
            drawCircle(consumer, matrix, color, cx, cy, cz, radius, horizontal, AXIS_Y, camX, camY, camZ);
        }
    }

    /** Circunferencia completa de radio dado, en el plano definido por dos ejes ortonormales. */
    private static void drawCircle(VertexConsumer consumer, Matrix4f matrix, int color,
                                   double cx, double cy, double cz, double radius,
                                   Vec3 axis1, Vec3 axis2, double camX, double camY, double camZ) {
        // Fade-in
        addFadedVertex(consumer, matrix, cx, cy, cz, axis1, radius, camX, camY, camZ);
        for (int i = 0; i <= SPHERE_SEGMENTS; i++) {
            double ox = CIRCLE_COS[i] * radius;
            double oy = CIRCLE_SIN[i] * radius;
            consumer.addVertex(matrix,
                    (float) (cx + axis1.x * ox + axis2.x * oy - camX),
                    (float) (cy + axis1.y * ox + axis2.y * oy - camY),
                    (float) (cz + axis1.z * ox + axis2.z * oy - camZ)).setColor(color);
        }
        // Fade-out
        addFadedVertex(consumer, matrix, cx, cy, cz, axis1, radius, camX, camY, camZ);
    }

    /** Vertices en axis1*radius con alpha 0: separa circulos consecutivos dentro del strip. */
    private static void addFadedVertex(VertexConsumer consumer, Matrix4f matrix,
                                       double cx, double cy, double cz,
                                       Vec3 axis1, double radius,
                                       double camX, double camY, double camZ) {
        consumer.addVertex(matrix,
                (float) (cx + axis1.x * radius - camX),
                (float) (cy + axis1.y * radius - camY),
                (float) (cz + axis1.z * radius - camZ)).setColor(0);
    }

    private static void rectangle(VertexConsumer consumer, Matrix4f matrix, int color,
                                  float x1, float x2, float z1, float z2, float y) {
        line(consumer, matrix, color, x1, y, z1, x2, y, z1);
        line(consumer, matrix, color, x2, y, z1, x2, y, z2);
        line(consumer, matrix, color, x2, y, z2, x1, y, z2);
        line(consumer, matrix, color, x1, y, z2, x1, y, z1);
    }

    private static void line(VertexConsumer consumer, Matrix4f matrix, int color,
                             float x1, float y1, float z1, float x2, float y2, float z2) {
        consumer.addVertex(matrix, x1, y1, z1).setColor(0);
        consumer.addVertex(matrix, x1, y1, z1).setColor(color);
        consumer.addVertex(matrix, x2, y2, z2).setColor(color);
        consumer.addVertex(matrix, x2, y2, z2).setColor(0);
    }

    private static int zoneColor(ZoneSyncPayload.ZoneEntry zone) {
        int hue = Math.floorMod(zone.shortId().hashCode(), 360);
        return ARGB.color(ALPHA, Mth.hsvToRgb(hue / 360.0F, 0.65F, 1.0F));
    }
}