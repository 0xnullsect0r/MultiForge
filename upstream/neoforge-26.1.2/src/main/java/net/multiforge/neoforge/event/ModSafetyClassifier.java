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
package net.multiforge.neoforge.event;

import com.electronwill.nightconfig.core.UnmodifiableConfig;
import com.electronwill.nightconfig.toml.TomlParser;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashMap;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import net.minecraft.server.MinecraftServer;
import net.multiforge.api.event.DispatchDomainKind;
import net.multiforge.runtime.diagnostics.ViolationLogger;
import net.multiforge.runtime.event.EventTypeDomainMap;
import net.multiforge.runtime.event.ModClassifier;
import net.multiforge.runtime.event.ModSafety;
import net.neoforged.fml.ModList;
import net.neoforged.neoforgespi.language.IModFileInfo;
import net.neoforged.neoforgespi.language.IModInfo;
import org.jetbrains.annotations.ApiStatus;

/**
 * Binds {@link ModClassifier}: a listener's class belongs to the mod whose
 * jar (JPMS module) defines it, and that mod's {@link ModSafety} is, in
 * order, its entry in {@code config/multiforge-mods.toml}, its own {@code
 * multiforge_safety} mod property, MultiForge's built-in entry for it ({@link
 * #BUILT_IN}), or {@code hybrid-safe}.
 *
 * <pre>
 * # config/multiforge-mods.toml
 * [mods]
 * examplemod = "legacy"        # legacy | deferred | hybrid-safe | strict-safe
 * </pre>
 *
 * A mod declares its own classification in {@code neoforge.mods.toml}:
 * 
 * <pre>
 * [modproperties.examplemod]
 * multiforge_safety = "strict-safe"
 * </pre>
 */
@ApiStatus.Internal
public final class ModSafetyClassifier {
    public static final String FILE = "multiforge-mods.toml";
    public static final String PROPERTY = "multiforge_safety";

    /**
     * Mods MultiForge knows to keep unsynchronised process-wide state that listeners of
     * region-local events update, so their listeners belong on the serial lane. An
     * operator's {@code [mods]} entry or the mod's own {@code multiforge_safety}
     * property overrides these.
     * <ul>
     * <li>{@code exmachina} (Commoble's mechanical-power library, bundled with Mo' Red):
     * its {@code NeighborNotifyEvent} and {@code VanillaGameEvent} listeners add to one
     * server-wide {@code HashMap} of positions, drained at {@code ServerTickEvent.Post}.
     * From parallel region workers it threw {@code ConcurrentModificationException}
     * and stopped an ATM 11 server ("Exception ticking world"). The listeners only queue
     * positions and never cancel, so they are deferred rather than legacy: as legacy
     * listeners of two events fired on nearly every block change they made up half the
     * serial lane's hand-offs under an ATM 11 swarm.</li>
     * </ul>
     */
    static final Map<String, ModSafety> BUILT_IN = Map.of("exmachina", ModSafety.DEFERRED);

    private ModSafetyClassifier() {}

    public static void bind(MinecraftServer server) {
        Path file = server.getServerDirectory().resolve("config").resolve(FILE);
        Map<String, ModSafety> configured = readConfig(file);
        readEventOverrides(file).forEach(EventTypeDomainMap::register);
        readDeferredOverrides(file).forEach(EventTypeDomainMap::registerDeferred);
        net.multiforge.runtime.event.ListenerAffinity.bind(new ThreadAffinityScanner());
        // A deferred event about an entity removed before its turn has nothing left to act on.
        net.multiforge.runtime.event.DispatchingEventBus.bindDeferredGuard(
                ModSafetyClassifier::deferredStillRelevant);
        Map<String, ModSafety> byModule = new HashMap<>();
        for (IModFileInfo fileInfo : ModList.get().getModFiles()) {
            ModSafety safety = null;
            for (IModInfo mod : fileInfo.getMods()) {
                ModSafety modSafety = resolve(mod.getModId(), configured, declared(mod));
                // A jar holding several mods takes its most conservative classification.
                if (modSafety != null && (safety == null || modSafety.ordinal() < safety.ordinal())) safety = modSafety;
            }
            if (safety != null) byModule.put(
                    // FML 11's IModFile.getId() is the first mod's id, not the module name classes report.
                    fileInfo.getFile() instanceof net.neoforged.fml.loading.moddiscovery.ModFile modFile
                            ? modFile.getModuleDescriptor().name()
                            : fileInfo.getFile().getId(),
                    safety);
        }
        Map<Class<?>, ModSafety> cache = new ConcurrentHashMap<>();
        ModClassifier.bind(cls -> cache.computeIfAbsent(
                cls, c -> byModule.getOrDefault(c.getModule().getName(), ModSafety.HYBRID_SAFE)));
    }

    /** A mod's classification: the operator's entry, then the mod's own, then {@link #BUILT_IN}; null for the default. */
    public static ModSafety resolve(String modId, Map<String, ModSafety> configured, ModSafety declared) {
        ModSafety safety = configured.get(modId);
        if (safety == null) safety = declared;
        if (safety == null) safety = BUILT_IN.get(modId);
        return safety;
    }

    private static boolean deferredStillRelevant(Object event) {
        return !(event instanceof net.neoforged.neoforge.event.entity.EntityEvent entityEvent)
                || !entityEvent.getEntity().isRemoved();
    }

    private static ModSafety declared(IModInfo mod) {
        Object value = mod.getModProperties().get(PROPERTY);
        if (!(value instanceof String s)) return null;
        try {
            return ModSafety.parse(s);
        } catch (IllegalArgumentException e) {
            ViolationLogger.warn(
                    "ModSafetyClassifier",
                    "mod " + mod.getModId() + " declares " + PROPERTY + " = \"" + s + "\"; expected legacy, deferred, hybrid-safe or strict-safe");
            return null;
        }
    }

    static Map<String, ModSafety> readConfig(Path file) {
        Map<String, ModSafety> out = new HashMap<>();
        try {
            if (!Files.isRegularFile(file)) {
                Files.createDirectories(file.getParent());
                // Atomic, like the server config: a crash mid-write must not leave a
                // truncated file that the next start parses.
                net.multiforge.runtime.config.AtomicFiles.writeString(file, """
                        # Per-mod thread-safety classification for MultiForge event listeners.
                        # Applies to listeners without a @DispatchDomain annotation.
                        #   legacy       every listener runs on the serial lane (one at a time)
                        #   deferred     a listener of an event posted on a region worker runs on
                        #                the server thread after the level's regions, and the
                        #                worker does not wait (only for listeners that never
                        #                cancel an event or set its result)
                        #   hybrid-safe  block/entity-local events run on region workers,
                        #                the rest on the serial lane (the default)
                        #   strict-safe  every listener runs on the posting thread
                        # See docs/events.md.
                        [mods]
                        # examplemod = "legacy"

                        # Per-event default for listeners of hybrid-safe mods, by event class:
                        #   region    runs on the region worker that posted it
                        #   serial    runs on the serial lane
                        #   deferred  a region worker does not wait; the listeners run on the
                        #             server thread after the level's regions (only for events
                        #             that cannot be cancelled and whose result nobody reads)
                        [events]
                        # "net.neoforged.neoforge.event.entity.living.LivingDrownEvent" = "serial"
                        """);
                return out;
            }
            UnmodifiableConfig root = new TomlParser().parse(Files.readString(file, StandardCharsets.UTF_8));
            if (!(root.get("mods") instanceof UnmodifiableConfig mods)) return out;
            for (UnmodifiableConfig.Entry entry : mods.entrySet()) {
                if (!(entry.getValue() instanceof String s)) continue;
                try {
                    out.put(entry.getKey(), ModSafety.parse(s));
                } catch (IllegalArgumentException e) {
                    ViolationLogger.warn(
                            "ModSafetyClassifier", FILE + ": " + entry.getKey() + " = \"" + s + "\" is not legacy, deferred, hybrid-safe or strict-safe");
                }
            }
        } catch (IOException | RuntimeException e) {
            ViolationLogger.warn("ModSafetyClassifier", "could not read " + file + ": " + e.getMessage());
        }
        return out;
    }

    /**
     * The {@code [events]} table: event class name to {@code "region"} or
     * {@code "serial"} (also {@code "global"}, {@code "async"}). Applied through
     * {@link EventTypeDomainMap#register}, so it reaches listeners registered
     * before the server started.
     */
    static Map<String, DispatchDomainKind> readEventOverrides(Path file) {
        Map<String, DispatchDomainKind> out = new HashMap<>();
        if (!Files.isRegularFile(file)) return out;
        try {
            UnmodifiableConfig root = new TomlParser().parse(Files.readString(file, StandardCharsets.UTF_8));
            if (!(root.get("events") instanceof UnmodifiableConfig events)) return out;
            for (UnmodifiableConfig.Entry entry : events.entrySet()) {
                String value = entry.getValue() instanceof String s ? s.trim().toLowerCase(java.util.Locale.ROOT) : "";
                DispatchDomainKind kind = switch (value) {
                    case "region" -> DispatchDomainKind.REGION;
                    case "serial", "legacy-serial" -> DispatchDomainKind.LEGACY_SERIAL;
                    case "global" -> DispatchDomainKind.GLOBAL;
                    case "async" -> DispatchDomainKind.ASYNC;
                    default -> null;
                };
                if (kind == null && "deferred".equals(value)) continue; // readDeferredOverrides
                if (kind == null) {
                    ViolationLogger.warn(
                            "ModSafetyClassifier", FILE + ": [events] " + entry.getKey() + " = \"" + entry.getValue() + "\" is not region, serial or deferred");
                    continue;
                }
                out.put(entry.getKey(), kind);
            }
        } catch (IOException | RuntimeException e) {
            ViolationLogger.warn("ModSafetyClassifier", "could not read [events] of " + file + ": " + e.getMessage());
        }
        return out;
    }

    /** The {@code [events]} entries set to {@code "deferred"} (see {@link EventTypeDomainMap#registerDeferred}). */
    static java.util.Set<String> readDeferredOverrides(Path file) {
        java.util.Set<String> out = new java.util.LinkedHashSet<>();
        if (!Files.isRegularFile(file)) return out;
        try {
            UnmodifiableConfig root = new TomlParser().parse(Files.readString(file, StandardCharsets.UTF_8));
            if (!(root.get("events") instanceof UnmodifiableConfig events)) return out;
            for (UnmodifiableConfig.Entry entry : events.entrySet()) {
                if (entry.getValue() instanceof String s
                        && "deferred".equals(s.trim().toLowerCase(java.util.Locale.ROOT))) {
                    out.add(entry.getKey());
                }
            }
        } catch (IOException | RuntimeException e) {
            // readEventOverrides already reported an unreadable file.
        }
        return out;
    }
}
