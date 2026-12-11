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

import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.time.Instant;

/**
 * Protocol bots against a server that is already running somewhere else (a
 * panel-hosted test server, say), for as long as asked. The bench does not
 * own that server: it neither boots nor stops it and sends it no commands, so
 * gamemode, placement and metrics are the operator's (console, spark). The
 * server must be in offline mode, and a modpack server needs the pack's
 * channel list, which {@code mftest_channels} dumps to
 * {@code multiforge-bench-channels.txt} at server start.
 *
 * <p>System properties: {@code bench.host} (127.0.0.1), {@code bench.port}
 * (25565), {@code bench.players} (10), {@code bench.minutes} (30),
 * {@code bench.channels} (path to the dump, optional), {@code bench.walk}
 * (true), {@code bench.blockWork} (false: bots place and break only once
 * the operator has made them creative), {@code bench.renderDistance} (8),
 * {@code bench.botPrefix} (mfbot).
 */
public final class ExternalSwarm {
    private ExternalSwarm() {}

    public static void main(String[] args) throws Exception {
        String host = System.getProperty("bench.host", "127.0.0.1");
        int port = Integer.getInteger("bench.port", 25565);
        int players = Integer.getInteger("bench.players", 10);
        long minutes = Long.getLong("bench.minutes", 30);
        int renderDistance = Integer.getInteger("bench.renderDistance", 8);
        String prefix = System.getProperty("bench.botPrefix", "mfbot");
        String channels = System.getProperty("bench.channels", "").trim();

        try (BotSwarm swarm = new BotSwarm(host, port, renderDistance)) {
            if (!channels.isEmpty()) {
                Path file = Path.of(channels);
                if (!Files.isRegularFile(file)) throw new IllegalArgumentException("no channel dump at " + file);
                swarm.setNegotiationChannels(NeoForgeNegotiation.encodeChannelsFile(file));
            }
            swarm.setWalking(Boolean.parseBoolean(System.getProperty("bench.walk", "true")));
            swarm.connect(prefix, players, 2);
            int joined = swarm.awaitJoined(players, 180_000 + players * 2_000L);
            System.out.println("ExternalSwarm: " + joined + "/" + players + " bots joined " + host + ":" + port);
            if (joined == 0) {
                System.out.println("ExternalSwarm: disconnects " + swarm.disconnects());
                System.exit(1);
            }
            if (Boolean.getBoolean("bench.blockWork")) swarm.enableBlockWork();

            Instant end = Instant.now().plus(Duration.ofMinutes(minutes));
            while (Instant.now().isBefore(end)) {
                Thread.sleep(60_000);
                System.out.printf(
                        "ExternalSwarm: connected=%d placed=%d broken=%d corrections=%d dropped=%d disconnects=%d%n",
                        swarm.connectedCount(),
                        swarm.blocksPlaced(),
                        swarm.blocksBroken(),
                        swarm.corrections(),
                        swarm.packetsDropped(),
                        swarm.disconnects().size());
                if (swarm.connectedCount() == 0) {
                    System.out.println("ExternalSwarm: every bot is gone: " + swarm.disconnects());
                    System.exit(1);
                }
            }
            System.out.println("ExternalSwarm: done; disconnects " + swarm.disconnects());
        }
    }
}
