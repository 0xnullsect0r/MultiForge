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

import java.util.Objects;
import java.util.function.Consumer;
import net.multiforge.api.event.DispatchDomainKind;
import net.multiforge.runtime.event.AnnotationScanner.MetadataEntry;

/**
 * Wraps a raw listener {@link Consumer} (the real bus's {@code
 * Consumer<T>} calling convention — see {@code
 * docs/design/m12-event-routing.md} §3.2) with a routing decision. Every
 * {@link #accept(Object)} call consults the cached {@link MetadataEntry}
 * and hands off to {@link DomainDispatcher#dispatch}, which decides
 * whether {@code delegate} runs inline or is deferred elsewhere.
 *
 * <p>Stateless beyond its three final fields — safe to invoke repeatedly
 * and concurrently (the real bus may call registered listeners from
 * different region-worker threads across different {@code post()} calls).
 * A throw from {@code delegate} during an inline dispatch propagates out
 * of {@link #accept(Object)} exactly as it would have from the unwrapped
 * consumer — this class adds no exception swallowing of its own; the real
 * bus's own per-listener exception handling (and, for deferred
 * invocations, {@code RegionizedTaskQueue.drain}'s catch-and-log) is what
 * isolates one listener's failure from the next.
 */
final class RoutingListenerWrapper<T> implements Consumer<T> {

    private final Consumer<T> delegate;
    private final MetadataEntry metadata;
    private final DomainDispatcher dispatcher;
    private final Class<?> listenerClass;
    /** The event type the listener was registered for, or null to keep {@code metadata}'s domain. */
    private final Class<?> eventType;
    /** The {@code @SubscribeEvent} method's name, or null for a consumer (see {@link ListenerAffinity}). */
    private final String methodName;

    /** The resolved domain and the {@link RoutingEpoch} it was resolved in. */
    private volatile Resolved resolved;

    /** @param deferred the listener's mod is {@link ModSafety#DEFERRED} and it carries no annotation */
    private record Resolved(int epoch, DispatchDomainKind domain, boolean deferred) {}

    RoutingListenerWrapper(Consumer<T> delegate, MetadataEntry metadata, DomainDispatcher dispatcher) {
        this(delegate, metadata, dispatcher, delegate.getClass());
    }

    /** @param listenerClass the class whose mod decides the {@link ModSafety} of an unannotated listener */
    RoutingListenerWrapper(
            Consumer<T> delegate, MetadataEntry metadata, DomainDispatcher dispatcher, Class<?> listenerClass) {
        this(delegate, metadata, dispatcher, listenerClass, null);
    }

    /**
     * @param eventType the event type the listener is registered for: an
     *     unannotated listener takes its default domain from {@link
     *     EventTypeDomainMap} again whenever the map changes (an operator
     *     override read at server start applies to listeners registered at
     *     mod construction)
     */
    RoutingListenerWrapper(
            Consumer<T> delegate,
            MetadataEntry metadata,
            DomainDispatcher dispatcher,
            Class<?> listenerClass,
            Class<?> eventType) {
        this(delegate, metadata, dispatcher, listenerClass, eventType, null);
    }

    RoutingListenerWrapper(
            Consumer<T> delegate,
            MetadataEntry metadata,
            DomainDispatcher dispatcher,
            Class<?> listenerClass,
            Class<?> eventType,
            String methodName) {
        this.methodName = methodName;
        this.delegate = Objects.requireNonNull(delegate, "delegate");
        this.metadata = Objects.requireNonNull(metadata, "metadata");
        this.dispatcher = Objects.requireNonNull(dispatcher, "dispatcher");
        this.listenerClass = Objects.requireNonNull(listenerClass, "listenerClass");
        this.eventType = eventType;
    }

    @Override
    public void accept(T event) {
        Resolved r = current();
        // A deferred listener posted on a region worker runs after the level's regions,
        // without the worker waiting (SerialLane#defer refuses off a region worker).
        if (r.deferred() && SerialLane.defer(() -> delegate.accept(event))) {
            net.multiforge.runtime.diagnostics.ProbeRegistry.bump("event.dispatch.deferred-listener");
            return;
        }
        dispatcher.dispatch(event, r.domain(), metadata.ordering(), () -> delegate.accept(event), listenerClass);
    }

    /** The domain this listener dispatches to now. */
    DispatchDomainKind domain() {
        return current().domain();
    }

    private Resolved current() {
        int epoch = RoutingEpoch.current();
        Resolved r = resolved;
        if (r == null || r.epoch() != epoch) {
            r = new Resolved(
                    epoch,
                    resolve(),
                    !metadata.explicit() && ModClassifier.safetyOf(listenerClass) == ModSafety.DEFERRED);
            resolved = r;
        }
        return r;
    }

    /**
     * Whether a region worker posting this listener's event must wait for the serial lane.
     * A deferred listener never makes it wait: it is left for the server thread.
     */
    boolean routesSerial() {
        Resolved r = current();
        return !r.deferred() && DomainDispatcher.isSerial(r.domain(), metadata.ordering());
    }

    Class<?> eventType() {
        return eventType;
    }

    private DispatchDomainKind resolve() {
        if (metadata.explicit()) return metadata.domain();
        if (eventType == null) return metadata.effectiveDomain(ModClassifier.safetyOf(listenerClass));
        EventTypeDomainMap.Resolution resolution = EventTypeDomainMap.lookup(eventType, listenerClass);
        MetadataEntry base = new MetadataEntry(
                resolution.kind().orElse(DispatchDomainKind.LEGACY_SERIAL), metadata.ordering(), false);
        ModSafety safety = ModClassifier.safetyOf(listenerClass);
        DispatchDomainKind domain = base.effectiveDomain(safety);
        // A listener that would leave the lane but depends on the server thread stays
        // on it, unless its mod declared itself strict-safe.
        if (safety != ModSafety.STRICT_SAFE
                && !DomainDispatcher.isSerial(domain, metadata.ordering())
                && ListenerAffinity.pinned(listenerClass, eventType, methodName, resolution.audited())) {
            return DispatchDomainKind.LEGACY_SERIAL;
        }
        return domain;
    }
}
