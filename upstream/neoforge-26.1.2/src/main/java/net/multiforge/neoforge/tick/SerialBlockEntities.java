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

import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import net.minecraft.world.level.block.entity.BlockEntity;
import org.jetbrains.annotations.ApiStatus;

/**
 * Block entities that tick on the server thread, after the level's regions, instead of on
 * a region worker. Some mods update process-wide state from every tick without a lock,
 * which Vanilla's single tick thread allows: Mekanism's multiblocks (and its addons')
 * append to a per-type {@code ArrayDeque} in {@code MultiblockManager.markTicked}, and
 * its transmitters rebuild shared networks. On parallel region workers that state is
 * corrupted; the deque grew until the server died with {@code OutOfMemoryError:
 * Requested array size exceeds VM limit}. Lootr's chests (all of them extend its
 * {@code noobanidus.mods.lootr} block entities) look up per-player data in an unsynchronised
 * level-wide {@code HashMap} ({@code DataStorage.getSectionSavedData}) on every tick, which
 * crashed an All the Mods 11 soak with a {@code ConcurrentModificationException}.
 *
 * <p>A block entity is serial when its class or a superclass is in one of the packages of
 * {@code -Dmultiforge.serialBlockEntityPackages} (comma-separated name prefixes, default
 * {@value #DEFAULT_PACKAGES}; an empty value turns it off). Matching superclasses catches
 * addons whose machines extend Mekanism's base classes.
 */
@ApiStatus.Internal
public final class SerialBlockEntities {
    public static final String PROPERTY = "multiforge.serialBlockEntityPackages";
    static final String DEFAULT_PACKAGES = "mekanism.,noobanidus.mods.lootr.";

    private static volatile List<String> packages = parse(System.getProperty(PROPERTY, DEFAULT_PACKAGES));
    private static final Map<Class<?>, Boolean> CACHE = new ConcurrentHashMap<>();

    private SerialBlockEntities() {}

    /** Whether {@code blockEntity}'s ticks belong on the server thread. */
    public static boolean ticksOnServerThread(BlockEntity blockEntity) {
        List<String> prefixes = packages;
        if (prefixes.isEmpty()) return false;
        return CACHE.computeIfAbsent(blockEntity.getClass(), type -> matches(type, prefixes));
    }

    /** Replaces the package list; returns the previous one. For GameTests. */
    public static List<String> setPackages(List<String> prefixes) {
        List<String> previous = packages;
        packages = List.copyOf(prefixes);
        CACHE.clear();
        return previous;
    }

    static boolean matches(Class<?> type, List<String> prefixes) {
        for (Class<?> c = type; c != null && c != Object.class; c = c.getSuperclass()) {
            String name = c.getName();
            for (String prefix : prefixes) {
                if (name.startsWith(prefix)) return true;
            }
        }
        return false;
    }

    static List<String> parse(String value) {
        return java.util.Arrays.stream(value.split(","))
                .map(String::trim)
                .filter(s -> !s.isEmpty())
                .toList();
    }
}
