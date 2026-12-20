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

import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.TickingBlockEntity;
import org.jetbrains.annotations.ApiStatus;

/**
 * Adapts Vanilla's {@link TickingBlockEntity} — the element type of
 * {@code Level.blockEntityTickers}/{@code Level.pendingBlockEntityTickers}
 * — to MultiForge's MC-free {@link
 * net.multiforge.runtime.chunk.TickingBlockEntityRef}, the abstraction
 * {@link net.multiforge.runtime.region.BlockEntityTickRunner} and
 * {@link net.multiforge.runtime.chunk.HolderManagerRegionData} operate
 * over (docs/design/m13-b3-region-tick.md §5.3).
 *
 * <p>{@link #shouldTick()} reproduces the gates Vanilla applies to the
 * same ticker in {@code ServerLevel.tick}: block entities tick only when the
 * level ticks entities at all this tick ({@code ServerLevel.mfRegionRunsEntities}
 * — players present or the level recently occupied), the tick rate runs
 * normally ({@code /tick freeze} stops them), and the ticker's chunk is
 * block-ticking ({@code shouldTickBlocksAt}).
 *
 * <p>Instances are cheap, stateless wrappers — one per registered
 * ticker, created once at {@link BlockEntityTickerBridge#onTickerAdded}
 * time and held for the life of the ticker.
 */
@ApiStatus.Internal
public final class VanillaTickingBlockEntityAdapter implements net.multiforge.runtime.chunk.TickingBlockEntityRef {
    private final Level level;
    private final TickingBlockEntity delegate;
    private final net.multiforge.api.world.BlockPos pos;
    // Set until the first tick: NeoForge's onLoad may not have run yet (the block entity
    // was placed this tick, or its chunk loaded after this tick's server-thread pass).
    // Read and cleared only by the thread ticking this region.
    private boolean loadPending;
    // Set when a region worker deferred the first tick; onLoad then runs on the server thread.
    private boolean loadDeferred;
    // Whether this block entity ticks on the server thread (SerialBlockEntities): 0 not yet
    // known, 1 yes, 2 no. Written by the thread ticking this region or by the server thread
    // after the regions finish, never both at once.
    private byte serial;

    public VanillaTickingBlockEntityAdapter(Level level, TickingBlockEntity delegate) {
        this(level, delegate, false);
    }

    /**
     * @param loadPending the block entity may still be waiting for {@code onLoad}, which
     *                    must run right before its first tick (see {@link #tick})
     */
    public VanillaTickingBlockEntityAdapter(Level level, TickingBlockEntity delegate, boolean loadPending) {
        this.level = level;
        this.delegate = delegate;
        this.loadPending = loadPending;
        net.minecraft.core.BlockPos p = delegate.getPos();
        this.pos = new net.multiforge.api.world.BlockPos(p.getX(), p.getY(), p.getZ());
    }

    @Override
    public boolean shouldTick() {
        net.minecraft.core.BlockPos blockPos = delegate.getPos();
        return blockPos != null
                && (!(level instanceof net.minecraft.server.level.ServerLevel serverLevel) || serverLevel.mfRegionRunsEntities)
                && level.tickRateManager().runsNormally()
                && level.shouldTickBlocksAt(blockPos);
    }

    @Override
    public void tick() {
        boolean onWorker = Thread.currentThread() instanceof net.multiforge.runtime.region.RegionWorkerThread;
        if (loadPending) {
            loadPending = false;
            if (onWorker && !delegate.getType().startsWith("minecraft:")) {
                // A mod's one-time setup often touches process-wide state: see
                // DeferredBlockEntityTicks. Vanilla's stay in order, for parity with stock.
                loadDeferred = true;
                DeferredBlockEntityTicks.defer(this);
                return;
            }
            // NeoForge: onLoad runs right before the first tick. A no-op when the
            // server thread's pass already ran it.
            level.mfLoadFreshBlockEntityAt(delegate.getPos());
        }
        if (onWorker && ticksOnServerThread()) {
            DeferredBlockEntityTicks.defer(this);
            return;
        }
        delegate.tick();
    }

    /** Region worker: whether this block entity's mod needs every tick on the server thread. */
    private boolean ticksOnServerThread() {
        if (serial == 0) {
            if (delegate.getType().startsWith("minecraft:")) {
                serial = 2;
            } else {
                net.minecraft.world.level.block.entity.BlockEntity blockEntity = level.getBlockEntity(delegate.getPos());
                // Not resolvable this tick: tick in place and ask again next tick.
                if (blockEntity == null || blockEntity.isRemoved()) return false;
                serial = SerialBlockEntities.ticksOnServerThread(blockEntity) ? (byte) 1 : (byte) 2;
            }
        }
        return serial == 1;
    }

    /** Server thread: a tick a region worker deferred (see {@link DeferredBlockEntityTicks}). */
    void runDeferredTick() {
        if (delegate.isRemoved()) return;
        if (loadDeferred) {
            loadDeferred = false;
            level.mfLoadFreshBlockEntityAt(delegate.getPos());
        }
        if (shouldTick()) delegate.tick();
    }

    @Override
    public boolean isRemoved() {
        return delegate.isRemoved();
    }

    @Override
    public net.multiforge.api.world.BlockPos pos() {
        return pos;
    }

    /**
     * The wrapped Vanilla ticker — used by {@link BlockEntityTickerBridge}
     * for identity-based bookkeeping (e.g. avoiding a double-wrap of the
     * same delegate across a backfill pass and a live {@code
     * addBlockEntityTicker} call racing it).
     */
    public TickingBlockEntity delegate() {
        return delegate;
    }
}
