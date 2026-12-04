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
package net.multiforge.testmods.channels;

import java.io.IOException;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import net.neoforged.fml.common.Mod;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.server.ServerStartedEvent;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * Fixture for the bench swarm: writes the server's payload-channel
 * registrations to {@code multiforge-bench-channels.txt} in the game
 * directory once the server has started, so the harness's protocol bots
 * can advertise those channels and pass NeoForge's network negotiation
 * against a modded server (see BotSwarm / NeoForgeNegotiation).
 *
 * <p>One line per registration:
 * {@code <protocolOrdinal> <identifier> <version> <flow|-> <optional>}.
 * NeoForge exposes no public accessor for the registry — the payload
 * registrations are a protected static field on its NetworkRegistry — so
 * this reads it reflectively. That is acceptable for a bench-only fixture
 * (never shipped, only installed by the bench alongside a pack); if
 * NeoForge changes the field, this logs loudly and the bench fails
 * visibly instead of silently skipping negotiation.
 */
@Mod("mftest_channels")
public final class ChannelsMod {

    private static final Logger LOGGER = LoggerFactory.getLogger("mftest_channels");

    public ChannelsMod() {
        NeoForge.EVENT_BUS.addListener((ServerStartedEvent event) -> dump());
    }

    private void dump() {
        try {
            Class<?> registry = Class.forName("net.neoforged.neoforge.network.registration.NetworkRegistry");
            Field field = registry.getDeclaredField("PAYLOAD_REGISTRATIONS");
            field.setAccessible(true);
            Map<?, ?> registrations = (Map<?, ?>) field.get(null);
            List<String> lines = new ArrayList<>();
            for (Map.Entry<?, ?> protocolEntry : registrations.entrySet()) {
                int protocolOrdinal = enumOrdinal(protocolEntry.getKey());
                for (Map.Entry<?, ?> channelEntry : ((Map<?, ?>) protocolEntry.getValue()).entrySet()) {
                    Object registration = channelEntry.getValue();
                    lines.add(protocolOrdinal
                            + " " + invoke(registration, "id")
                            + " " + invoke(registration, "version")
                            + " " + orDash(registration, "flow")
                            + " " + invoke(registration, "optional"));
                }
            }
            Path out = Path.of("multiforge-bench-channels.txt");
            Files.write(out, lines, StandardCharsets.UTF_8);
            LOGGER.info("wrote {} channel registration(s) to {}", lines.size(), out.toAbsolutePath());
        } catch (ReflectiveOperationException | IOException | RuntimeException e) {
            // Loud: a silent miss means bots silently lose negotiation.
            LOGGER.error("could not dump payload-channel registrations — bench bots will fail negotiation", e);
        }
    }

    private static int enumOrdinal(Object value) {
        return ((Enum<?>) value).ordinal();
    }

    private static String invoke(Object target, String accessor) throws ReflectiveOperationException {
        Method method = target.getClass().getMethod(accessor);
        method.setAccessible(true);
        return String.valueOf(method.invoke(target));
    }

    /** The accessor's value as plain text: {@code -} for null or {@code Optional.empty()}, the unwrapped name for an Optional. */
    private static String orDash(Object target, String accessor) throws ReflectiveOperationException {
        Object value = target.getClass().getMethod(accessor).invoke(target);
        if (value instanceof java.util.Optional<?> optional) {
            return optional.isEmpty() ? "-" : String.valueOf(optional.get());
        }
        return value == null ? "-" : String.valueOf(value);
    }
}
