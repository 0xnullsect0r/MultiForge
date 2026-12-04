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

import java.awt.Color;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.renderer.debug.DebugRenderer;
import net.minecraft.gizmos.Gizmos;
import net.minecraft.util.ARGB;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.phys.Vec3;

/**
 * Draws vertical strips along the seams where two adjacent chunks
 * belong to different regions. Walks a grid around the player and, for
 * each chunk, draws a line strip on its north and west edge when the
 * neighbour across that edge has a different owning region. Each strip
 * runs from the bottom of the world to the build limit, since a region
 * owns whole chunks (before v1.8.0 it was a 48-block band that followed
 * the player's height).
 *
 * <p>As of v1.4.0 the ownership behind those seams is <b>real</b>. From
 * v1.3.5 through v1.3.18 this class hash-picked a region id from the
 * chunk coordinates modulo the live region count: the seams it drew
 * were an artifact of how many regions happened to exist, they
 * re-shuffled whenever a region merged or split, and they had no
 * relationship to which region actually owned anything. That was
 * documented as a known limitation here while {@code
 * docs/debugging-violations.md} simultaneously told operators to use
 * the overlay to diagnose real ownership bugs.
 *
 * <p>Now the server ships the true section→region mapping over {@code
 * CHUNK_OWNERSHIP} (protocol §7.7) and this renderer reads it from
 * {@link DebugHudState#regionIdAtChunk(int, int)}. Ownership is tracked
 * per section, so seams appear on section boundaries — that is the
 * genuine ownership boundary, not a coarsening.
 *
 * <p>If no ownership frame has arrived for the current dimension —
 * because the overlay is switched off, or the server predates protocol
 * version 2 — this draws <b>nothing</b>. There is deliberately no
 * fallback to the old hash: inventing a plausible-looking boundary is
 * the defect being fixed.
 *
 * <p>26.1: NeoForge's stage-based level render is gone; this is now a
 * {@link DebugRenderer.SimpleDebugRenderer} that emits {@link Gizmos}
 * lines (exactly how Vanilla's own chunk-border renderer draws), so the
 * engine owns batching and camera handling. Registered via {@code
 * RegisterDebugRenderersEvent}; the emit hook runs every frame, not
 * only while F3 is open, so the v1.3.16 always-on behaviour is kept.
 */
public final class ChunkBorderRenderer implements DebugRenderer.SimpleDebugRenderer {

    private static final float LINE_ALPHA = 0.75F;

    private final DebugHudState state;

    ChunkBorderRenderer(DebugHudState state) {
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
        if (!state.overlaysEnabled() || !MultiForgeDebugConfig.CHUNK_BORDERS.get()) {
            return;
        }
        Minecraft mc = Minecraft.getInstance();
        ClientLevel level = mc.level;
        LocalPlayer player = mc.player;
        if (level == null || player == null) {
            return;
        }
        if (!state.hasOwnershipFor(level.dimension().identifier().toString())) {
            return;
        }

        int radius = MultiForgeDebugConfig.BORDER_RADIUS_CHUNKS.get();
        ChunkPos center = player.chunkPosition();

        // A region owns whole chunks, so a seam runs from the bottom of the
        // world to the build limit, like the pin box. getMaxY() is inclusive,
        // hence the +1 for an exclusive top (Vanilla's own border renderer
        // does the same).
        double yLow = level.getMinY();
        double yHigh = level.getMaxY() + 1.0;

        for (int dx = -radius; dx <= radius; dx++) {
            for (int dz = -radius; dz <= radius; dz++) {
                int chunkX = center.x() + dx;
                int chunkZ = center.z() + dz;
                Long here = state.regionIdAtChunk(chunkX, chunkZ);
                if (here == null) {
                    // Section not loaded / not owned — no seam to draw.
                    continue;
                }

                // North seam: this chunk vs. (chunkX, chunkZ - 1).
                if (dz > -radius) {
                    Long north = state.regionIdAtChunk(chunkX, chunkZ - 1);
                    if (differs(here, north)) {
                        drawSeamZ(camX, camY, camZ, chunkX, chunkZ, yLow, yHigh, here);
                    }
                }

                // West seam: this chunk vs. (chunkX - 1, chunkZ).
                if (dx > -radius) {
                    Long west = state.regionIdAtChunk(chunkX - 1, chunkZ);
                    if (differs(here, west)) {
                        drawSeamX(camX, camY, camZ, chunkX, chunkZ, yLow, yHigh, here);
                    }
                }
            }
        }
    }

    /**
     * A seam exists where the neighbour is owned by a <em>different</em>
     * region. An unknown neighbour (unloaded, or outside what the server
     * sent) is not a seam — drawing one there would put a wall around
     * the edge of the streamed area rather than around a region.
     */
    private static boolean differs(Long here, Long neighbour) {
        return neighbour != null && !neighbour.equals(here);
    }

    /** Vertical wall at the north edge of (chunkX, chunkZ) — from (x, z) to (x+16, z). */
    private static void drawSeamZ(
            double camX, double camY, double camZ, int chunkX, int chunkZ, double yLow, double yHigh, long regionId) {
        double x0 = chunkX * 16.0;
        double x1 = x0 + 16.0;
        double z = chunkZ * 16.0;
        drawWall(camX, camY, camZ, x0, x1, z, z, yLow, yHigh, regionId);
    }

    /** Vertical wall at the west edge of (chunkX, chunkZ) — from (x, z) to (x, z+16). */
    private static void drawSeamX(
            double camX, double camY, double camZ, int chunkX, int chunkZ, double yLow, double yHigh, long regionId) {
        double x = chunkX * 16.0;
        double z0 = chunkZ * 16.0;
        double z1 = z0 + 16.0;
        drawWall(camX, camY, camZ, x, x, z0, z1, yLow, yHigh, regionId);
    }

    /** The four edges of one vertical wall rectangle, in camera-relative coordinates. */
    private static void drawWall(
            double camX,
            double camY,
            double camZ,
            double x0,
            double x1,
            double z0,
            double z1,
            double yLow,
            double yHigh,
            long regionId) {
        int argb = argbFor(regionId);
        // The rectangle spans (x0,z0)→(x1,z1); a seam keeps one axis fixed
        // (z0==z1 for a north wall, x0==x1 for a west wall).
        Gizmos.line(new Vec3(x0 - camX, yLow - camY, z0 - camZ), new Vec3(x1 - camX, yLow - camY, z1 - camZ), argb);
        Gizmos.line(new Vec3(x0 - camX, yHigh - camY, z0 - camZ), new Vec3(x1 - camX, yHigh - camY, z1 - camZ), argb);
        Gizmos.line(new Vec3(x0 - camX, yLow - camY, z0 - camZ), new Vec3(x0 - camX, yHigh - camY, z0 - camZ), argb);
        Gizmos.line(new Vec3(x1 - camX, yLow - camY, z1 - camZ), new Vec3(x1 - camX, yHigh - camY, z1 - camZ), argb);
    }

    /** Stable per-region hue — a region keeps its colour for as long as it exists. */
    static float[] colorFor(long regionId) {
        int hash = Long.hashCode(regionId * 0x9E3779B97F4A7C15L);
        float hue = (hash & 0xFFFFFF) / (float) 0xFFFFFF;
        int rgb = Color.HSBtoRGB(hue, 0.65F, 1.0F);
        return new float[] {((rgb >> 16) & 0xFF) / 255F, ((rgb >> 8) & 0xFF) / 255F, (rgb & 0xFF) / 255F};
    }

    /** {@link #colorFor(long)} as a packed ARGB gizmo colour. */
    static int argbFor(long regionId) {
        float[] rgb = colorFor(regionId);
        return ARGB.colorFromFloat(LINE_ALPHA, rgb[0], rgb[1], rgb[2]);
    }
}
