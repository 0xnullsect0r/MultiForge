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

import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.renderer.debug.DebugRenderer;
import net.minecraft.gizmos.GizmoStyle;
import net.minecraft.gizmos.Gizmos;
import net.minecraft.gizmos.TextGizmo;
import net.minecraft.util.ARGB;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.multiforge.client.wire.DebugPayload;

/**
 * Renders each operator-created region pin as a labelled bounding
 * box in-world, from the level's bottom to its build limit: a pin owns
 * whole chunks, so the box spans them top to bottom rather than a band
 * that follows the player's height.
 *
 * <p>26.1: NeoForge's stage-based level render is gone; this is now a
 * {@link DebugRenderer.SimpleDebugRenderer} drawing a {@link
 * Gizmos#cuboid} wireframe plus a {@link Gizmos#billboardText} label,
 * in camera-relative coordinates like Vanilla's own debug gizmos. The
 * label rides the always-on-top layer, as Vanilla's block labels do.
 * Registered via {@code RegisterDebugRenderersEvent}; the emit hook
 * runs every frame, not only while F3 is open, so the v1.3.16 always-on
 * behaviour is kept.
 */
public final class PinRenderer implements DebugRenderer.SimpleDebugRenderer {

    private static final float LINE_ALPHA = 0.85F;
    private static final float BOX_RED = 1.0F;
    private static final float BOX_GREEN = 0.85F;
    private static final float BOX_BLUE = 0.2F;

    private static final float LABEL_HEIGHT_ABOVE_PLAYER = 3.0F;
    private static final int TEXT_COLOR = 0xFFFFFFFF;

    private final DebugHudState state;

    PinRenderer(DebugHudState state) {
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
        if (!state.overlaysEnabled() || !MultiForgeDebugConfig.PINS.get()) {
            return;
        }
        Minecraft mc = Minecraft.getInstance();
        ClientLevel level = mc.level;
        LocalPlayer player = mc.player;
        if (level == null || player == null) {
            return;
        }
        List<DebugPayload.PinBox> pins = state.pins();
        if (pins.isEmpty()) {
            return;
        }
        String currentWorld = level.dimension().identifier().toString();

        double playerY = player.getY();
        // getMaxY() is inclusive; +1 gives the exclusive top the box corner needs.
        double yLow = level.getMinY();
        double yHigh = level.getMaxY() + 1.0;

        for (DebugPayload.PinBox pin : pins) {
            if (!pin.worldId().equals(currentWorld)) {
                continue;
            }
            // Box: chunks (from) through (to) inclusive; (to+1) since chunk edges are exclusive.
            AABB box = new AABB(
                    pin.fromChunkX() * 16.0 - camX,
                    yLow - camY,
                    pin.fromChunkZ() * 16.0 - camZ,
                    (pin.toChunkX() + 1) * 16.0 - camX,
                    yHigh - camY,
                    (pin.toChunkZ() + 1) * 16.0 - camZ);
            Gizmos.cuboid(box, GizmoStyle.stroke(ARGB.colorFromFloat(LINE_ALPHA, BOX_RED, BOX_GREEN, BOX_BLUE)));

            // Billboard label above the box's NE-top corner so it's easy
            // to correlate the label with the pin's rectangle.
            Vec3 labelPos = new Vec3(
                    (pin.toChunkX() + 1) * 16.0 - camX,
                    playerY + LABEL_HEIGHT_ABOVE_PLAYER - camY,
                    pin.fromChunkZ() * 16.0 - camZ);
            Gizmos.billboardText(pin.id(), labelPos, TextGizmo.Style.forColor(TEXT_COLOR))
                    .setAlwaysOnTop();
        }
    }
}
