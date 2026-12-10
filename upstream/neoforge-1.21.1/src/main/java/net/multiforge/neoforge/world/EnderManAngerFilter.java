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
package net.multiforge.neoforge.world;

import net.minecraft.world.entity.monster.EnderMan;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;
import net.multiforge.runtime.ownership.Domain;
import net.multiforge.runtime.ownership.OwnerToken;
import org.jetbrains.annotations.ApiStatus;

/**
 * Whether {@code EnderManAngerEvent} needs posting at all. NeoForge posts it from {@code
 * EnderMan.isLookingAtMe} before Vanilla's view-cone test, for every player near every
 * enderman on every check; when the player is outside the cone Vanilla returns false
 * whatever the listeners decide. On a region worker each such post is a hand-off to the
 * server thread whenever a listener runs there (ATM 10's BWG, Undergarden, Occultism and
 * Curios listeners do): 6.1M hand-offs in an hour-long 16-player soak, the largest share
 * of the serial lane's waits.
 *
 * <p>So a region worker skips the post when the player is outside the cone. The test is
 * Vanilla's own, minus the line-of-sight ray, which only narrows it further: a player it
 * rejects is one Vanilla rejects. Listeners then run only when the answer can matter; the
 * ones in ATM 10 have no effect otherwise (they cancel, or act only when the player looks
 * at the enderman). The server thread posts as NeoForge does.
 */
@ApiStatus.Internal
public final class EnderManAngerFilter {
    private EnderManAngerFilter() {}

    /** True when the anger event can be skipped: a region worker, and {@code player} outside Vanilla's view cone. */
    public static boolean skipPost(EnderMan enderMan, Player player) {
        if (OwnerToken.current().domain() != Domain.REGION) return false;
        return !inViewCone(enderMan, player);
    }

    /** {@code EnderMan.isLookingAtMe} without the mask check and the line-of-sight ray. */
    static boolean inViewCone(EnderMan enderMan, Player player) {
        Vec3 view = player.getViewVector(1.0F).normalize();
        Vec3 toEnderMan = new Vec3(
                enderMan.getX() - player.getX(), enderMan.getEyeY() - player.getEyeY(), enderMan.getZ() - player.getZ());
        double distance = toEnderMan.length();
        return view.dot(toEnderMan.normalize()) > 1.0 - 0.025 / distance;
    }
}
