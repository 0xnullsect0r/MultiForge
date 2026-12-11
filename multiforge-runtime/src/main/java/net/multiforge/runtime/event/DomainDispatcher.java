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
package net.multiforge.runtime.event;

import java.util.ConcurrentModificationException;
import java.util.Objects;
import net.multiforge.api.event.DispatchDomainKind;
import net.multiforge.api.event.OrderingContract;
import net.multiforge.runtime.diagnostics.ProbeRegistry;
import net.multiforge.runtime.diagnostics.ViolationLogger;
import net.multiforge.runtime.ownership.Domain;
import net.multiforge.runtime.ownership.OwnerToken;
import org.jetbrains.annotations.ApiStatus;

/**
 * Decides where one listener invocation runs, given the posting thread and
 * the listener's effective domain (see docs/events.md).
 *
 * <p>Posted from a <b>region worker</b>:
 * <ul>
 *   <li>{@code REGION}: inline on the worker.</li>
 *   <li>{@code GLOBAL}, {@code LEGACY_SERIAL}, or {@code @Ordering(GLOBAL_TOTAL)}:
 *       on the {@link SerialLane} (the server thread, one listener at a
 *       time, under the worker's owner token), while the worker waits — so a
 *       cancellation or result the listener sets is seen by the poster. The
 *       bus normally moves the whole post to the lane first ({@link
 *       #runPostOnSerialLane}), so this runs there directly.</li>
 *   <li>{@code ASYNC}: handed to the async pool; the poster does not wait,
 *       so such a listener cannot cancel the event or set its result.</li>
 * </ul>
 * Posted from any other thread (the server thread, world generation,
 * network, a mod's own thread): inline, as in NeoForge, except that an
 * {@code ASYNC} listener posted from a MultiForge async task goes to the
 * async pool and a {@code GLOBAL} one to the global region.
 *
 * <p>Outcomes are counted under {@code event.dispatch.*} probes.
 */
@ApiStatus.Internal
public final class DomainDispatcher {

    // Outcome counters, bound once: dispatch runs for every listener of every event.
    private static final ProbeRegistry.Counter PROBE_ASYNC = ProbeRegistry.counter("event.dispatch.async");
    private static final ProbeRegistry.Counter PROBE_SERIAL = ProbeRegistry.counter("event.dispatch.serial");
    private static final ProbeRegistry.Counter PROBE_GLOBAL = ProbeRegistry.counter("event.dispatch.global");
    private static final ProbeRegistry.Counter PROBE_SERIAL_POST = ProbeRegistry.counter("event.dispatch.serial-post");
    private static final ProbeRegistry.Counter PROBE_INLINE = ProbeRegistry.counter("event.dispatch.inline");
    private static final ProbeRegistry.Counter PROBE_CME_RECOVERED =
            ProbeRegistry.counter("event.listener-cme.recovered");
    private static final ProbeRegistry.Counter PROBE_CME_SKIPPED = ProbeRegistry.counter("event.listener-cme.skipped");
    private static final int CME_RETRIES = 2;

    private final DispatchExecutor executor;

    public DomainDispatcher(DispatchExecutor executor) {
        this.executor = Objects.requireNonNull(executor, "executor");
    }

    /** Route one listener invocation; {@code invocation} runs the listener. */
    public void dispatch(
            Object event, DispatchDomainKind listenerDomain, OrderingContract listenerOrdering, Runnable invocation) {
        dispatch(event, listenerDomain, listenerOrdering, invocation, null);
    }

    /**
     * Route one listener invocation; {@code listenerClass} (nullable) names the
     * listener's mod in the {@code event.dispatch.serial.mod.*} probes.
     */
    public void dispatch(
            Object event,
            DispatchDomainKind listenerDomain,
            OrderingContract listenerOrdering,
            Runnable invocation,
            Class<?> listenerClass) {
        Objects.requireNonNull(listenerDomain, "listenerDomain");
        Objects.requireNonNull(listenerOrdering, "listenerOrdering");
        Objects.requireNonNull(invocation, "invocation");

        OwnerToken token = OwnerToken.current();
        Domain caller = token.domain();
        boolean serial = isSerial(listenerDomain, listenerOrdering);
        switch (caller) {
            case REGION -> {
                if (listenerDomain == DispatchDomainKind.ASYNC && listenerOrdering != OrderingContract.GLOBAL_TOTAL) {
                    executor.enqueueAsync(invocation);
                    PROBE_ASYNC.increment();
                } else if (serial) {
                    executor.runSerial(invocation);
                    PROBE_SERIAL.increment();
                    SerialDispatchProbes.record(event, listenerClass, token.regionId());
                } else {
                    runInline(invocation, event, listenerClass);
                }
            }
            case ASYNC -> {
                if (listenerDomain == DispatchDomainKind.ASYNC) {
                    runInline(invocation, event, listenerClass);
                } else if (serial) {
                    // An async task cannot wait for the server thread, which only
                    // pumps during a tick barrier; run it at the next global tick.
                    executor.enqueueGlobal(invocation);
                    PROBE_GLOBAL.increment();
                } else {
                    runInline(invocation, event, listenerClass);
                }
            }
            default -> runInline(invocation, event, listenerClass);
        }
    }

    /**
     * Run a whole {@code post} on the serial lane: an event posted on a region
     * worker with at least one serial listener costs one hand-off to the server
     * thread, not one per listener. Every listener is still routed by {@link
     * #dispatch} on the lane — the worker's owner token travels with the job —
     * so a serial listener runs there directly, a region one inline and an
     * async one on the async pool, in the bus's listener order.
     */
    public void runPostOnSerialLane(Runnable post) {
        executor.runSerial(post);
        PROBE_SERIAL_POST.increment();
    }

    /** Whether a listener with this domain and ordering waits for the serial lane when posted on a region worker. */
    static boolean isSerial(DispatchDomainKind domain, OrderingContract ordering) {
        return ordering == OrderingContract.GLOBAL_TOTAL
                || domain == DispatchDomainKind.GLOBAL
                || domain == DispatchDomainKind.LEGACY_SERIAL;
    }

    /**
     * Run a listener on this thread. A {@link ConcurrentModificationException}
     * out of the listener means a mod's own collection changed under it on
     * another thread: a race MultiForge's parallel regions make far likelier
     * than Vanilla's single tick thread (MFFS's frequency grid read by a spawn
     * check during world generation while a region adds a projector, for
     * instance). The race is transient, so the listener is run again, up to
     * {@value #CME_RETRIES} more times; if it still fails, this post skips it
     * and a rate-limited violation names it, instead of the exception taking
     * the server down ("Exception generating new chunk"). The skipped listener
     * leaves the event as the earlier listeners left it.
     */
    private static void runInline(Runnable invocation, Object event, Class<?> listenerClass) {
        PROBE_INLINE.increment();
        for (int attempt = 0; ; attempt++) {
            try {
                invocation.run();
                if (attempt > 0) PROBE_CME_RECOVERED.increment();
                return;
            } catch (ConcurrentModificationException e) {
                if (attempt < CME_RETRIES) {
                    Thread.onSpinWait();
                    continue;
                }
                PROBE_CME_SKIPPED.increment();
                String listener = listenerClass == null ? "a listener" : listenerClass.getName();
                ViolationLogger.warn(
                        "event.listener-cme",
                        listener + " of "
                                + (event == null ? "an event" : event.getClass().getName())
                                + " kept failing with a ConcurrentModificationException on "
                                + Thread.currentThread().getName() + " (a mod collection shared between threads); "
                                + "skipped it for this post: " + e);
                return;
            }
        }
    }
}
