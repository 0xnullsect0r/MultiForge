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

import static org.assertj.core.api.Assertions.assertThat;

import java.util.concurrent.atomic.AtomicInteger;
import net.multiforge.api.event.DispatchDomain;
import net.multiforge.api.event.DispatchDomainKind;
import net.multiforge.api.event.EventConsumer;
import net.multiforge.runtime.diagnostics.ProbeRegistry;
import net.multiforge.runtime.diagnostics.ViolationLogger;
import net.multiforge.runtime.ownership.OwnerToken;
import net.neoforged.bus.api.BusBuilder;
import net.neoforged.bus.api.Event;
import net.neoforged.bus.api.SubscribeEvent;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

class DispatchingEventBusTest {

    @BeforeEach
    void resetSharedState() {
        AnnotationScanner.resetForTesting();
        ProbeRegistry.resetForTesting();
        ViolationLogger.resetForTesting();
        StaticListener.CALLS.set(0);
    }

    @Test
    void registerScansInstanceSubscribeEventMethodsAndInvokesThem() {
        RecordingDispatchExecutor executor = new RecordingDispatchExecutor();
        DispatchingEventBus bus = new DispatchingEventBus(BusBuilder.builder().build(), executor);
        InstanceListener listener = new InstanceListener();

        bus.register(listener);
        bus.post(new TestEvent());

        assertThat(listener.calls.get()).isEqualTo(1);
    }

    @Test
    void registerScansStaticEventBusSubscriberClassMethods() {
        RecordingDispatchExecutor executor = new RecordingDispatchExecutor();
        DispatchingEventBus bus = new DispatchingEventBus(BusBuilder.builder().build(), executor);

        bus.register(StaticListener.class);
        bus.post(new TestEvent());

        assertThat(StaticListener.CALLS.get()).isEqualTo(1);
    }

    @Test
    void registeringTheSameObjectTwiceFiresItsListenersOnce() {
        // NeoForge's bus ignores a repeat register (a mod with @EventBusSubscriber that
        // also registers the class itself); ours registered every listener again.
        DispatchingEventBus bus =
                new DispatchingEventBus(BusBuilder.builder().build(), new RecordingDispatchExecutor());
        InstanceListener listener = new InstanceListener();
        bus.register(listener);
        bus.register(listener);
        bus.register(StaticListener.class);
        bus.register(StaticListener.class);
        bus.post(new TestEvent());
        assertThat(listener.calls.get()).isEqualTo(1);
        assertThat(StaticListener.CALLS.get()).isEqualTo(1);
    }

    @Test
    void registerAgainAfterUnregisterWorks() {
        DispatchingEventBus bus =
                new DispatchingEventBus(BusBuilder.builder().build(), new RecordingDispatchExecutor());
        InstanceListener listener = new InstanceListener();
        bus.register(listener);
        bus.unregister(listener);
        bus.post(new TestEvent());
        assertThat(listener.calls.get()).isZero();
        bus.register(listener);
        bus.post(new TestEvent());
        assertThat(listener.calls.get()).isEqualTo(1);
    }

    @Test
    void unregisterRemovesListenersInheritedFromASuperclass() {
        DispatchingEventBus bus =
                new DispatchingEventBus(BusBuilder.builder().build(), new RecordingDispatchExecutor());
        SubListener sub = new SubListener();
        bus.register(sub);
        bus.unregister(sub);
        bus.post(new TestEvent());
        assertThat(sub.calls.get()).isZero();
    }

    @Test
    void disabledBusIsAPlainPassThrough() {
        String prior = System.getProperty(DispatchingEventBus.DISABLE_PROPERTY);
        try {
            System.setProperty(DispatchingEventBus.DISABLE_PROPERTY, "off");
            RecordingDispatchExecutor executor = new RecordingDispatchExecutor();
            DispatchingEventBus bus =
                    new DispatchingEventBus(BusBuilder.builder().build(), executor);
            InstanceListener listener = new InstanceListener();
            bus.register(listener);
            AtomicInteger consumer = new AtomicInteger();
            bus.addListener(TestEvent.class, e -> consumer.incrementAndGet());
            // Posted from a region, a routing bus would hand the unmapped event to the serial lane.
            OwnerToken.runAs(OwnerToken.forRegion(1L), () -> bus.post(new TestEvent()));
            assertThat(listener.calls.get()).isEqualTo(1);
            assertThat(consumer.get()).isEqualTo(1);
            assertThat(executor.serial.get()).isZero();
        } finally {
            if (prior == null) System.clearProperty(DispatchingEventBus.DISABLE_PROPERTY);
            else System.setProperty(DispatchingEventBus.DISABLE_PROPERTY, prior);
        }
    }

    @Test
    void registerHonorsDispatchDomainAnnotations() {
        RecordingDispatchExecutor executor = new RecordingDispatchExecutor();
        DispatchingEventBus bus = new DispatchingEventBus(BusBuilder.builder().build(), executor);
        RegionRoutedListener region = new RegionRoutedListener();
        GlobalRoutedListener global = new GlobalRoutedListener();
        bus.register(region);
        bus.register(global);

        OwnerToken.runAs(OwnerToken.forRegion(1L), () -> bus.post(new TestEvent()));

        assertThat(region.calls.get()).isEqualTo(1);
        assertThat(global.calls.get()).isEqualTo(1);
        assertThat(executor.serial.get()).isEqualTo(1); // only the GLOBAL listener used the lane
    }

    @Test
    void unannotatedListenerOfAnUnmappedEventRunsOnTheSerialLane() {
        RecordingDispatchExecutor executor = new RecordingDispatchExecutor();
        DispatchingEventBus bus = new DispatchingEventBus(BusBuilder.builder().build(), executor);
        InstanceListener listener = new InstanceListener();
        bus.register(listener);

        OwnerToken.runAs(OwnerToken.forRegion(1L), () -> bus.post(new TestEvent()));

        assertThat(listener.calls.get()).isEqualTo(1);
        assertThat(executor.serial.get()).isEqualTo(1);
        assertThat(ProbeRegistry.get("event.dispatch.serial")).isEqualTo(1);
    }

    @Test
    void lambdaListenersAreRoutedWithTheirResolvedEventType() {
        RecordingDispatchExecutor executor = new RecordingDispatchExecutor();
        DispatchingEventBus bus = new DispatchingEventBus(BusBuilder.builder().build(), executor);
        AtomicInteger calls = new AtomicInteger();
        java.util.function.Consumer<TestEvent> listener = (TestEvent event) -> calls.incrementAndGet();

        bus.addListener(listener);
        assertThat(DispatchingEventBus.eventTypeOf(listener)).isEqualTo(TestEvent.class);
        OwnerToken.runAs(OwnerToken.forRegion(1L), () -> bus.post(new TestEvent()));
        bus.post(new OtherEvent()); // a different event type does not reach it

        assertThat(calls.get()).isEqualTo(1);
        assertThat(executor.serial.get()).isEqualTo(1);
    }

    @Test
    void strictSafeModsRunUnannotatedListenersInline() {
        RecordingDispatchExecutor executor = new RecordingDispatchExecutor();
        DispatchingEventBus bus = new DispatchingEventBus(BusBuilder.builder().build(), executor);
        InstanceListener listener = new InstanceListener();
        bus.register(listener);
        ModClassifier.bind(c -> c == InstanceListener.class ? ModSafety.STRICT_SAFE : ModSafety.HYBRID_SAFE);
        try {
            OwnerToken.runAs(OwnerToken.forRegion(1L), () -> bus.post(new TestEvent()));
        } finally {
            ModClassifier.reset();
        }
        assertThat(listener.calls.get()).isEqualTo(1);
        assertThat(executor.serial.get()).isZero();
    }

    @Test
    void unregisterRemovesWrappedListeners() {
        DispatchingEventBus bus =
                new DispatchingEventBus(BusBuilder.builder().build(), new RecordingDispatchExecutor());
        InstanceListener listener = new InstanceListener();
        AtomicInteger lambdaCalls = new AtomicInteger();
        java.util.function.Consumer<TestEvent> lambda = event -> lambdaCalls.incrementAndGet();
        bus.register(listener);
        bus.addListener(TestEvent.class, lambda);

        bus.unregister(listener);
        bus.unregister(lambda);
        bus.post(new TestEvent());

        assertThat(listener.calls.get()).isZero();
        assertThat(lambdaCalls.get()).isZero();
    }

    @Test
    void isEnabledReflectsTheEventDispatchSystemProperty() {
        String prior = System.getProperty(DispatchingEventBus.DISABLE_PROPERTY);
        try {
            System.clearProperty(DispatchingEventBus.DISABLE_PROPERTY);
            DispatchingEventBus enabledBus =
                    new DispatchingEventBus(BusBuilder.builder().build(), new RecordingDispatchExecutor());
            assertThat(enabledBus.isEnabled()).isTrue();

            System.setProperty(DispatchingEventBus.DISABLE_PROPERTY, "off");
            DispatchingEventBus disabledBus =
                    new DispatchingEventBus(BusBuilder.builder().build(), new RecordingDispatchExecutor());
            assertThat(disabledBus.isEnabled()).isFalse();
        } finally {
            if (prior == null) {
                System.clearProperty(DispatchingEventBus.DISABLE_PROPERTY);
            } else {
                System.setProperty(DispatchingEventBus.DISABLE_PROPERTY, prior);
            }
        }
    }

    @Test
    void anEventWithSeveralSerialListenersIsHandedToTheLaneOnce() {
        RecordingDispatchExecutor executor = new RecordingDispatchExecutor();
        DispatchingEventBus bus = new DispatchingEventBus(BusBuilder.builder().build(), executor);
        InstanceListener first = new InstanceListener();
        InstanceListener second = new InstanceListener();
        GlobalRoutedListener third = new GlobalRoutedListener();
        RegionRoutedListener region = new RegionRoutedListener();
        bus.register(first);
        bus.register(second);
        bus.register(third);
        bus.register(region);

        OwnerToken.runAs(OwnerToken.forRegion(1L), () -> bus.post(new TestEvent()));

        assertThat(first.calls.get() + second.calls.get() + third.calls.get() + region.calls.get())
                .isEqualTo(4);
        assertThat(executor.serial.get()).isEqualTo(1); // one hand-off for the whole post
        assertThat(ProbeRegistry.get("event.dispatch.serial-post")).isEqualTo(1);
        assertThat(ProbeRegistry.get("event.dispatch.serial")).isEqualTo(3);
        assertThat(ProbeRegistry.get("event.dispatch.serial.event." + TestEvent.class.getName()))
                .isEqualTo(3);
    }

    @Test
    void anEventWithOnlyRegionListenersStaysOnTheWorker() {
        RecordingDispatchExecutor executor = new RecordingDispatchExecutor();
        DispatchingEventBus bus = new DispatchingEventBus(BusBuilder.builder().build(), executor);
        RegionRoutedListener region = new RegionRoutedListener();
        InstanceListener other = new InstanceListener(); // serial, but for TestEvent only
        bus.register(region);

        OwnerToken.runAs(OwnerToken.forRegion(1L), () -> bus.post(new TestEvent()));
        assertThat(executor.serial.get()).isZero();

        // A serial listener registered later is picked up: the cache is dropped.
        bus.register(other);
        OwnerToken.runAs(OwnerToken.forRegion(1L), () -> bus.post(new TestEvent()));
        assertThat(executor.serial.get()).isEqualTo(1);

        bus.unregister(other);
        OwnerToken.runAs(OwnerToken.forRegion(1L), () -> bus.post(new TestEvent()));
        assertThat(executor.serial.get()).isEqualTo(1);
        assertThat(region.calls.get()).isEqualTo(3);
    }

    @Test
    void anEventTypeDefaultRegisteredAfterTheListenerApplies() {
        RecordingDispatchExecutor executor = new RecordingDispatchExecutor();
        DispatchingEventBus bus = new DispatchingEventBus(BusBuilder.builder().build(), executor);
        InstanceListener listener = new InstanceListener();
        bus.register(listener); // unmapped event: serial
        try {
            EventTypeDomainMap.register(OtherEvent.class.getName(), DispatchDomainKind.REGION);
            EventTypeDomainMap.register(TestEvent.class.getName(), DispatchDomainKind.REGION);

            OwnerToken.runAs(OwnerToken.forRegion(1L), () -> bus.post(new TestEvent()));

            assertThat(listener.calls.get()).isEqualTo(1);
            assertThat(executor.serial.get()).isZero();
        } finally {
            EventTypeDomainMap.resetForTesting();
        }
    }

    @Test
    void postsOffARegionWorkerAreNotBatched() {
        RecordingDispatchExecutor executor = new RecordingDispatchExecutor();
        DispatchingEventBus bus = new DispatchingEventBus(BusBuilder.builder().build(), executor);
        InstanceListener listener = new InstanceListener();
        bus.register(listener);

        bus.post(new TestEvent());

        assertThat(listener.calls.get()).isEqualTo(1);
        assertThat(executor.serial.get()).isZero();
        assertThat(ProbeRegistry.get("event.dispatch.serial-post")).isZero();
    }

    @Test
    void anAuditedListenerRunsOnTheWorkerAndAnUnauditedOneKeepsTheLane() {
        RecordingDispatchExecutor executor = new RecordingDispatchExecutor();
        DispatchingEventBus bus = new DispatchingEventBus(BusBuilder.builder().build(), executor);
        try {
            EventTypeDomainMap.registerAudited(
                    TestEvent.class.getName(), DispatchDomainKind.REGION, InstanceListener.class.getName());
            InstanceListener audited = new InstanceListener();
            bus.register(audited);

            OwnerToken.runAs(OwnerToken.forRegion(1L), () -> bus.post(new TestEvent()));
            assertThat(audited.calls.get()).isEqualTo(1);
            assertThat(executor.serial.get()).isZero();

            bus.register(StaticListener.class); // not audited: the whole post goes to the lane
            OwnerToken.runAs(OwnerToken.forRegion(1L), () -> bus.post(new TestEvent()));
            assertThat(executor.serial.get()).isEqualTo(1);
            assertThat(StaticListener.CALLS.get()).isEqualTo(1);
        } finally {
            EventTypeDomainMap.resetForTesting();
        }
    }

    @Test
    void aListenerThatAsksForTheThreadOrAnAuditedOneThatWritesStaticsStaysOnTheLane() {
        RecordingDispatchExecutor executor = new RecordingDispatchExecutor();
        DispatchingEventBus bus = new DispatchingEventBus(BusBuilder.builder().build(), executor);
        try {
            EventTypeDomainMap.registerAudited(
                    TestEvent.class.getName(), DispatchDomainKind.REGION, InstanceListener.class.getName());
            ListenerAffinity.bind((host, type, method) -> host == InstanceListener.class
                    ? new ListenerAffinity.Scan(true, false, true)
                    : ListenerAffinity.Scan.CLEAN);
            bus.register(new InstanceListener());
            OwnerToken.runAs(OwnerToken.forRegion(1L), () -> bus.post(new TestEvent()));
            assertThat(executor.serial.get()).isEqualTo(1);

            // An unaudited event default of REGION ignores static writes, but not thread checks.
            EventTypeDomainMap.register(OtherEvent.class.getName(), DispatchDomainKind.REGION);
            OtherListener other = new OtherListener();
            bus.register(other);
            OwnerToken.runAs(OwnerToken.forRegion(1L), () -> bus.post(new OtherEvent()));
            assertThat(executor.serial.get()).isEqualTo(1);
            ListenerAffinity.bind((host, type, method) -> host == OtherListener.class
                    ? new ListenerAffinity.Scan(true, true, false)
                    : ListenerAffinity.Scan.CLEAN);
            OwnerToken.runAs(OwnerToken.forRegion(1L), () -> bus.post(new OtherEvent()));
            assertThat(executor.serial.get()).isEqualTo(2);
            assertThat(other.calls.get()).isEqualTo(2);
            assertThat(ProbeRegistry.get("event.affinity.pinned")).isPositive();
        } finally {
            ListenerAffinity.resetForTesting();
            EventTypeDomainMap.resetForTesting();
        }
    }

    @Test
    void aDeferredEventIsLeftForTheServerThreadWithoutWaiting() {
        RecordingDispatchExecutor executor = new RecordingDispatchExecutor();
        DispatchingEventBus bus = new DispatchingEventBus(BusBuilder.builder().build(), executor);
        SerialLane.bind(new Thread(() -> {}, "test-lane"));
        try {
            EventTypeDomainMap.registerDeferred(TestEvent.class.getName());
            InstanceListener listener = new InstanceListener(); // serial by default
            bus.register(listener);

            OwnerToken.runAs(OwnerToken.forRegion(3L), () -> bus.post(new TestEvent()));
            assertThat(listener.calls.get()).isZero();
            assertThat(executor.serial.get()).isZero();
            assertThat(ProbeRegistry.get("event.dispatch.deferred")).isEqualTo(1);

            SerialLane.drainDeferred();
            assertThat(listener.calls.get()).isEqualTo(1);

            // Off a region worker it is posted where it is.
            bus.post(new TestEvent());
            assertThat(listener.calls.get()).isEqualTo(2);

            // The guard drops an event with nothing left to act on.
            DispatchingEventBus.bindDeferredGuard(e -> false);
            OwnerToken.runAs(OwnerToken.forRegion(3L), () -> bus.post(new TestEvent()));
            SerialLane.drainDeferred();
            assertThat(listener.calls.get()).isEqualTo(2);
            assertThat(ProbeRegistry.get("event.dispatch.deferred.dropped")).isEqualTo(1);
        } finally {
            DispatchingEventBus.bindDeferredGuard(e -> true);
            SerialLane.unbind();
            EventTypeDomainMap.resetForTesting();
        }
    }

    @Test
    void aDeferredEventWithNoListenerIsNotQueued() {
        RecordingDispatchExecutor executor = new RecordingDispatchExecutor();
        DispatchingEventBus bus = new DispatchingEventBus(BusBuilder.builder().build(), executor);
        SerialLane.bind(new Thread(() -> {}, "test-lane"));
        try {
            EventTypeDomainMap.registerDeferred(TestEvent.class.getName());
            long before = ProbeRegistry.get("event.dispatch.deferred");
            // Nobody listens: posted in place, nothing left for the server thread.
            OwnerToken.runAs(OwnerToken.forRegion(3L), () -> bus.post(new TestEvent()));
            assertThat(ProbeRegistry.get("event.dispatch.deferred")).isEqualTo(before);

            // A listener arrives: the next post is deferred again.
            InstanceListener listener = new InstanceListener();
            bus.register(listener);
            OwnerToken.runAs(OwnerToken.forRegion(3L), () -> bus.post(new TestEvent()));
            assertThat(listener.calls.get()).isZero();
            assertThat(ProbeRegistry.get("event.dispatch.deferred")).isEqualTo(before + 1);
            SerialLane.drainDeferred();
            assertThat(listener.calls.get()).isEqualTo(1);
        } finally {
            SerialLane.unbind();
            EventTypeDomainMap.resetForTesting();
        }
    }

    @Test
    void aDeferredModsListenerIsLeftForTheServerThreadWithoutWaiting() {
        RecordingDispatchExecutor executor = new RecordingDispatchExecutor();
        DispatchingEventBus bus = new DispatchingEventBus(BusBuilder.builder().build(), executor);
        SerialLane.bind(new Thread(() -> {}, "test-lane"));
        ModClassifier.bind(c -> ModSafety.DEFERRED);
        try {
            InstanceListener listener = new InstanceListener(); // serial by default
            bus.register(listener);

            // On a region worker: left for the server thread, and no hand-off to the lane.
            OwnerToken.runAs(OwnerToken.forRegion(3L), () -> bus.post(new TestEvent()));
            assertThat(listener.calls.get()).isZero();
            assertThat(executor.serial.get()).isZero();
            assertThat(ProbeRegistry.get("event.dispatch.deferred-listener")).isEqualTo(1);
            SerialLane.drainDeferred();
            assertThat(listener.calls.get()).isEqualTo(1);

            // Off a region worker it runs where it is, as a legacy listener would.
            bus.post(new TestEvent());
            assertThat(listener.calls.get()).isEqualTo(2);
            assertThat(ProbeRegistry.get("event.dispatch.deferred-listener")).isEqualTo(1);
        } finally {
            ModClassifier.reset();
            SerialLane.unbind();
        }
    }

    @Test
    void aDeferredModsListenerDoesNotHoldBackTheOthers() {
        RecordingDispatchExecutor executor = new RecordingDispatchExecutor();
        DispatchingEventBus bus = new DispatchingEventBus(BusBuilder.builder().build(), executor);
        SerialLane.bind(new Thread(() -> {}, "test-lane"));
        try {
            InstanceListener deferred = new InstanceListener();
            RegionRoutedListener region = new RegionRoutedListener();
            ModClassifier.bind(c -> c == InstanceListener.class ? ModSafety.DEFERRED : ModSafety.HYBRID_SAFE);
            bus.register(deferred);
            bus.register(region);

            OwnerToken.runAs(OwnerToken.forRegion(3L), () -> bus.post(new TestEvent()));
            assertThat(region.calls.get()).isEqualTo(1); // ran on the worker, in the post
            assertThat(deferred.calls.get()).isZero();
            assertThat(executor.serial.get()).isZero();
            SerialLane.drainDeferred();
            assertThat(deferred.calls.get()).isEqualTo(1);
        } finally {
            ModClassifier.reset();
            SerialLane.unbind();
        }
    }

    @Test
    void aCancellableEventIsNeverDeferred() {
        RecordingDispatchExecutor executor = new RecordingDispatchExecutor();
        DispatchingEventBus bus = new DispatchingEventBus(BusBuilder.builder().build(), executor);
        SerialLane.bind(new Thread(() -> {}, "test-lane"));
        try {
            EventTypeDomainMap.registerDeferred(CancellableEvent.class.getName());
            java.util.concurrent.atomic.AtomicInteger calls = new java.util.concurrent.atomic.AtomicInteger();
            bus.addListener(CancellableEvent.class, e -> {
                calls.incrementAndGet();
                e.setCanceled(true);
            });

            CancellableEvent event = new CancellableEvent();
            OwnerToken.runAs(OwnerToken.forRegion(3L), () -> bus.post(event));
            assertThat(calls.get()).isEqualTo(1);
            assertThat(event.isCanceled()).isTrue();
            assertThat(ProbeRegistry.get("event.dispatch.deferred")).isZero();
        } finally {
            SerialLane.unbind();
            EventTypeDomainMap.resetForTesting();
        }
    }

    private static final class CancellableEvent extends Event implements net.neoforged.bus.api.ICancellableEvent {}

    private static final class OtherListener {
        final java.util.concurrent.atomic.AtomicInteger calls = new java.util.concurrent.atomic.AtomicInteger();

        @net.neoforged.bus.api.SubscribeEvent
        void onEvent(OtherEvent event) {
            calls.incrementAndGet();
        }
    }

    @Test
    void aMethodRefListenerHonorsItsMethodDispatchDomainAnnotation() {
        RecordingDispatchExecutor executor = new RecordingDispatchExecutor();
        DispatchingEventBus bus = new DispatchingEventBus(BusBuilder.builder().build(), executor);
        MethodRefListener listener = new MethodRefListener();

        bus.addListener((EventConsumer<TestEvent>) listener::onRegionRouted);

        OwnerToken.runAs(OwnerToken.forRegion(1L), () -> bus.post(new TestEvent()));

        assertThat(listener.calls.get()).isEqualTo(1);
        assertThat(executor.serial.get()).isZero(); // REGION domain: stays on the worker, no lane hand-off
    }

    @Test
    void aMethodRefListenerHonorsItsClassDispatchDomainAnnotation() {
        RecordingDispatchExecutor executor = new RecordingDispatchExecutor();
        DispatchingEventBus bus = new DispatchingEventBus(BusBuilder.builder().build(), executor);
        ClassRoutedListener listener = new ClassRoutedListener();

        bus.addListener((EventConsumer<TestEvent>) listener::onEvent);

        OwnerToken.runAs(OwnerToken.forRegion(1L), () -> bus.post(new TestEvent()));

        assertThat(listener.calls.get()).isEqualTo(1);
        assertThat(executor.serial.get()).isZero();
    }

    @Test
    void anUnannotatedMethodRefListenerStillFallsBackToTheSerialLane() {
        RecordingDispatchExecutor executor = new RecordingDispatchExecutor();
        DispatchingEventBus bus = new DispatchingEventBus(BusBuilder.builder().build(), executor);
        MethodRefListener listener = new MethodRefListener();

        bus.addListener((EventConsumer<TestEvent>) listener::onUnannotated);

        OwnerToken.runAs(OwnerToken.forRegion(1L), () -> bus.post(new TestEvent()));

        assertThat(listener.calls.get()).isEqualTo(1);
        assertThat(executor.serial.get()).isEqualTo(1); // TestEvent is unmapped: the lane, as before
    }

    @Test
    void aMethodRefListenerOfAStrictSafeModRunsInlineLikeASubscribeEventOne() {
        RecordingDispatchExecutor executor = new RecordingDispatchExecutor();
        DispatchingEventBus bus = new DispatchingEventBus(BusBuilder.builder().build(), executor);
        MethodRefListener listener = new MethodRefListener();
        bus.addListener((EventConsumer<TestEvent>) listener::onUnannotated);
        ModClassifier.bind(c -> c == MethodRefListener.class ? ModSafety.STRICT_SAFE : ModSafety.HYBRID_SAFE);
        try {
            OwnerToken.runAs(OwnerToken.forRegion(1L), () -> bus.post(new TestEvent()));
        } finally {
            ModClassifier.reset();
        }
        assertThat(listener.calls.get()).isEqualTo(1);
        assertThat(executor.serial.get()).isZero(); // safety consults the declaring class, not the lambda class
    }

    private static final class TestEvent extends Event {}

    private static final class InstanceListener {
        final AtomicInteger calls = new AtomicInteger();

        @SubscribeEvent
        void onEvent(TestEvent event) {
            calls.incrementAndGet();
        }
    }

    private static final class RegionRoutedListener {
        final AtomicInteger calls = new AtomicInteger();

        @SubscribeEvent
        @DispatchDomain(DispatchDomainKind.REGION)
        void onEvent(TestEvent event) {
            calls.incrementAndGet();
        }
    }

    /** Listener whose methods are registered as {@code addListener(impl::method)} method references. */
    private static final class MethodRefListener {
        final AtomicInteger calls = new AtomicInteger();

        @SubscribeEvent
        @DispatchDomain(DispatchDomainKind.REGION)
        void onRegionRouted(TestEvent event) {
            calls.incrementAndGet();
        }

        void onUnannotated(TestEvent event) {
            calls.incrementAndGet();
        }
    }

    @DispatchDomain(DispatchDomainKind.REGION)
    private static final class ClassRoutedListener {
        final AtomicInteger calls = new AtomicInteger();

        void onEvent(TestEvent event) {
            calls.incrementAndGet();
        }
    }

    private static final class GlobalRoutedListener {
        final AtomicInteger calls = new AtomicInteger();

        @SubscribeEvent
        @DispatchDomain(DispatchDomainKind.GLOBAL)
        public void on(TestEvent event) {
            calls.incrementAndGet();
        }
    }

    private static final class OtherEvent extends Event {}

    private static final class StaticListener {
        static final AtomicInteger CALLS = new AtomicInteger();

        @SubscribeEvent
        static void onEvent(TestEvent event) {
            CALLS.incrementAndGet();
        }
    }

    private static final class RecordingDispatchExecutor implements DispatchExecutor {
        /** Hand-offs to the lane: like SerialLane, a job run from inside a job runs directly. */
        final AtomicInteger serial = new AtomicInteger();

        private int depth;

        @Override
        public void runSerial(Runnable task) {
            if (depth == 0) serial.incrementAndGet();
            depth++;
            try {
                task.run();
            } finally {
                depth--;
            }
        }

        @Override
        public void enqueueGlobal(Runnable task) {
            task.run();
        }

        @Override
        public void enqueueAsync(Runnable task) {
            task.run();
        }
    }

    public static class SuperListener {
        public final AtomicInteger calls = new AtomicInteger();

        @SubscribeEvent
        public void onTest(TestEvent event) {
            calls.incrementAndGet();
        }
    }

    public static class SubListener extends SuperListener {}
}
