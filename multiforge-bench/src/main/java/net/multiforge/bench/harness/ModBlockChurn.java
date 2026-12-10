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

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Random;
import java.util.TreeSet;
import java.util.concurrent.atomic.AtomicLong;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Stream;
import java.util.zip.ZipFile;

/**
 * Keeps a modpack's own blocks appearing around the swarm's bots, so the pack's block
 * entities (machines, cables, storage) tick in many regions at once. Protocol bots only
 * place dirt, which never reaches a mod's tick code; the thread-safety bugs that stop
 * modded servers (Mekanism's shared multiblock queue, Ex Machina's position map) live
 * there.
 *
 * <p>Every round each bot gets one random modded block (a random mod, then one of its
 * blocks) a few blocks away, in one of
 * {@link #SLOTS} spots that are reused in turn, so a bot keeps a handful of machines
 * near it instead of littering the world. Blocks come from the {@code blockstates}
 * assets of the pack's jars, minus a few that would end the run on any server
 * (explosives, portals, spawners, command blocks) or that only exist for a mod's own tests
 * ({@code sfm:test_barrel_tank} throws whenever its block entity is created), and blocks that
 * crash stock NeoForge when set without their item data ({@code evilcraft:display_stand}). {@code setblock} runs on the server
 * thread like any command; the block entities then tick in their region.
 */
final class ModBlockChurn {
    static final int SLOTS = 4;
    private static final Pattern BLOCKSTATE =
            Pattern.compile("assets/([a-z0-9_.-]+)/blockstates/([a-z0-9_./-]+)\\.json");
    private static final Pattern UNSAFE = Pattern.compile(
            ".*(tnt|bomb|nuke|explosive|charge|portal|spawner|command|reactor|meltdown|antimatter|test_|debug|evilcraft:display_stand).*");

    private final HeadlessServerRunner runner;
    private final List<String> bots;
    private final List<List<String>> blocksByMod;
    private final long periodMs;
    private final Random random = new Random(0x6d66L);
    private final AtomicLong set = new AtomicLong();
    private final AtomicLong refused = new AtomicLong();
    private volatile boolean running = true;
    private Thread thread;

    ModBlockChurn(HeadlessServerRunner runner, List<String> bots, List<String> blocks, long periodMs) {
        this.runner = runner;
        this.bots = List.copyOf(bots);
        // One mod at a time, then one of its blocks: picked from the flat list, a pack's
        // decorative variants (tens of thousands) would crowd out every machine.
        java.util.Map<String, List<String>> byMod = new java.util.TreeMap<>();
        for (String id : blocks)
            byMod.computeIfAbsent(id.substring(0, id.indexOf(':')), k -> new ArrayList<>())
                    .add(id);
        this.blocksByMod = List.copyOf(byMod.values());
        this.periodMs = periodMs;
    }

    /** Block ids ({@code namespace:path}) of every non-Vanilla blockstate in the jars of {@code modsDir}. */
    static List<String> scan(Path modsDir) throws IOException {
        TreeSet<String> ids = new TreeSet<>();
        try (Stream<Path> jars = Files.list(modsDir)) {
            for (Path jar : jars.filter(p -> p.toString().endsWith(".jar")).toList()) {
                try (ZipFile zip = new ZipFile(jar.toFile())) {
                    zip.stream().forEach(entry -> {
                        Matcher m = BLOCKSTATE.matcher(entry.getName());
                        if (!m.matches() || m.group(1).equals("minecraft")) return;
                        String id = m.group(1) + ":" + m.group(2);
                        if (!UNSAFE.matcher(id).matches()) ids.add(id);
                    });
                } catch (IOException e) {
                    // Not a readable jar (a placeholder or a truncated download): skip it.
                }
            }
        }
        return new ArrayList<>(ids);
    }

    void start() {
        thread = new Thread(this::loop, "bench-mod-block-churn");
        thread.setDaemon(true);
        thread.start();
    }

    private void loop() {
        int round = 0;
        while (running) {
            int slot = round % SLOTS;
            for (String bot : bots) {
                if (!running) return;
                List<String> mod = blocksByMod.get(random.nextInt(blocksByMod.size()));
                String block = mod.get(random.nextInt(mod.size()));
                try {
                    String reply = runner.rcon()
                            .command(String.format(
                                    Locale.ROOT,
                                    "execute at %s run setblock ~%d ~ ~3 %s replace",
                                    bot,
                                    3 + slot,
                                    block));
                    if (reply.startsWith("Changed")) set.incrementAndGet();
                    else refused.incrementAndGet();
                } catch (IOException e) {
                    refused.incrementAndGet();
                }
            }
            round++;
            try {
                Thread.sleep(periodMs);
            } catch (InterruptedException e) {
                return;
            }
        }
    }

    long blocksSet() {
        return set.get();
    }

    long refused() {
        return refused.get();
    }

    /** Stops the churn and waits for the round in flight. */
    void stop() throws InterruptedException {
        running = false;
        if (thread != null) thread.join(30_000);
    }
}
