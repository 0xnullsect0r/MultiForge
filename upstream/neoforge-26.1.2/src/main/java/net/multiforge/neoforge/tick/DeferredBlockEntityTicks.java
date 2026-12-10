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
package net.multiforge.neoforge.tick;

import java.util.Queue;
import java.util.concurrent.ConcurrentLinkedQueue;
import org.jetbrains.annotations.ApiStatus;

/**
 * Block entity ticks moved off the region workers, run on the server thread once the
 * level's regions finish, in the same game tick. Two kinds land here:
 * <ul>
 * <li>a modded block entity's first tick. Mods do one-time setup there, often in a
 * process-wide registry (Mekanism joins its cable network on the first tick), and
 * regions loading cables at the same time would corrupt it;</li>
 * <li>every tick of a block entity whose mod keeps shared state it updates from each
 * tick ({@link SerialBlockEntities}): Mekanism's multiblocks add themselves to an
 * unsynchronised per-type queue, which concurrent regions corrupted until it grew
 * past the VM's array limit.</li>
 * </ul>
 * Vanilla block entities stay in their region's order. Levels tick one at a time, so
 * one queue serves them all.
 */
@ApiStatus.Internal
public final class DeferredBlockEntityTicks {
    private static final Queue<VanillaTickingBlockEntityAdapter> QUEUED = new ConcurrentLinkedQueue<>();

    private DeferredBlockEntityTicks() {}

    static void defer(VanillaTickingBlockEntityAdapter ticker) {
        QUEUED.add(ticker);
    }

    /**
     * Server thread, after the level's regions finished. A throw propagates to the
     * level tick's crash handling, as it would from Vanilla's inline ticker loop.
     */
    public static void runQueued() {
        VanillaTickingBlockEntityAdapter ticker;
        while ((ticker = QUEUED.poll()) != null) {
            ticker.runDeferredTick();
        }
    }

    /** Drops anything left by a server that stopped mid-tick. */
    static void clear() {
        QUEUED.clear();
    }
}
