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
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.atomic.AtomicInteger;
import net.multiforge.runtime.ownership.OwnerToken;
import net.neoforged.bus.api.BusBuilder;
import net.neoforged.bus.api.Event;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.bus.api.SubscribeEvent;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

/**
 * FML's {@code @EventBusSubscriber} registers each listener by passing its
 * {@link Method} to {@link IEventBus#register} whenever a subscriber class
 * mixes mod-bus and game-bus listeners. Treating that as a listener object
 * scans {@code java.lang.reflect.Method} and silently drops the listener.
 */
class DispatchingEventBusMethodRegistrationTest {
    static final class Ping extends Event {
        final List<String> entries = new ArrayList<>();
    }

    static final AtomicInteger CALLS = new AtomicInteger();

    static final class Listeners {
        @SubscribeEvent
        static void onPing(Ping event) {
            CALLS.incrementAndGet();
            event.entries.add("pollen_sieve");
        }

        @SubscribeEvent
        void instanceListener(Ping event) {}

        static void notAListener(Ping event) {}
    }

    private IEventBus bus;
    private RecordingDispatchExecutor executor;

    @BeforeEach
    void setUp() {
        CALLS.set(0);
        executor = new RecordingDispatchExecutor();
        bus = new DispatchingEventBus(BusBuilder.builder().build(), executor);
    }

    private static Method method(String name) throws NoSuchMethodException {
        return Listeners.class.getDeclaredMethod(name, Ping.class);
    }

    @Test
    void aRegisteredStaticMethodReceivesEvents() throws Exception {
        bus.register(method("onPing"));
        Ping ping = bus.post(new Ping());
        assertThat(CALLS).hasValue(1);
        assertThat(ping.entries).containsExactly("pollen_sieve");
    }

    @Test
    void aRegisteredStaticMethodRunsSynchronouslyViaSerialLaneFromRegionWorker() throws Exception {
        bus.register(method("onPing"));
        Ping ping = new Ping();
        OwnerToken.runAs(OwnerToken.forRegion(1L), () -> bus.post(ping));
        assertThat(CALLS).hasValue(1);
        assertThat(ping.entries).containsExactly("pollen_sieve");
        assertThat(executor.serial).hasValue(1); // one lane hand-off, run to completion
    }

    @Test
    void anEqualMethodRegisteredTwiceFiresOnce() throws Exception {
        // getDeclaredMethod returns a new, equal Method object on every call.
        bus.register(method("onPing"));
        bus.register(method("onPing"));
        bus.post(new Ping());
        assertThat(CALLS).hasValue(1);
    }

    @Test
    void anEqualMethodUnregisters() throws Exception {
        bus.register(method("onPing"));
        bus.unregister(method("onPing"));
        bus.post(new Ping());
        assertThat(CALLS).hasValue(0);
    }

    @Test
    void aNonStaticMethodIsRejectedAsTheBusDoes() throws Exception {
        Method instance = method("instanceListener");
        assertThatThrownBy(() -> bus.register(instance)).isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void anUnannotatedMethodIsRejectedAsTheBusDoes() throws Exception {
        Method plain = method("notAListener");
        assertThatThrownBy(() -> bus.register(plain)).isInstanceOf(IllegalArgumentException.class);
    }

    /** Hand-offs to the lane: like SerialLane, a job run from inside a job runs directly. */
    private static final class RecordingDispatchExecutor implements DispatchExecutor {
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
}
