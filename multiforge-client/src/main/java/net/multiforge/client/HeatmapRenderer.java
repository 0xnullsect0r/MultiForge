/*
 * MultiForge — Copyright (c) 2026 MultiForge authors.
 * This program is free software: you can redistribute it and/or modify
 * it under the terms of the GNU General Public License as published by
 * the Free Software Foundation, version 3.
 * This program is distributed in the hope that it will be useful, but
 * WITHOUT ANY WARRANTY; without even the implied warranty of
 * MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE. See the GNU
 * General Public License for more details.
 * You should have received a copy of the GNU General Public License
 * along with this program. If not, see <https://www.gnu.org/licenses/>.
 */
package net.multiforge.client;

import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.renderer.debug.DebugRenderer;
import net.minecraft.gizmos.GizmoStyle;
import net.minecraft.gizmos.Gizmos;
import net.minecraft.util.ARGB;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.Vec3;
import net.multiforge.client.wire.DebugPacketCodec;
import net.multiforge.client.wire.DebugPayload;

/**
 * Blends a translucent per-chunk tint over the ground near the player,
 * coloured by {@code HEATMAP_UPDATE} (protocol §7.3).
 *
 * <p>From a protocol-4 server (v1.9.0) the value is the chunk's own tick
 * time: green below 0.1 ms, yellow at 1 ms, red at 5 ms and above. From an
 * older server it is the owning region's average, on the old scale: green
 * below 5 ms, yellow at 20 ms, red at 50 ms. Colours interpolate between the
 * anchors.
 *
 * <p>Each chunk is drawn as 4×4-block cells laid on the terrain surface
 * (the client's motion-blocking heightmap), for chunks the client has
 * loaded within {@link #MAX_RADIUS_CHUNKS} of the player. Until v1.7.1 it
 * was one flat sheet per chunk at the player's feet, which floated over
 * low ground, vanished under high ground and moved up and down with the
 * player.
 *
 * <p>26.1: NeoForge's stage-based level render is gone; this is now a
 * {@link DebugRenderer.SimpleDebugRenderer} that emits filled {@link
 * Gizmos#rect} quads per cell, in camera-relative coordinates like
 * Vanilla's own debug gizmos. Registered via {@code
 * RegisterDebugRenderersEvent}; the emit hook runs every frame, not only
 * while F3 is open, so the v1.3.16 always-on behaviour is kept.
 */
public final class HeatmapRenderer implements DebugRenderer.SimpleDebugRenderer {

    /** Per-chunk scale (protocol 4+): ms per tick one chunk costs. */
    static final float[] CHUNK_SCALE = {0.1F, 1.0F, 5.0F};
    /** Region-average scale (older servers): ms per tick of the whole region. */
    static final float[] REGION_SCALE = {5.0F, 20.0F, 50.0F};

    private static final float ALPHA = 110F / 255F;
    /** Lifts each cell just above the surface so it does not z-fight the ground. */
    private static final double SURFACE_OFFSET = 0.05;
    /** Cell size in blocks: a chunk is drawn as (16 / CELL)² cells following the terrain. */
    private static final int CELL = 4;
    /** Chunks drawn in each direction from the player, at most. */
    private static final int MAX_RADIUS_CHUNKS = 12;

    private final DebugHudState state;

    HeatmapRenderer(DebugHudState state) {
        this.state = state;
    }

    @Override
    public void emitGizmos(
            double camX,
            double camY,
            double camZ,
            net.minecraft.util.debug.DebugValueAccess debugValues,
            net.minecraft.client.renderer.culling.Frustum frustum,
            float partialTicks) {
        if (!state.overlaysEnabled() || !MultiForgeDebugConfig.HEATMAP.get()) {
            return;
        }
        Minecraft mc = Minecraft.getInstance();
        ClientLevel level = mc.level;
        LocalPlayer player = mc.player;
        if (level == null || player == null) {
            return;
        }
        DebugPayload.HeatmapUpdate heatmap = state.latestHeatmap();
        if (heatmap == null || heatmap.heats().isEmpty()) {
            return;
        }
        if (!heatmap.worldId().equals(level.dimension().identifier().toString())) {
            return;
        }

        int playerChunkX = player.chunkPosition().x();
        int playerChunkZ = player.chunkPosition().z();
        int radius = Math.min(MAX_RADIUS_CHUNKS, mc.options.getEffectiveRenderDistance());

        float[] scale = scaleFor(state.serverProtocol());
        for (DebugPayload.ChunkHeat heat : heatmap.heats()) {
            if (Math.abs(heat.chunkX() - playerChunkX) > radius || Math.abs(heat.chunkZ() - playerChunkZ) > radius) {
                continue;
            }
            if (!level.hasChunk(heat.chunkX(), heat.chunkZ())) {
                continue;
            }
            GizmoStyle style = GizmoStyle.fill(argbFor(heat.heatMspt(), scale));
            int bx = heat.chunkX() * 16;
            int bz = heat.chunkZ() * 16;
            for (int cx = 0; cx < 16; cx += CELL) {
                for (int cz = 0; cz < 16; cz += CELL) {
                    // Surface height at the cell's centre; the cell lies just above it.
                    double y = level.getHeight(Heightmap.Types.MOTION_BLOCKING, bx + cx + CELL / 2, bz + cz + CELL / 2)
                            + SURFACE_OFFSET
                            - camY;
                    Vec3 sw = new Vec3(bx + cx - camX, y, bz + cz - camZ);
                    Vec3 se = new Vec3(bx + cx - camX, y, bz + cz + CELL - camZ);
                    Vec3 ne = new Vec3(bx + cx + CELL - camX, y, bz + cz + CELL - camZ);
                    Vec3 nw = new Vec3(bx + cx + CELL - camX, y, bz + cz - camZ);
                    Gizmos.rect(sw, se, ne, nw, style);
                }
            }
        }
    }

    /** The colour scale for what a server speaking {@code protocol} puts in the heat slot. */
    static float[] scaleFor(int protocol) {
        return protocol >= DebugPacketCodec.PER_CHUNK_HEAT_PROTOCOL ? CHUNK_SCALE : REGION_SCALE;
    }

    /** RGBA for {@code mspt} on {@code scale} = {green up to, yellow at, red at}. */
    static int[] colorFor(float mspt, float[] scale) {
        float green = scale[0];
        float yellow = scale[1];
        float red = scale[2];
        float r;
        float g;
        if (mspt <= green) {
            r = 0F;
            g = 1F;
        } else if (mspt <= yellow) {
            float t = (mspt - green) / (yellow - green);
            r = t;
            g = 1F;
        } else {
            float t = Math.min(1F, (mspt - yellow) / (red - yellow));
            r = 1F;
            g = 1F - t;
        }
        return new int[] {(int) (r * 255), (int) (g * 255), 0, (int) (ALPHA * 255)};
    }

    /** {@link #colorFor(float, float[])} as a packed ARGB gizmo colour. */
    static int argbFor(float mspt, float[] scale) {
        int[] rgba = colorFor(mspt, scale);
        return ARGB.colorFromFloat(ALPHA, rgba[0] / 255F, rgba[1] / 255F, rgba[2] / 255F);
    }
}
