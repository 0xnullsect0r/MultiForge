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

import java.lang.invoke.MethodHandle;
import java.lang.invoke.MethodHandles;
import java.lang.invoke.MethodType;
import java.lang.reflect.Method;
import java.lang.reflect.Modifier;
import java.util.Arrays;
import java.util.HashSet;
import java.util.Objects;
import java.util.Set;
import java.util.function.Consumer;
import net.multiforge.runtime.event.AnnotationScanner.MetadataEntry;
import net.multiforge.runtime.ownership.Domain;
import net.multiforge.runtime.ownership.OwnerToken;
import net.neoforged.bus.api.Event;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.bus.api.SubscribeEvent;
import org.jetbrains.annotations.ApiStatus;

/**
 * Wrapper around a real {@link IEventBus} that routes each listener's
 * invocation through {@link DomainDispatcher}, according to its {@code
 * @DispatchDomain}/{@code @Ordering} annotations, the event type's default
 * domain ({@link EventTypeDomainMap}) and the owning mod's {@link ModSafety}.
 * See docs/events.md.
 *
 * <p>{@link #register(Object)} performs its own {@code @SubscribeEvent} scan
 * (the concrete bus builds its listener consumers in a private method) and
 * installs a {@link RoutingListenerWrapper} per method. The {@code
 * addListener} overloads wrap the caller's consumer too; for the overloads
 * without an explicit event type the type is resolved from the consumer's
 * generic signature exactly as the bus itself does, and passed explicitly,
 * because the bus cannot resolve it from the wrapper. A registration map
 * lets {@link #unregister} remove the wrappers installed for an object.
 */
@ApiStatus.Internal
public class DispatchingEventBus implements IEventBus {

    /** {@code -Dmultiforge.event-dispatch=off} disables routing — see {@link #isEnabled()}. */
    public static final String DISABLE_PROPERTY = "multiforge.event-dispatch";

    /** {@code -Dmultiforge.event-dispatch.batch=off} hands serial listeners to the lane one by one again. */
    public static final String BATCH_PROPERTY = "multiforge.event-dispatch.batch";

    private final IEventBus inner;
    private final DomainDispatcher dispatcher;
    private final boolean enabled;
    private final boolean batchPosts;

    public DispatchingEventBus(IEventBus inner, DispatchExecutor executor) {
        this.inner = Objects.requireNonNull(inner, "inner");
        this.dispatcher = new DomainDispatcher(Objects.requireNonNull(executor, "executor"));
        this.enabled = !"off".equalsIgnoreCase(System.getProperty(DISABLE_PROPERTY));
        this.batchPosts = !"off".equalsIgnoreCase(System.getProperty(BATCH_PROPERTY));
    }

    /**
     * Whether routing is on: {@code false} when {@code
     * -Dmultiforge.event-dispatch=off} was set at construction. Off, this bus is
     * NeoForge's own: {@link #register}, every {@code addListener} and {@link
     * #post} go straight to the wrapped bus — no annotation scan, no wrapper, no
     * deferral, no serial lane — so the kill switch is a full rollback. See
     * {@code docs/design/m12-event-routing.md} §8.
     */
    public boolean isEnabled() {
        return enabled;
    }

    // ---------------------------------------------------------------
    // register(Object) — the @SubscribeEvent reflective-scan path.
    // ---------------------------------------------------------------

    @Override
    public void register(Object target) {
        Objects.requireNonNull(target, "target");
        if (!enabled) {
            inner.register(target);
            return;
        }
        // FML's @EventBusSubscriber registers one listener at a time, by its Method. The
        // bus accepts only a static @SubscribeEvent method here.
        if (target instanceof Method method) {
            SubscribeEvent annotation = method.getAnnotation(SubscribeEvent.class);
            if (!Modifier.isStatic(method.getModifiers())) {
                throw new IllegalArgumentException("Expected a static method: " + method);
            }
            if (annotation == null) {
                throw new IllegalArgumentException("Expected a @SubscribeEvent method: " + method);
            }
            Method canonical = canonicalMethods.computeIfAbsent(method, m -> m);
            synchronized (registrations) {
                if (!registeredTargets.add(canonical)) return;
            }
            registerSubscribeEventMethod(canonical, method, annotation, null);
            return;
        }
        // NeoForge's bus ignores a second register of the same object (a mod with
        // @EventBusSubscriber that also registers the class itself); so must this one,
        // or every listener of that object fires twice.
        synchronized (registrations) {
            if (!registeredTargets.add(target)) return;
        }
        boolean staticOnly = target instanceof Class<?>;
        Class<?> scanClass = staticOnly ? (Class<?>) target : target.getClass();
        Object receiver = staticOnly ? null : target;

        Set<String> seen = new HashSet<>();
        for (Class<?> cls = scanClass; cls != null && cls != Object.class; cls = cls.getSuperclass()) {
            for (Method method : cls.getDeclaredMethods()) {
                SubscribeEvent ann = method.getAnnotation(SubscribeEvent.class);
                if (ann == null || method.isSynthetic() || method.isBridge()) {
                    continue;
                }
                if (staticOnly && !Modifier.isStatic(method.getModifiers())) {
                    continue;
                }
                // De-dup by erased signature so an overridden method is registered
                // only once, from the most-derived class encountered first.
                if (!seen.add(method.getName() + Arrays.toString(method.getParameterTypes()))) {
                    continue;
                }
                registerSubscribeEventMethod(target, method, ann, receiver);
            }
        }
    }

    @SuppressWarnings("unchecked")
    private <T extends Event> void registerSubscribeEventMethod(
            Object target, Method method, SubscribeEvent ann, Object receiver) {
        if (method.getParameterCount() != 1) {
            throw new IllegalArgumentException(
                    "@SubscribeEvent method " + method + " must declare exactly one parameter");
        }
        Class<?> paramType = method.getParameterTypes()[0];
        if (!Event.class.isAssignableFrom(paramType)) {
            throw new IllegalArgumentException(
                    "@SubscribeEvent method " + method + " parameter must extend " + Event.class.getName());
        }
        Class<T> eventClass = (Class<T>) paramType.asSubclass(Event.class);
        method.setAccessible(true);

        MetadataEntry metadata = AnnotationScanner.scan(method);
        Consumer<T> raw = invoker(method, receiver);
        RoutingListenerWrapper<T> wrapped = new RoutingListenerWrapper<>(
                raw, metadata, dispatcher, method.getDeclaringClass(), eventClass, method.getName());
        inner.addListener(ann.priority(), ann.receiveCanceled(), eventClass, wrapped);
        // Tracked under the registered object, so unregister(target) also removes the
        // listeners it inherited from a superclass.
        track(target, wrapped);
    }

    /**
     * A consumer calling {@code method} through a {@link MethodHandle} bound to
     * {@code receiver} (for an instance method) and adapted to {@code (Object)void},
     * resolved once here rather than looked up reflectively on every event.
     */
    private static <T> Consumer<T> invoker(Method method, Object receiver) {
        MethodHandle handle;
        try {
            handle = MethodHandles.lookup().unreflect(method);
        } catch (IllegalAccessException e) {
            throw new IllegalStateException("Cannot access @SubscribeEvent method " + method, e);
        }
        if (receiver != null) handle = handle.bindTo(receiver);
        MethodHandle call = handle.asType(MethodType.methodType(void.class, Object.class));
        return event -> {
            try {
                call.invokeExact((Object) event);
            } catch (RuntimeException | Error e) {
                throw e;
            } catch (Throwable t) {
                throw new RuntimeException(t);
            }
        };
    }

    // ---------------------------------------------------------------
    // addListener(...) family — wrapped like @SubscribeEvent listeners.
    // ---------------------------------------------------------------

    @Override
    public <T extends Event> void addListener(Consumer<T> consumer) {
        addListener(EventPriority.NORMAL, false, eventTypeOf(consumer), consumer);
    }

    @Override
    public <T extends Event> void addListener(Class<T> eventType, Consumer<T> consumer) {
        addListener(EventPriority.NORMAL, false, eventType, consumer);
    }

    @Override
    public <T extends Event> void addListener(EventPriority priority, Consumer<T> consumer) {
        addListener(priority, false, eventTypeOf(consumer), consumer);
    }

    @Override
    public <T extends Event> void addListener(EventPriority priority, Class<T> eventType, Consumer<T> consumer) {
        addListener(priority, false, eventType, consumer);
    }

    @Override
    public <T extends Event> void addListener(EventPriority priority, boolean receiveCanceled, Consumer<T> consumer) {
        addListener(priority, receiveCanceled, eventTypeOf(consumer), consumer);
    }

    @Override
    public <T extends Event> void addListener(boolean receiveCanceled, Consumer<T> consumer) {
        addListener(EventPriority.NORMAL, receiveCanceled, eventTypeOf(consumer), consumer);
    }

    @Override
    public <T extends Event> void addListener(boolean receiveCanceled, Class<T> eventType, Consumer<T> consumer) {
        addListener(EventPriority.NORMAL, receiveCanceled, eventType, consumer);
    }

    @Override
    public <T extends Event> void addListener(
            EventPriority priority, boolean receiveCanceled, Class<T> eventType, Consumer<T> consumer) {
        Objects.requireNonNull(consumer, "consumer");
        Objects.requireNonNull(eventType, "eventType");
        if (!enabled) {
            inner.addListener(priority, receiveCanceled, eventType, consumer);
            return;
        }
        // A method reference names a declared method: read @DispatchDomain/
        // @Ordering off it and let ModSafety/ListenerAffinity consult its
        // declaring class, exactly as the @SubscribeEvent scan does for the
        // same method. Lambdas (and anything unresolvable) keep the
        // unannotated-listener path.
        Method referenced = MethodReferences.declaredMethodBehind(consumer);
        RoutingListenerWrapper<T> wrapped = referenced == null
                ? new RoutingListenerWrapper<>(
                        consumer,
                        AnnotationScanner.forUnannotated(eventType),
                        dispatcher,
                        consumer.getClass(),
                        eventType)
                : new RoutingListenerWrapper<>(
                        consumer,
                        AnnotationScanner.scan(referenced),
                        dispatcher,
                        referenced.getDeclaringClass(),
                        eventType,
                        referenced.getName());
        inner.addListener(priority, receiveCanceled, eventType, wrapped);
        track(consumer, wrapped);
    }

    /** The event type of {@code consumer}, resolved from its generic signature as the bus does. */
    @SuppressWarnings("unchecked")
    static <T extends Event> Class<T> eventTypeOf(Consumer<T> consumer) {
        Class<?> type = net.jodah.typetools.TypeResolver.resolveRawArgument(Consumer.class, consumer.getClass());
        if (type == net.jodah.typetools.TypeResolver.Unknown.class || !Event.class.isAssignableFrom(type)) {
            throw new IllegalArgumentException("Failed to resolve consumer event type: " + consumer);
        }
        return (Class<T>) type;
    }

    // Registered object (listener instance, class, or consumer) -> the
    // wrappers installed on the inner bus for it.
    private final java.util.Map<Object, java.util.List<Consumer<?>>> registrations = new java.util.IdentityHashMap<>();
    /** Objects passed to {@link #register}, by identity; guarded by {@link #registrations}. */
    private final java.util.Set<Object> registeredTargets =
            java.util.Collections.newSetFromMap(new java.util.IdentityHashMap<>());

    // Reflection returns a new, equal Method on every lookup, while the registration
    // maps are by identity: one instance per method keeps register/unregister paired.
    private final java.util.concurrent.ConcurrentMap<Method, Method> canonicalMethods =
            new java.util.concurrent.ConcurrentHashMap<>();

    private void track(Object owner, RoutingListenerWrapper<?> wrapped) {
        synchronized (registrations) {
            registrations
                    .computeIfAbsent(owner, k -> new java.util.ArrayList<>())
                    .add(wrapped);
        }
        listeners.add(wrapped);
        laneNeeded.clear();
        listened.clear();
    }

    // Every installed wrapper, and per posted event class whether any listener
    // it reaches waits for the serial lane (see post). The cache is dropped when
    // a listener comes or goes, or the RoutingEpoch moves.
    private final java.util.concurrent.CopyOnWriteArrayList<RoutingListenerWrapper<?>> listeners =
            new java.util.concurrent.CopyOnWriteArrayList<>();
    private final java.util.concurrent.ConcurrentMap<Class<?>, Boolean> laneNeeded =
            new java.util.concurrent.ConcurrentHashMap<>();
    private volatile int laneNeededEpoch = RoutingEpoch.current();

    /** Per posted event class, whether any installed listener receives it; dropped with {@link #laneNeeded}. */
    private final java.util.concurrent.ConcurrentMap<Class<?>, Boolean> listened =
            new java.util.concurrent.ConcurrentHashMap<>();

    /** Whether any listener installed through this bus receives {@code eventClass}. */
    boolean hasListener(Class<?> eventClass) {
        int epoch = RoutingEpoch.current();
        if (epoch != laneNeededEpoch) {
            laneNeeded.clear();
            listened.clear();
            laneNeededEpoch = epoch;
        }
        Boolean cached = listened.get(eventClass);
        if (cached != null) return cached;
        boolean any = false;
        for (RoutingListenerWrapper<?> w : listeners) {
            Class<?> type = w.eventType();
            if (type == null || type.isAssignableFrom(eventClass)) {
                any = true;
                break;
            }
        }
        listened.put(eventClass, any);
        return any;
    }

    /** Whether posting {@code eventClass} on a region worker reaches a listener that runs on the serial lane. */
    boolean needsSerialLane(Class<?> eventClass) {
        int epoch = RoutingEpoch.current();
        if (epoch != laneNeededEpoch) {
            laneNeeded.clear();
            listened.clear();
            laneNeededEpoch = epoch;
        }
        Boolean cached = laneNeeded.get(eventClass);
        if (cached != null) return cached;
        boolean needed = false;
        for (RoutingListenerWrapper<?> w : listeners) {
            Class<?> type = w.eventType();
            if ((type == null || type.isAssignableFrom(eventClass)) && w.routesSerial()) {
                needed = true;
                break;
            }
        }
        laneNeeded.put(eventClass, needed);
        return needed;
    }

    // ---------------------------------------------------------------
    // Straight pass-through.
    // ---------------------------------------------------------------

    @Override
    public void unregister(Object target) {
        if (target instanceof Method method) {
            Method canonical = canonicalMethods.get(method);
            if (canonical != null) target = canonical;
        }
        java.util.List<Consumer<?>> wrappers;
        synchronized (registrations) {
            wrappers = registrations.remove(target);
            registeredTargets.remove(target);
        }
        if (wrappers != null) {
            for (Consumer<?> w : wrappers) {
                inner.unregister(w);
                listeners.remove(w);
            }
            laneNeeded.clear();
            listened.clear();
        }
        inner.unregister(target);
    }

    /**
     * Posted on a region worker, an event that reaches any serial-lane listener
     * is posted whole on the lane: one hand-off to the server thread per event
     * instead of one per serial listener (see {@link
     * DomainDispatcher#runPostOnSerialLane}). Anywhere else, or with only
     * region-safe listeners, it is posted where it is.
     */
    @Override
    public <T extends Event> T post(T event) {
        if (!enabled) return inner.post(event);
        // The deferred post's closure is built only on that branch: post runs for every event.
        if (shouldDefer(event) && deferPost(event, () -> inner.post(event))) return event;
        if (postOnLane(event)) {
            dispatcher.runPostOnSerialLane(() -> inner.post(event));
            return event;
        }
        return inner.post(event);
    }

    @Override
    public <T extends Event> T post(EventPriority priority, T event) {
        if (!enabled) return inner.post(priority, event);
        if (shouldDefer(event) && deferPost(event, () -> inner.post(priority, event))) return event;
        if (postOnLane(event)) {
            dispatcher.runPostOnSerialLane(() -> inner.post(priority, event));
            return event;
        }
        return inner.post(priority, event);
    }

    /**
     * Whether a deferred event ({@link EventTypeDomainMap#isDeferred}) was left
     * for the server thread: posted on a region worker, a fire-and-forget event
     * runs, whole, after the level's regions finished ticking, and the worker
     * does not wait (see {@link SerialLane#defer}). A cancellable event is never
     * deferred — its poster reads the result — and is logged once.
     */
    private boolean shouldDefer(Event event) {
        return event != null
                && OwnerToken.current().domain() == Domain.REGION
                && EventTypeDomainMap.isDeferred(event.getClass())
                // With no listener the post does nothing: run it in place instead of
                // queueing a no-op for the server thread (MFFS posts one per block set).
                && hasListener(event.getClass());
    }

    /** {@link #shouldDefer} holds for {@code event}: defer it unless it is cancellable. */
    private boolean deferPost(Event event, Runnable post) {
        if (event instanceof net.neoforged.bus.api.ICancellableEvent) {
            if (CANCELLABLE_LOGGED.add(event.getClass())) {
                net.multiforge.runtime.diagnostics.ViolationLogger.warn(
                        "DispatchingEventBus",
                        event.getClass().getName() + " is cancellable; it is posted as usual, not deferred");
            }
            return false;
        }
        java.util.function.Predicate<Object> guard = deferredGuard;
        boolean deferred = SerialLane.defer(() -> {
            if (guard.test(event)) {
                post.run();
            } else {
                net.multiforge.runtime.diagnostics.ProbeRegistry.bump("event.dispatch.deferred.dropped");
            }
        });
        if (deferred) {
            net.multiforge.runtime.diagnostics.ProbeRegistry.bump("event.dispatch.deferred");
            net.multiforge.runtime.diagnostics.ProbeRegistry.bump(DEFERRED_KEYS.get(event.getClass()));
        }
        return deferred;
    }

    private static final Set<Class<?>> CANCELLABLE_LOGGED = java.util.concurrent.ConcurrentHashMap.newKeySet();

    private static final ClassValue<String> DEFERRED_KEYS = new ClassValue<>() {
        @Override
        protected String computeValue(Class<?> type) {
            return "event.dispatch.deferred.event." + type.getName();
        }
    };

    /** Whether a deferred event still has something to act on when its turn comes (the server binds it). */
    private static volatile java.util.function.Predicate<Object> deferredGuard = e -> true;

    /**
     * Bind the check run before a deferred event is posted: an event about an
     * entity removed since it was left is dropped (probe {@code
     * event.dispatch.deferred.dropped}).
     */
    public static void bindDeferredGuard(java.util.function.Predicate<Object> guard) {
        deferredGuard = Objects.requireNonNull(guard, "guard");
    }

    private boolean postOnLane(Event event) {
        return batchPosts
                && event != null
                && OwnerToken.current().domain() == Domain.REGION
                && needsSerialLane(event.getClass());
    }

    @Override
    public void start() {
        inner.start();
    }
}
