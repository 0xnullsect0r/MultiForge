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
package net.multiforge.runtime.region;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import net.multiforge.api.world.ChunkPos;
import net.multiforge.api.world.WorldRef;
import net.multiforge.runtime.diagnostics.ProbeRegistry;
import net.multiforge.runtime.diagnostics.ViolationLogger;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;

class RegionTickWatchdogTest {

    private static final WorldRef WORLD = WorldRef.of("test:world");

    @AfterEach
    void reset() {
        RegionTickWatchdog.resetForTesting();
        ProbeRegistry.resetForTesting();
        ViolationLogger.resetForTesting();
    }

    @Test
    void fastTickDoesNotFireOverrun() {
        Region region = new ThreadedRegionizer(WORLD, 0).addChunk(new ChunkPos(0, 0));
        RegionTickWatchdog.setWarnMsForTesting(10_000);

        RegionTickWatchdog.enterTick(region);
        // Body does nothing observable.
        RegionTickWatchdog.exitTick(region);

        assertThat(ProbeRegistry.get("region-tick.overrun")).isZero();
    }

    @Test
    void slowTickInWarnModeLogsButDoesNotThrow() {
        Region region = new ThreadedRegionizer(WORLD, 0).addChunk(new ChunkPos(0, 0));
        RegionTickWatchdog.setWarnMsForTesting(0); // any positive elapsed is a violation

        RegionTickWatchdog.enterTick(region);
        // Force at least 1 ns elapsed
        try {
            Thread.sleep(1);
        } catch (InterruptedException ignored) {
        }
        RegionTickWatchdog.exitTick(region);

        assertThat(ProbeRegistry.get("region-tick.overrun")).isGreaterThanOrEqualTo(1);
    }

    @Test
    void heavyButLegalTickInStrictModeWarnsWithoutThrowing() {
        // Strict mode keeps the regression gate for pathological ticks, but the
        // fatal bar sits far above the warn threshold: a real strict-mode server
        // must survive legal heavy work (the nightly x8StrictSwarm placement
        // phase, run 46542046596, killed the server on a 620ms chunk-load tick).
        Region region = new ThreadedRegionizer(WORLD, 0).addChunk(new ChunkPos(0, 0));
        RegionTickWatchdog.setWarnMsForTesting(0);
        RegionTickWatchdog.setModeForTesting(RegionTickWatchdog.Mode.STRICT);

        RegionTickWatchdog.enterTick(region);
        try {
            Thread.sleep(1);
        } catch (InterruptedException ignored) {
        }
        RegionTickWatchdog.exitTick(region); // must NOT throw at ~1ms

        assertThat(ProbeRegistry.get("region-tick.overrun")).isEqualTo(1);
    }

    @Test
    void pathologicalTickInStrictModeStillThrows() {
        Region region = new ThreadedRegionizer(WORLD, 0).addChunk(new ChunkPos(0, 0));
        RegionTickWatchdog.setWarnMsForTesting(0);
        RegionTickWatchdog.setStrictFatalMsForTesting(0);
        RegionTickWatchdog.setModeForTesting(RegionTickWatchdog.Mode.STRICT);

        RegionTickWatchdog.enterTick(region);
        try {
            Thread.sleep(1);
        } catch (InterruptedException ignored) {
        }

        assertThatThrownBy(() -> RegionTickWatchdog.exitTick(region))
                .isInstanceOf(RegionTickWatchdog.RegionTickOverrunException.class)
                .hasMessageContaining("tick overran");
        assertThat(ProbeRegistry.get("region-tick.overrun")).isEqualTo(1);
    }

    @Test
    void strictFatalBarIsOneAnswerForTheWatchdogAndTheBarrier() {
        // The fork's tick barrier asks this of the longest region tick of a level's
        // batch. It used to throw for any overrun in strict mode, so the watchdog let
        // a 598ms tick pass and the barrier stopped the server for it (nightly run
        // 48152703421).
        assertThat(RegionTickWatchdog.isStrictFatal(Long.MAX_VALUE)).isFalse(); // warn mode never throws

        RegionTickWatchdog.setModeForTesting(RegionTickWatchdog.Mode.STRICT);
        assertThat(RegionTickWatchdog.isStrictFatal(598_000_000L)).isFalse(); // heavy but legal
        assertThat(RegionTickWatchdog.isStrictFatal(9_999_999_999L)).isFalse();
        assertThat(RegionTickWatchdog.isStrictFatal(10_000_000_000L)).isTrue();

        RegionTickWatchdog.setStrictFatalMsForTesting(250);
        assertThat(RegionTickWatchdog.isStrictFatal(249_999_999L)).isFalse();
        assertThat(RegionTickWatchdog.isStrictFatal(250_000_000L)).isTrue();
    }

    @Test
    void enterExitStateClearsAcrossTicks() {
        Region region = new ThreadedRegionizer(WORLD, 0).addChunk(new ChunkPos(0, 0));
        RegionTickWatchdog.setWarnMsForTesting(10_000);

        for (int i = 0; i < 3; i++) {
            RegionTickWatchdog.enterTick(region);
            RegionTickWatchdog.exitTick(region);
        }
        // No violations across three fast ticks.
        assertThat(ProbeRegistry.get("region-tick.overrun")).isZero();
    }

    @Test
    void exitAfterThrowClearsStateWithoutFiring() {
        Region region = new ThreadedRegionizer(WORLD, 0).addChunk(new ChunkPos(0, 0));
        // Use warnMs=0 during the throw phase to prove exitTickAfterThrow
        // doesn't itself fire a violation even under the most eager warn
        // setting.
        RegionTickWatchdog.setWarnMsForTesting(0);

        RegionTickWatchdog.enterTick(region);
        // Simulate: body threw; scheduler calls exitTickAfterThrow instead of exitTick.
        RegionTickWatchdog.exitTickAfterThrow();

        // The scheduler recovery path doesn't fire a violation (the body's own exception
        // already carries the info). Assert IMMEDIATELY — before doing anything else that
        // could touch the probe — so a regression in exitTickAfterThrow is caught cleanly.
        assertThat(ProbeRegistry.get("region-tick.overrun")).isZero();

        // Now separately verify per-thread state is properly cleared: the next tick starts
        // clean so a fast enter/exit under a generous warnMs must NOT emit anything.
        // (Under the previous warnMs=0 this assertion was always-green — /67 round-4 fix.)
        RegionTickWatchdog.setWarnMsForTesting(10_000);
        RegionTickWatchdog.enterTick(region);
        RegionTickWatchdog.exitTick(region);
        assertThat(ProbeRegistry.get("region-tick.overrun")).isZero();
    }

    @Test
    void designedWaitsDoNotCountTowardAnOverrun() throws Exception {
        Region region = new ThreadedRegionizer(WORLD, 0).addChunk(new ChunkPos(0, 0));
        RegionTickWatchdog.setWarnMsForTesting(100);
        RegionTickWatchdog.setStrictFatalMsForTesting(100);
        RegionTickWatchdog.setModeForTesting(RegionTickWatchdog.Mode.STRICT);
        RegionTickWatchdog.enterTick(region);
        RegionTickWatchdog.beginWait();
        RegionTickWatchdog.beginWait(); // nested: counted once
        Thread.sleep(250);
        RegionTickWatchdog.endWait("test");
        RegionTickWatchdog.endWait("test");
        RegionTickWatchdog.exitTick(region); // 250ms elapsed, all of it waiting: no overrun
        assertThat(ProbeRegistry.get("region-tick.overrun")).isZero();
        assertThat(ProbeRegistry.get("region-tick.wait-ms.test")).isGreaterThanOrEqualTo(250);

        // The next tick starts with no wait credit, and busy time still counts.
        RegionTickWatchdog.enterTick(region);
        Thread.sleep(150);
        org.assertj.core.api.Assertions.assertThatThrownBy(() -> RegionTickWatchdog.exitTick(region))
                .isInstanceOf(RegionTickWatchdog.RegionTickOverrunException.class);
    }

    @Test
    void subMillisecondWaitsAddUp() throws Exception {
        Region region = new ThreadedRegionizer(WORLD, 0).addChunk(new ChunkPos(0, 0));
        RegionTickWatchdog.enterTick(region);
        for (int i = 0; i < 40; i++) {
            RegionTickWatchdog.beginWait();
            long until = System.nanoTime() + 200_000L; // 0.2ms each, 8ms in all
            while (System.nanoTime() < until) Thread.onSpinWait();
            RegionTickWatchdog.endWait("tiny");
        }
        RegionTickWatchdog.exitTick(region);
        assertThat(ProbeRegistry.get("region-tick.waits.tiny")).isEqualTo(40);
        assertThat(ProbeRegistry.get("region-tick.wait-ns.tiny")).isGreaterThanOrEqualTo(8_000_000L);
        assertThat(ProbeRegistry.get("region-tick.wait-ms.tiny")).isGreaterThanOrEqualTo(7);
    }

    @Test
    void waitsOutsideARegionTickAreIgnored() {
        RegionTickWatchdog.beginWait();
        RegionTickWatchdog.endWait("outside");
        assertThat(ProbeRegistry.get("region-tick.wait-ms.outside")).isZero();
    }

    @Test
    void modeParserAcceptsCommonForms() {
        assertThat(RegionTickWatchdog.parseMode("on")).isEqualTo(RegionTickWatchdog.Mode.STRICT);
        assertThat(RegionTickWatchdog.parseMode("STRICT")).isEqualTo(RegionTickWatchdog.Mode.STRICT);
        assertThat(RegionTickWatchdog.parseMode("true")).isEqualTo(RegionTickWatchdog.Mode.STRICT);
        assertThat(RegionTickWatchdog.parseMode("off")).isEqualTo(RegionTickWatchdog.Mode.WARN);
        assertThat(RegionTickWatchdog.parseMode("nonsense")).isEqualTo(RegionTickWatchdog.Mode.WARN);
        assertThat(RegionTickWatchdog.parseMode(null)).isEqualTo(RegionTickWatchdog.Mode.WARN);
    }

    @Test
    void activeTicksTagTheRegionAndPhaseInProgress() {
        Region region = new ThreadedRegionizer(WORLD, 0).addChunk(new ChunkPos(0, 0));
        RegionTickWatchdog.enterTick(region);
        RegionTickWatchdog.notePhase("ENTITY_AI");
        assertThat(RegionTickWatchdog.activeTicks()).anySatisfy(a -> {
            assertThat(a.thread()).isSameAs(Thread.currentThread());
            assertThat(a.regionId()).isEqualTo(region.id().value());
            assertThat(a.phase()).isEqualTo("ENTITY_AI");
        });
        RegionTickWatchdog.exitTick(region);
        assertThat(RegionTickWatchdog.activeTicks()).noneMatch(a -> a.thread() == Thread.currentThread());
        RegionTickWatchdog.notePhase("BLOCK_ENTITIES"); // outside a tick: ignored
        assertThat(RegionTickWatchdog.activeTicks()).noneMatch(a -> a.thread() == Thread.currentThread());
    }
}
