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
package net.multiforge.bench.harness;

import io.netty.buffer.ByteBuf;
import io.netty.buffer.Unpooled;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import net.kyori.adventure.key.Key;
import org.geysermc.mcprotocollib.protocol.packet.common.clientbound.ClientboundCustomPayloadPacket;
import org.geysermc.mcprotocollib.protocol.packet.common.serverbound.ServerboundCustomPayloadPacket;

/**
 * Makes the swarm's vanilla-protocol bots pass NeoForge's channel
 * negotiation so they can join a modded server. Without this, a server
 * with any required channel disconnects them during configuration with
 * {@code neoforge.network.negotiation.failure.vanilla.client.not_supported}
 * — every pack bench before this ran mod-free servers, where NeoForge's
 * all-optional vanilla fallback was enough.
 *
 * <p>The protocol is client-initiated (NeoForge 26.1's {@code
 * ServerConfigurationPacketListenerImpl}): a NeoForge client
 * spontaneously sends its channel map on {@code neoforge:register}
 * serverbound during configuration — before answering the configuration
 * ping — and the server both marks the connection modded and negotiates
 * from that one payload. So each bot sends an advertisement built from
 * {@code multiforge-bench-channels.txt} (written by the {@code
 * mftest_channels} fixture mod) right before its ping-0 pong, echoing
 * the server's own channels and versions back; negotiation is
 * id+version matching, so the echo matches everything.
 *
 * <p>Two clientbound payloads also need replies, or configuration
 * stalls: {@code neoforge:feature_flags} → empty {@code
 * neoforge:feature_flags_ack}, and {@code neoforge:extensible_enum_data}
 * → empty {@code neoforge:extensible_enum_ack} (both acks are {@code
 * StreamCodec.unit}: zero bytes). Everything else — {@code c:version},
 * {@code c:register}, the server's own {@code neoforge:network} setup,
 * mod payloads the advertisement claims — is fire-and-forget from the
 * bot's point of view and stays ignored.
 */
final class NeoForgeNegotiation {

    private static final Key REGISTER = Key.key("neoforge", "register");
    private static final Key FEATURE_FLAGS = Key.key("neoforge", "feature_flags");
    private static final Key FEATURE_FLAGS_ACK = Key.key("neoforge", "feature_flags_ack");
    private static final Key EXTENSIBLE_ENUM_DATA = Key.key("neoforge", "extensible_enum_data");
    private static final Key EXTENSIBLE_ENUM_ACK = Key.key("neoforge", "extensible_enum_ack");
    private static final Key FROZEN_REGISTRY_SYNC_COMPLETED = Key.key("neoforge", "frozen_registry_sync_completed");
    private static final Key KNOWN_REGISTRY_DATA_MAPS = Key.key("neoforge", "known_registry_data_maps");
    private static final Key KNOWN_REGISTRY_DATA_MAPS_REPLY = Key.key("neoforge", "known_registry_data_maps_reply");

    private NeoForgeNegotiation() {}

    /**
     * The reply a bot owes for {@code packet}, or null when none is
     * expected. Never throws: a bot that mis-answers negotiation just
     * gets disconnected, which the swarm already records.
     */
    static ServerboundCustomPayloadPacket replyTo(ClientboundCustomPayloadPacket packet) {
        Key channel = packet.getChannel();
        if (FEATURE_FLAGS.equals(channel)) {
            return new ServerboundCustomPayloadPacket(FEATURE_FLAGS_ACK, new byte[0]);
        }
        if (EXTENSIBLE_ENUM_DATA.equals(channel)) {
            return new ServerboundCustomPayloadPacket(EXTENSIBLE_ENUM_ACK, new byte[0]);
        }
        if (FROZEN_REGISTRY_SYNC_COMPLETED.equals(channel)) {
            // The frozen-registry sync ends with the client echoing the empty
            // completed payload back; the server's task finishes on that echo.
            return new ServerboundCustomPayloadPacket(FROZEN_REGISTRY_SYNC_COMPLETED, new byte[0]);
        }
        if (KNOWN_REGISTRY_DATA_MAPS.equals(channel)) {
            // The client answers with the data maps it already knows; a bot knows
            // none, and "no known maps" is a Map whose size prefix alone suffices.
            // The server then syncs every map's data, which the bot can ignore.
            return new ServerboundCustomPayloadPacket(KNOWN_REGISTRY_DATA_MAPS_REPLY, new byte[] {0});
        }
        // ATM11 0.16.0-beta ships Unrestricted, whose account-check configuration
        // task sends its server settings and waits for an account report before
        // configuration can continue. A report of "no Mojang account" is five
        // false booleans (AccountFlags), which is exactly what a bot has.
        if (channel.equals(Key.key("unrestricted", "server_settings"))) {
            return new ServerboundCustomPayloadPacket(Key.key("unrestricted", "account_report"), new byte[5]);
        }
        return null;
    }

    /** The channel advertisement a bot sends on {@code neoforge:register}, or null when there is nothing to advertise. */
    static ServerboundCustomPayloadPacket advertisement(byte[] encodedChannels) {
        return encodedChannels == null || encodedChannels.length == 0
                ? null
                : new ServerboundCustomPayloadPacket(REGISTER, encodedChannels);
    }

    /**
     * Encodes a {@code multiforge-bench-channels.txt} dump as the wire
     * form of {@code neoforge:register}: {@code Map<varint protocol,
     * Set<identifier, utf8 version, optional varint flow, bool
     * optional>>} (varint sizes throughout, identifiers as writeUtf
     * strings — the same codecs NeoForge's ModdedNetworkQueryPayload
     * uses). Lines whose shape is unexpected are skipped, not fatal:
     * the resulting advertisement just omits them, and negotiation will
     * name any channel that still matters.
     */
    static byte[] encodeChannelsFile(Path file) throws IOException {
        record Entry(int protocol, String id, String version, String flow, boolean optional) {}

        List<Entry> entries = new ArrayList<>();
        for (String line : Files.readAllLines(file, StandardCharsets.UTF_8)) {
            if (line.isBlank()) continue;
            String[] parts = line.trim().split(" ");
            if (parts.length != 5) continue;
            try {
                entries.add(new Entry(
                        Integer.parseInt(parts[0]), parts[1], parts[2], parts[3], Boolean.parseBoolean(parts[4])));
            } catch (NumberFormatException ignored) {
            }
        }
        if (entries.isEmpty()) return new byte[0];

        ByteBuf out = Unpooled.buffer();
        List<Integer> protocols =
                entries.stream().map(Entry::protocol).distinct().sorted().toList();
        writeVarInt(out, protocols.size());
        for (int protocol : protocols) {
            writeVarInt(out, protocol);
            List<Entry> forProtocol =
                    entries.stream().filter(e -> e.protocol() == protocol).toList();
            writeVarInt(out, forProtocol.size());
            for (Entry entry : forProtocol) {
                writeUtf(out, entry.id());
                writeUtf(out, entry.version());
                out.writeBoolean(!entry.flow().equals("-")); // Optional<PacketFlow>: present flag + varint ordinal
                if (!entry.flow().equals("-")) {
                    writeVarInt(out, "SERVERBOUND".equals(entry.flow()) ? 0 : 1);
                }
                out.writeBoolean(entry.optional());
            }
        }
        byte[] bytes = new byte[out.readableBytes()];
        out.readBytes(bytes);
        return bytes;
    }

    private static void writeVarInt(ByteBuf buf, int value) {
        while ((value & ~0x7F) != 0) {
            buf.writeByte((value & 0x7F) | 0x80);
            value >>>= 7;
        }
        buf.writeByte(value);
    }

    /** FriendlyByteBuf.writeUtf: varint byte length + modified UTF-8 (identical to UTF-8 for these ASCII strings). */
    private static void writeUtf(ByteBuf buf, String value) {
        byte[] bytes = value.getBytes(StandardCharsets.UTF_8);
        writeVarInt(buf, bytes.length);
        buf.writeBytes(bytes);
    }
}
