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
package net.multiforge.testfixtures;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.animal.pig.Pig;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.HopperBlock;
import net.minecraft.world.level.block.RedstoneLampBlock;
import net.minecraft.world.level.block.entity.HopperBlockEntity;
import net.multiforge.api.world.WorldRef;
import net.multiforge.runtime.chunk.ChunkHolderManager;
import net.multiforge.runtime.region.Region;
import net.multiforge.runtime.region.ThreadedRegionizer;
import net.multiforge.runtime.scheduler.MultiForgeRegionizedRuntime;
import net.multiforge.runtime.scheduler.MultiThreadedSchedulerHost;
import net.neoforged.neoforge.eventtest.internal.TestsMod;
import net.neoforged.testframework.DynamicTest;
import net.neoforged.testframework.annotation.ForEachTest;
import net.neoforged.testframework.annotation.TestHolder;
import net.neoforged.testframework.gametest.GameTest;

/**
 * Behavioural GameTests for the barrier tick model: with the regionized
 * runtime installed, the work regions own — scheduled block ticks, entity
 * ticking and block-entity ticking — must actually happen, exactly as it
 * would in Vanilla. Each failure message carries the region state of the
 * test's chunk so a regression points at its cause.
 */
@ForEachTest(groups = "multiforge.region-tick")
public class RegionTickBehaviourTests {
    /** Region/holder diagnostics for the chunk containing relative position {@code rel}. */
    static String describe(GameTestHelper helper, BlockPos rel) {
        MultiThreadedSchedulerHost host = MultiForgeRegionizedRuntime.current();
        if (host == null) return "[runtime not installed]";
        BlockPos abs = helper.absolutePos(rel);
        WorldRef world = helper.getLevel().mfWorldRef();
        ThreadedRegionizer regionizer = host.regionizerForOrNull(world);
        if (regionizer == null) return "[no regionizer for " + world.dimensionId() + "]";
        Region region = regionizer.regionAtChunk(abs.getX() >> 4, abs.getZ() >> 4);
        ChunkHolderManager manager = host.chunkManagerForOrNull(world);
        net.multiforge.api.world.ChunkPos chunk = new net.multiforge.api.world.ChunkPos(abs.getX() >> 4, abs.getZ() >> 4);
        return "[region=" + (region == null ? "none"
                : region.id() + " state=" + region.state()
                        + " ownedChunks=" + region.ownedChunkSnapshot().size()
                        + " holdersOwned=" + (manager == null ? "no-manager" : manager.holdersOwnedBy(region.id()).size())
                        + " avgMspt=" + (host.scheduler().mspt(region) == null ? "unregistered" : host.scheduler().mspt(region).averageMillis()))
                + " holderAtChunk=" + (manager != null && manager.holderAt(chunk) != null)
                + " regionsInWorld=" + regionizer.regions().size() + "]";
    }

    @GameTest(template = TestsMod.TEMPLATE_3x3)
    @TestHolder(description = {
            "A scheduled block tick fires in region mode: a redstone lamp that loses power",
            "schedules its own tick to turn off, and is unlit once that tick has run."
    })
    static void scheduledBlockTickFires(final DynamicTest test) {
        test.onGameTest(helper -> {
            BlockPos lamp = new BlockPos(1, 1, 1);
            BlockPos source = new BlockPos(1, 2, 1);
            helper.startSequence()
                    .thenExecute(() -> helper.setBlock(lamp, Blocks.REDSTONE_LAMP))
                    .thenExecute(() -> helper.setBlock(source, Blocks.REDSTONE_BLOCK))
                    .thenExecuteAfter(2, () -> helper.assertBlockProperty(lamp, RedstoneLampBlock.LIT, true))
                    // Unpowered, the lamp schedules a 4-tick delayed tick to turn itself off.
                    .thenExecute(() -> helper.setBlock(source, Blocks.AIR))
                    .thenExecuteAfter(1, () -> helper.assertTrue(
                            helper.getBlockState(lamp).getValue(RedstoneLampBlock.LIT),
                            "lamp turned off before its scheduled tick could have run " + describe(helper, lamp)))
                    .thenExecuteAfter(8, () -> helper.assertTrue(
                            !helper.getBlockState(lamp).getValue(RedstoneLampBlock.LIT),
                            "unpowered lamp is still lit — its scheduled tick never ran " + describe(helper, lamp)))
                    .thenSucceed();
        });
    }

    @GameTest(template = TestsMod.TEMPLATE_3x3)
    @TestHolder(description = {
            "A block tick scheduled for the current tick from a region's mailbox, before the",
            "region's scheduled ticks run, fires in that same tick (LevelTicks' late-due path:",
            "the region's due chunks were bucketed before its mailbox ran)."
    })
    static void tickScheduledFromTheMailboxForNowRunsThisTick(final DynamicTest test) {
        test.onGameTest(helper -> {
            MultiThreadedSchedulerHost host = MultiForgeRegionizedRuntime.current();
            if (host == null) {
                helper.succeed(); // mode = "off": no mailbox
                return;
            }
            BlockPos lamp = new BlockPos(1, 1, 1);
            BlockPos abs = helper.absolutePos(lamp);
            helper.startSequence()
                    // Lit and unpowered, with no neighbour update: nothing schedules its tick yet.
                    .thenExecute(() -> helper.getLevel().setBlock(
                            abs, Blocks.REDSTONE_LAMP.defaultBlockState().setValue(RedstoneLampBlock.LIT, true), 2))
                    .thenExecute(() -> host.taskQueue().queueChunkTask(
                            helper.getLevel().mfWorldRef(), abs.getX() >> 4, abs.getZ() >> 4,
                            () -> helper.getLevel().scheduleTick(abs, Blocks.REDSTONE_LAMP, 0)))
                    .thenExecuteAfter(1, () -> helper.assertTrue(
                            !helper.getBlockState(lamp).getValue(RedstoneLampBlock.LIT),
                            "a tick scheduled for now from the mailbox did not run in the same tick " + describe(helper, lamp)))
                    .thenSucceed();
        });
    }

    @GameTest(template = TestsMod.TEMPLATE_3x3)
    @TestHolder(description = {
            "sendBlockUpdated on a region worker re-paths the region's navigating mobs: one",
            "indexed before the region ticked and one that started navigating mid-tick."
    })
    static void blockChangeOnAWorkerRepathsOldAndNewMobs(final DynamicTest test) {
        test.onGameTest(helper -> {
            MultiThreadedSchedulerHost host = MultiForgeRegionizedRuntime.current();
            if (host == null) {
                helper.succeed(); // mode = "off": no mailbox
                return;
            }
            BlockPos start = new BlockPos(0, 1, 0);
            BlockPos target = helper.absolutePos(new BlockPos(2, 1, 2));
            // Bees: flying navigation paths from mid-air, where a fresh ground mob could not.
            net.minecraft.world.entity.animal.bee.Bee early = helper.spawn(EntityType.BEE, start);
            early.setNoAi(true);
            java.util.concurrent.atomic.AtomicReference<String> result = new java.util.concurrent.atomic.AtomicReference<>();
            BlockPos abs = helper.absolutePos(start);
            helper.startSequence()
                    // Vanilla holds a recompute back within 20 game ticks of the last one, and
                    // that starts at 0: 26.1 runs the test batches in random order, and this
                    // one can be first, when the world is younger than that.
                    .thenWaitUntil(() -> helper.assertTrue(helper.getLevel().getGameTime() > 25, "the world is too young to re-path"))
                    .thenExecuteAfter(1, () -> host.taskQueue().queueChunkTask(
                            helper.getLevel().mfWorldRef(), abs.getX() >> 4, abs.getZ() >> 4, () -> {
                                net.minecraft.world.entity.animal.bee.Bee late = EntityType.BEE.create(helper.getLevel(), net.minecraft.world.entity.EntitySpawnReason.TRIGGERED);
                                late.snapTo(early.getX(), early.getY(), early.getZ());
                                late.setNoAi(true);
                                helper.getLevel().addFreshEntity(late);
                                early.getNavigation().moveTo(target.getX() + 0.5, target.getY(), target.getZ() + 0.5, 1.0);
                                late.getNavigation().moveTo(target.getX() + 0.5, target.getY(), target.getZ() + 0.5, 1.0);
                                net.minecraft.world.level.pathfinder.Path earlyPath = early.getNavigation().getPath();
                                net.minecraft.world.level.pathfinder.Path latePath = late.getNavigation().getPath();
                                if (earlyPath == null || latePath == null || earlyPath.getNodeCount() < 2) {
                                    result.set("no path to test with: " + earlyPath + " / " + latePath);
                                    return;
                                }
                                BlockPos node = earlyPath.getNodePos(1);
                                helper.getLevel().setBlock(node, Blocks.STONE.defaultBlockState(), 3);
                                boolean earlyRepathed = early.getNavigation().getPath() != earlyPath;
                                boolean lateRepathed = late.getNavigation().getPath() != latePath;
                                result.set(earlyRepathed && lateRepathed
                                        ? "ok"
                                        : "re-pathed: indexed mob " + earlyRepathed + ", mid-tick mob " + lateRepathed);
                            }))
                    .thenExecuteAfter(2, () -> helper.assertTrue(
                            "ok".equals(result.get()), String.valueOf(result.get()) + " " + describe(helper, start)))
                    .thenSucceed();
        });
    }

    @GameTest(template = TestsMod.TEMPLATE_3x3)
    @TestHolder(description = {
            "Entities tick in region mode: a pig spawned in mid-air falls under gravity."
    })
    static void entityTicks(final DynamicTest test) {
        test.onGameTest(helper -> {
            BlockPos spawnAt = new BlockPos(1, 3, 1);
            Pig pig = helper.spawn(EntityType.PIG, spawnAt);
            double startY = pig.getY();
            helper.startSequence()
                    .thenExecuteAfter(15, () -> helper.assertTrue(
                            pig.getY() < startY - 0.5,
                            "pig spawned at y=" + startY + " is still at y=" + pig.getY()
                                    + " after 15 ticks — entities are not ticking " + describe(helper, spawnAt)))
                    .thenSucceed();
        });
    }

    @GameTest(template = TestsMod.TEMPLATE_3x3)
    @TestHolder(description = {
            "Block entities tick in region mode: a hopper moves its item into the chest below it."
    })
    static void blockEntityTicks(final DynamicTest test) {
        test.onGameTest(helper -> {
            BlockPos chest = new BlockPos(1, 1, 1);
            BlockPos hopper = new BlockPos(1, 2, 1);
            helper.setBlock(chest, Blocks.CHEST);
            helper.setBlock(hopper, Blocks.HOPPER.defaultBlockState().setValue(HopperBlock.FACING, Direction.DOWN));
            helper.startSequence()
                    .thenExecute(() -> helper.getBlockEntity(hopper, HopperBlockEntity.class)
                            .setItem(0, new ItemStack(Items.DIAMOND)))
                    .thenExecuteAfter(12, () -> {
                        try {
                            helper.assertContainerContains(chest, Items.DIAMOND);
                        } catch (RuntimeException e) {
                            helper.fail("hopper did not move its item within 12 ticks — block entities are not ticking "
                                    + describe(helper, hopper));
                        }
                    })
                    .thenSucceed();
        });
    }

    @GameTest(template = TestsMod.TEMPLATE_3x3, timeoutTicks = 200)
    @TestHolder(description = {
            "A region worker writing into a chunk another region owns is rerouted to that",
            "region instead of mutating it concurrently, and the write still lands."
    })
    static void crossRegionSetBlockIsRerouted(final DynamicTest test) {
        test.onGameTest(helper -> {
            if (net.multiforge.runtime.ownership.OwnershipEnforcer.mode() == net.multiforge.runtime.ownership.OwnershipEnforcer.Mode.STRICT) {
                // Strict mode turns this deliberate violation into a crash by design.
                helper.succeed();
                return;
            }
            MultiThreadedSchedulerHost host = MultiForgeRegionizedRuntime.current();
            helper.assertTrue(host != null, "runtime must be installed");
            net.minecraft.server.level.ServerLevel level = helper.getLevel();
            BlockPos here = helper.absolutePos(new BlockPos(1, 1, 1));
            // 2000 blocks away: far outside the merge radius, so a separate region.
            BlockPos far = here.offset(2000, 0, 0);
            int farChunkX = far.getX() >> 4;
            int farChunkZ = far.getZ() >> 4;
            // Released when the test ends, pass or fail, and only if this test added the
            // force (batch neighbours share chunks; see TestForcedChunks).
            Runnable releaseFar = TestForcedChunks.force(level, new net.minecraft.world.level.ChunkPos(farChunkX, farChunkZ));
            helper.addEndListener(passed -> {
                level.setBlock(far, Blocks.AIR.defaultBlockState(), 3);
                releaseFar.run();
            });
            long before = net.multiforge.runtime.diagnostics.ProbeRegistry.get("Level.setBlock:cross-region");
            java.util.concurrent.atomic.AtomicReference<String> onWorker = new java.util.concurrent.atomic.AtomicReference<>();
            helper.startSequence()
                    .thenWaitUntil(() -> helper.assertTrue(
                            level.hasChunk(farChunkX, farChunkZ)
                                    && host.regionizerFor(level.mfWorldRef()).regionAtChunk(farChunkX, farChunkZ) != null,
                            "far chunk not loaded and regionized yet"))
                    .thenExecute(() -> {
                        Region nearRegion = host.regionizerFor(level.mfWorldRef()).regionAtChunk(here.getX() >> 4, here.getZ() >> 4);
                        Region farRegion = host.regionizerFor(level.mfWorldRef()).regionAtChunk(farChunkX, farChunkZ);
                        helper.assertTrue(nearRegion != null && farRegion != null && !nearRegion.id().equals(farRegion.id()),
                                "expected two distinct regions " + describe(helper, new BlockPos(1, 1, 1)));
                        // Runs on the near region's worker during its next tick.
                        host.taskQueue().queueChunkTask(level.mfWorldRef(), here.getX() >> 4, here.getZ() >> 4, () -> {
                            onWorker.set(Thread.currentThread().getName());
                            level.setBlock(far, Blocks.GOLD_BLOCK.defaultBlockState(), 3);
                        });
                    })
                    .thenWaitUntil(() -> helper.assertTrue(onWorker.get() != null, "worker task has not run yet"))
                    .thenWaitUntil(() -> helper.assertTrue(
                            level.getBlockState(far).is(Blocks.GOLD_BLOCK), "rerouted write has not landed yet"))
                    .thenExecute(() -> {
                        helper.assertTrue(onWorker.get().startsWith("multiforge-tick-"),
                                "task ran on " + onWorker.get() + ", not a region worker");
                        helper.assertTrue(
                                net.multiforge.runtime.diagnostics.ProbeRegistry.get("Level.setBlock:cross-region") > before,
                                "the cross-region write was applied inline instead of being rerouted");
                    })
                    .thenSucceed();
        });
    }

    @GameTest(template = TestsMod.TEMPLATE_3x3, timeoutTicks = 300)
    @TestHolder(description = {
            "A rerouted setBlock / addFreshEntity / addWithUUID returns what Vanilla would have:",
            "true when the block changes or the entity is added, false otherwise."
    })
    static void reroutedCallsReturnVanillaResults(final DynamicTest test) {
        test.onGameTest(helper -> {
            if (net.multiforge.runtime.ownership.OwnershipEnforcer.mode() == net.multiforge.runtime.ownership.OwnershipEnforcer.Mode.STRICT) {
                helper.succeed();
                return;
            }
            MultiThreadedSchedulerHost host = MultiForgeRegionizedRuntime.current();
            helper.assertTrue(host != null, "runtime must be installed");
            net.minecraft.server.level.ServerLevel level = helper.getLevel();
            BlockPos here = helper.absolutePos(new BlockPos(1, 1, 1));
            BlockPos far = here.offset(-2000, 0, 0);
            BlockPos farSky = new BlockPos(far.getX(), (level.getMaxY() + 1) - 1, far.getZ());
            BlockPos farOutside = new BlockPos(far.getX(), (level.getMaxY() + 1) + 10, far.getZ());
            TestFailureDiagnostics.onFailure(helper, "reroutedCallsReturnVanillaResults", far);
            int farChunkX = far.getX() >> 4;
            int farChunkZ = far.getZ() >> 4;
            Runnable releaseFar = TestForcedChunks.force(level, new net.minecraft.world.level.ChunkPos(farChunkX, farChunkZ));
            // 26.1's GameTest server does not wait between ticks, so a tick timeout says nothing
            // about how long a chunk load may take. Finish the load here, on a wall-clock limit;
            // a chunk that never reaches entity-ticking still fails this test.
            long loadDeadline = System.nanoTime() + java.util.concurrent.TimeUnit.SECONDS.toNanos(60);
            level.getServer().managedBlock(() -> level.isPositionEntityTicking(far) || System.nanoTime() > loadDeadline);
            helper.assertTrue(level.isPositionEntityTicking(far), "the far chunk did not reach entity-ticking within 60 s");
            Pig pig = EntityType.PIG.create(level, net.minecraft.world.entity.EntitySpawnReason.TRIGGERED);
            helper.assertTrue(pig != null, "pig");
            pig.snapTo(far.getX() + 0.5, far.getY(), far.getZ() + 0.5, 0, 0);
            pig.setNoAi(true);
            pig.setNoGravity(true);
            Pig pig2 = EntityType.PIG.create(level, net.minecraft.world.entity.EntitySpawnReason.TRIGGERED);
            helper.assertTrue(pig2 != null, "pig2");
            pig2.snapTo(far.getX() + 0.5, far.getY(), far.getZ() + 1.5, 0, 0);
            pig2.setNoAi(true);
            pig2.setNoGravity(true);
            helper.addEndListener(passed -> {
                pig.discard();
                pig2.discard();
                level.setBlock(far, Blocks.AIR.defaultBlockState(), 3);
                releaseFar.run();
            });
            java.util.concurrent.ConcurrentHashMap<String, Boolean> results = new java.util.concurrent.ConcurrentHashMap<>();
            Runnable onNearWorker = () -> host.taskQueue().queueChunkTask(level.mfWorldRef(), here.getX() >> 4, here.getZ() >> 4, () -> {
                results.put("gold", level.setBlock(far, Blocks.GOLD_BLOCK.defaultBlockState(), 3));
                results.put("sameState", level.setBlock(farSky, Blocks.AIR.defaultBlockState(), 3));
                results.put("outside", level.setBlock(farOutside, Blocks.STONE.defaultBlockState(), 3));
                results.put("pig", level.addFreshEntity(pig));
                // addWithUUID reaches the private addEntity, guarded on its own.
                results.put("pig2", level.addWithUUID(pig2));
            });
            helper.startSequence()
                    .thenWaitUntil(() -> helper.assertTrue(
                            level.hasChunk(farChunkX, farChunkZ)
                                    && host.regionizerFor(level.mfWorldRef()).regionAtChunk(farChunkX, farChunkZ) != null,
                            "far chunk not loaded and regionized yet"))
                    .thenExecute(() -> level.setBlock(far, Blocks.AIR.defaultBlockState(), 3))
                    .thenExecute(onNearWorker)
                    .thenWaitUntil(() -> helper.assertTrue(results.containsKey("pig"), "worker task has not run yet"))
                    .thenWaitUntil(() -> helper.assertTrue(
                            level.getBlockState(far).is(Blocks.GOLD_BLOCK)
                                    && level.getEntity(pig.getUUID()) != null
                                    && level.getEntity(pig2.getUUID()) != null,
                            "rerouted block and entity have not landed yet (block=" + level.getBlockState(far).getBlock()
                                    + " pig=" + (level.getEntity(pig.getUUID()) != null) + " pig2=" + (level.getEntity(pig2.getUUID()) != null)
                                    + " entityTicking=" + level.isPositionEntityTicking(far) + ")"))
                    .thenExecute(() -> {
                        helper.assertTrue(results.get("gold"), "rerouted setBlock that changes a block returned false");
                        helper.assertFalse(results.get("sameState"), "rerouted setBlock of the existing state returned true");
                        helper.assertFalse(results.get("outside"), "rerouted setBlock outside the build height returned true");
                        helper.assertTrue(results.get("pig"), "rerouted addFreshEntity of a new entity returned false");
                        helper.assertTrue(results.get("pig2"), "rerouted addWithUUID of a new entity returned false");
                        results.clear();
                    })
                    // Adding the same entity again: Vanilla refuses a UUID the level already holds.
                    .thenExecute(() -> host.taskQueue().queueChunkTask(level.mfWorldRef(), here.getX() >> 4, here.getZ() >> 4,
                            () -> results.put("pigAgain", level.addFreshEntity(pig))))
                    .thenWaitUntil(() -> helper.assertTrue(results.containsKey("pigAgain"), "worker task has not run yet"))
                    .thenExecute(() -> {
                        helper.assertFalse(results.get("pigAgain"), "rerouted addFreshEntity of a present UUID returned true");
                    })
                    .thenSucceed();
        });
    }

    @GameTest(template = TestsMod.TEMPLATE_3x3, timeoutTicks = 300)
    @TestHolder(description = {
            "A block entity on a worker changing the effects of an entity in another region",
            "does not touch that entity's maps from its own thread: the change lands after the barrier."
    })
    static void effectsOnAnEntityInAnotherRegionAreDeferred(final DynamicTest test) {
        test.onGameTest(helper -> {
            MultiThreadedSchedulerHost host = MultiForgeRegionizedRuntime.current();
            helper.assertTrue(host != null, "runtime must be installed");
            net.minecraft.server.level.ServerLevel level = helper.getLevel();
            BlockPos here = helper.absolutePos(new BlockPos(1, 1, 1));
            BlockPos far = here.offset(-2000, 0, 0);
            int farChunkX = far.getX() >> 4;
            int farChunkZ = far.getZ() >> 4;
            Runnable releaseFar = TestForcedChunks.force(level, new net.minecraft.world.level.ChunkPos(farChunkX, farChunkZ));
            // 26.1's GameTest server does not wait between ticks: bound the load by wall clock.
            long loadDeadline = System.nanoTime() + java.util.concurrent.TimeUnit.SECONDS.toNanos(60);
            level.getServer().managedBlock(() -> level.isPositionEntityTicking(far) || System.nanoTime() > loadDeadline);
            helper.assertTrue(level.isPositionEntityTicking(far), "the far chunk did not reach entity-ticking within 60 s");
            Pig pig = EntityType.PIG.create(level, net.minecraft.world.entity.EntitySpawnReason.TRIGGERED);
            helper.assertTrue(pig != null, "pig");
            pig.snapTo(far.getX() + 0.5, far.getY(), far.getZ() + 0.5, 0, 0);
            pig.setNoAi(true);
            pig.setNoGravity(true);
            helper.addEndListener(passed -> {
                pig.discard();
                releaseFar.run();
            });
            java.util.concurrent.ConcurrentHashMap<String, Boolean> results = new java.util.concurrent.ConcurrentHashMap<>();
            helper.startSequence()
                    .thenWaitUntil(() -> helper.assertTrue(
                            level.hasChunk(farChunkX, farChunkZ)
                                    && host.regionizerFor(level.mfWorldRef()).regionAtChunk(farChunkX, farChunkZ) != null,
                            "far chunk not loaded and regionized yet"))
                    // The sequence runs on this test's region; strict mode refuses a cross-region add,
                    // so the region owning the far chunk adds the pig itself.
                    .thenExecute(() -> host.taskQueue().queueChunkTask(level.mfWorldRef(), farChunkX, farChunkZ, () -> level.addFreshEntity(pig)))
                    .thenWaitUntil(() -> helper.assertTrue(level.getEntity(pig.getUUID()) != null, "pig not in the level yet"))
                    .thenExecute(() -> host.taskQueue().queueChunkTask(level.mfWorldRef(), here.getX() >> 4, here.getZ() >> 4, () -> {
                        results.put("worker", Thread.currentThread().getName().startsWith("multiforge-tick-"));
                        results.put("added", pig.addEffect(new net.minecraft.world.effect.MobEffectInstance(
                                net.minecraft.world.effect.MobEffects.RESISTANCE, 6000, 1)));
                        results.put("visibleToCaller", pig.hasEffect(net.minecraft.world.effect.MobEffects.RESISTANCE));
                    }))
                    .thenWaitUntil(() -> helper.assertTrue(results.containsKey("visibleToCaller"), "worker task has not run yet"))
                    .thenExecute(() -> {
                        helper.assertTrue(results.get("worker"), "task did not run on a region worker");
                        helper.assertTrue(results.get("added"), "deferred addEffect returned false");
                        helper.assertFalse(results.get("visibleToCaller"), "effect was applied from the wrong region's worker");
                    })
                    .thenWaitUntil(() -> helper.assertTrue(
                            pig.hasEffect(net.minecraft.world.effect.MobEffects.RESISTANCE), "effect has not landed yet"))
                    .thenExecute(() -> host.taskQueue().queueChunkTask(level.mfWorldRef(), here.getX() >> 4, here.getZ() >> 4, () -> {
                        pig.removeEffect(net.minecraft.world.effect.MobEffects.RESISTANCE);
                        results.put("removed", true);
                    }))
                    .thenWaitUntil(() -> helper.assertTrue(results.containsKey("removed"), "removal task has not run yet"))
                    .thenWaitUntil(() -> helper.assertFalse(
                            pig.hasEffect(net.minecraft.world.effect.MobEffects.RESISTANCE), "effect has not been removed yet"))
                    .thenSucceed();
        });
    }

    @GameTest(template = TestsMod.TEMPLATE_3x3, timeoutTicks = 24000)
    @TestHolder(description = "Threads asking for the same fake players at once all succeed and share one instance per profile.")
    static void fakePlayerFactoryIsSafeAcrossThreads(final DynamicTest test) {
        test.onGameTest(helper -> {
            net.minecraft.server.level.ServerLevel level = helper.getLevel();
            int threads = 8;
            java.util.List<com.mojang.authlib.GameProfile> profiles = new java.util.ArrayList<>();
            for (int i = 0; i < 64; i++) {
                profiles.add(new com.mojang.authlib.GameProfile(java.util.UUID.nameUUIDFromBytes(("mf-fake-" + i).getBytes()), "mf_fake_" + i));
            }
            java.util.concurrent.CountDownLatch start = new java.util.concurrent.CountDownLatch(1);
            java.util.concurrent.CountDownLatch done = new java.util.concurrent.CountDownLatch(threads);
            java.util.concurrent.atomic.AtomicReference<Throwable> failure = new java.util.concurrent.atomic.AtomicReference<>();
            java.util.Map<java.util.UUID, java.util.Set<Integer>> seen = new java.util.concurrent.ConcurrentHashMap<>();
            for (int t = 0; t < threads; t++) {
                Thread thread = new Thread(() -> {
                    try {
                        start.await();
                        for (com.mojang.authlib.GameProfile profile : profiles) {
                            int identity = System.identityHashCode(net.neoforged.neoforge.common.util.FakePlayerFactory.get(level, profile));
                            seen.computeIfAbsent(profile.id(), k -> java.util.concurrent.ConcurrentHashMap.newKeySet()).add(identity);
                        }
                    } catch (Throwable e) {
                        failure.compareAndSet(null, e);
                    } finally {
                        done.countDown();
                    }
                }, "multiforge-test-fake-player-" + t);
                thread.setDaemon(true);
                thread.start();
            }
            start.countDown();
            helper.startSequence()
                    .thenWaitUntil(() -> helper.assertTrue(done.getCount() == 0, "threads have not finished yet"))
                    .thenExecute(() -> {
                        helper.assertTrue(failure.get() == null, "a thread failed: " + failure.get());
                        helper.assertTrue(seen.size() == profiles.size(), "not every profile was served");
                        helper.assertTrue(seen.values().stream().allMatch(ids -> ids.size() == 1), "a profile got two fake players");
                    })
                    .thenSucceed();
        });
    }

    @GameTest(template = TestsMod.TEMPLATE_3x3, timeoutTicks = 24000)
    @TestHolder(description = "A fake player built on a region worker adds nothing to the shared advancement, stats or trigger state.")
    static void fakePlayerOnAWorkerStaysOutOfSharedPlayerState(final DynamicTest test) {
        test.onGameTest(helper -> {
            MultiThreadedSchedulerHost host = MultiForgeRegionizedRuntime.current();
            helper.assertTrue(host != null, "runtime must be installed");
            net.minecraft.server.level.ServerLevel level = helper.getLevel();
            BlockPos here = helper.absolutePos(new BlockPos(1, 1, 1));
            java.util.UUID id = java.util.UUID.randomUUID();
            com.mojang.authlib.GameProfile profile = new com.mojang.authlib.GameProfile(id, "mf_shared_state");
            java.util.concurrent.atomic.AtomicReference<net.neoforged.neoforge.common.util.FakePlayer> built = new java.util.concurrent.atomic.AtomicReference<>();
            java.util.concurrent.atomic.AtomicBoolean onWorker = new java.util.concurrent.atomic.AtomicBoolean();
            helper.startSequence()
                    .thenExecute(() -> host.taskQueue().queueChunkTask(level.mfWorldRef(), here.getX() >> 4, here.getZ() >> 4, () -> {
                        onWorker.set(Thread.currentThread().getName().startsWith("multiforge-tick-"));
                        built.set(net.neoforged.neoforge.common.util.FakePlayerFactory.get(level, profile));
                    }))
                    .thenWaitUntil(() -> helper.assertTrue(built.get() != null, "worker task has not run yet"))
                    .thenExecute(() -> {
                        helper.assertTrue(onWorker.get(), "task did not run on a region worker");
                        net.minecraft.server.players.PlayerList list = level.getServer().getPlayerList();
                        helper.assertFalse(sharedMap(net.minecraft.server.players.PlayerList.class, list, "advancements").containsKey(id),
                                "the fake player wrote PlayerList.advancements");
                        helper.assertFalse(sharedMap(net.minecraft.server.players.PlayerList.class, list, "stats").containsKey(id),
                                "the fake player wrote PlayerList.stats");
                        net.minecraft.server.PlayerAdvancements own = built.get().getAdvancements();
                        for (net.minecraft.advancements.CriterionTrigger<?> trigger : net.minecraft.core.registries.BuiltInRegistries.TRIGGER_TYPES) {
                            if (trigger instanceof net.minecraft.advancements.criterion.SimpleCriterionTrigger<?>) {
                                helper.assertFalse(
                                        sharedMap(net.minecraft.advancements.criterion.SimpleCriterionTrigger.class, trigger, "players").containsKey(own),
                                        "the fake player registered a listener on a shared trigger");
                            }
                        }
                    })
                    .thenSucceed();
        });
    }

    private static java.util.Map<?, ?> sharedMap(Class<?> owner, Object instance, String field) {
        try {
            java.lang.reflect.Field f = owner.getDeclaredField(field);
            f.setAccessible(true);
            return (java.util.Map<?, ?>) f.get(instance);
        } catch (ReflectiveOperationException e) {
            throw new IllegalStateException(e);
        }
    }

    @GameTest(template = TestsMod.TEMPLATE_3x3, timeoutTicks = 24000)
    @TestHolder(description = {
            "hurtServer called from another region's worker returns Vanilla's constant",
            "for every entity class whose Vanilla result is always the same."
    })
    static void foreignHurtKeepsVanillaConstantResults(final DynamicTest test) {
        test.onGameTest(helper -> {
            MultiThreadedSchedulerHost host = MultiForgeRegionizedRuntime.current();
            helper.assertTrue(host != null, "runtime must be installed");
            net.minecraft.server.level.ServerLevel level = helper.getLevel();
            BlockPos here = helper.absolutePos(new BlockPos(1, 1, 1));
            BlockPos far = here.offset(-2000, 0, 0);
            int farChunkX = far.getX() >> 4;
            int farChunkZ = far.getZ() >> 4;
            Runnable releaseFar = TestForcedChunks.force(level, new net.minecraft.world.level.ChunkPos(farChunkX, farChunkZ));
            long loadDeadline = System.nanoTime() + java.util.concurrent.TimeUnit.SECONDS.toNanos(60);
            level.getServer().managedBlock(() -> level.isPositionEntityTicking(far) || System.nanoTime() > loadDeadline);
            helper.assertTrue(level.isPositionEntityTicking(far), "the far chunk did not reach entity-ticking within 60 s");
            java.util.Map<EntityType<?>, Boolean> expected = new java.util.LinkedHashMap<>();
            for (EntityType<?> type : java.util.List.of(EntityType.MARKER, EntityType.AREA_EFFECT_CLOUD, EntityType.BLOCK_DISPLAY,
                    EntityType.INTERACTION, EntityType.OMINOUS_ITEM_SPAWNER, EntityType.FALLING_BLOCK, EntityType.EVOKER_FANGS,
                    EntityType.EYE_OF_ENDER, EntityType.SNOWBALL, EntityType.SMALL_FIREBALL)) {
                expected.put(type, false);
            }
            expected.put(EntityType.SHULKER_BULLET, true);
            java.util.List<net.minecraft.world.entity.Entity> entities = new java.util.ArrayList<>();
            for (EntityType<?> type : expected.keySet()) {
                net.minecraft.world.entity.Entity entity = type.create(level, net.minecraft.world.entity.EntitySpawnReason.TRIGGERED);
                helper.assertTrue(entity != null, "could not create " + type);
                entity.snapTo(far.getX() + 0.5, far.getY() + 8, far.getZ() + 0.5, 0, 0);
                entity.setNoGravity(true);
                entities.add(entity);
            }
            helper.addEndListener(passed -> {
                entities.forEach(net.minecraft.world.entity.Entity::discard);
                releaseFar.run();
            });
            java.util.Map<String, String> wrong = new java.util.concurrent.ConcurrentHashMap<>();
            java.util.concurrent.atomic.AtomicBoolean foreignMarker = new java.util.concurrent.atomic.AtomicBoolean();
            java.util.concurrent.atomic.AtomicBoolean checked = new java.util.concurrent.atomic.AtomicBoolean();
            java.util.concurrent.atomic.AtomicBoolean added = new java.util.concurrent.atomic.AtomicBoolean();
            helper.startSequence()
                    .thenWaitUntil(() -> helper.assertTrue(
                            level.hasChunk(farChunkX, farChunkZ)
                                    && host.regionizerFor(level.mfWorldRef()).regionAtChunk(farChunkX, farChunkZ) != null,
                            "far chunk not loaded and regionized yet"))
                    .thenExecute(() -> host.taskQueue().queueChunkTask(level.mfWorldRef(), farChunkX, farChunkZ, () -> {
                        entities.forEach(level::addFreshEntity);
                        // Queued from the owner so the check runs as soon as this region's work is done.
                        host.taskQueue().queueChunkTask(level.mfWorldRef(), here.getX() >> 4, here.getZ() >> 4, () -> {
                            foreignMarker.set(net.multiforge.neoforge.world.CrossRegionEffects.isForeign(entities.get(0)));
                            for (net.minecraft.world.entity.Entity entity : entities) {
                                boolean want = expected.get(entity.getType());
                                boolean got = entity.hurtServer(level, level.damageSources().generic(), 1.0F);
                                if (got != want) wrong.put(entity.getType().toString(), "returned " + got + ", Vanilla returns " + want);
                            }
                            checked.set(true);
                        });
                        added.set(true);
                    }))
                    .thenWaitUntil(() -> helper.assertTrue(added.get() && checked.get(), "worker checks have not run yet"))
                    .thenExecute(() -> {
                        helper.assertTrue(foreignMarker.get(), "the marker was not foreign to the calling region");
                        helper.assertTrue(wrong.isEmpty(), "wrong hurtServer results: " + wrong);
                    })
                    .thenSucceed();
        });
    }

    @GameTest(template = TestsMod.TEMPLATE_3x3, timeoutTicks = 300)
    @TestHolder(description = {
            "A block entity's first tick follows onLoad, and when reached on a region worker runs on the server thread:",
            "mods do one-time setup there, often in process-wide state (Mekanism's cable network)."
    })
    static void firstRegionTickRunsAfterOnLoad(final DynamicTest test) {
        test.onGameTest(helper -> {
            MultiThreadedSchedulerHost host = MultiForgeRegionizedRuntime.current();
            helper.assertTrue(host != null, "runtime must be installed");
            net.minecraft.server.level.ServerLevel level = helper.getLevel();
            BlockPos pos = helper.absolutePos(new BlockPos(1, 1, 1));
            java.util.concurrent.atomic.AtomicInteger loads = new java.util.concurrent.atomic.AtomicInteger();
            java.util.concurrent.atomic.AtomicInteger ticks = new java.util.concurrent.atomic.AtomicInteger();
            java.util.concurrent.atomic.AtomicInteger loadsAtFirstTick = new java.util.concurrent.atomic.AtomicInteger(-1);
            java.util.concurrent.atomic.AtomicReference<Thread> firstTickThread = new java.util.concurrent.atomic.AtomicReference<>();
            java.util.concurrent.atomic.AtomicBoolean calledOnWorker = new java.util.concurrent.atomic.AtomicBoolean();
            net.minecraft.world.level.block.entity.ChestBlockEntity blockEntity = new net.minecraft.world.level.block.entity.ChestBlockEntity(
                    pos, Blocks.CHEST.defaultBlockState()) {
                @Override
                public void onLoad() {
                    loads.incrementAndGet();
                }
            };
            blockEntity.setLevel(level);
            net.minecraft.world.level.block.entity.TickingBlockEntity ticker = new net.minecraft.world.level.block.entity.TickingBlockEntity() {
                @Override
                public void tick() {
                    ticks.incrementAndGet();
                    if (loadsAtFirstTick.compareAndSet(-1, loads.get())) firstTickThread.set(Thread.currentThread());
                }

                @Override
                public boolean isRemoved() {
                    return false;
                }

                @Override
                public BlockPos getPos() {
                    return pos;
                }

                @Override
                public String getType() {
                    return "multiforge:on_load_order_test";
                }
            };
            net.multiforge.neoforge.tick.VanillaTickingBlockEntityAdapter adapter = net.multiforge.neoforge.tick.BlockEntityTickerBridge.adapterFor(level, ticker);
            helper.startSequence()
                    .thenExecute(() -> host.taskQueue().queueChunkTask(level.mfWorldRef(), pos.getX() >> 4, pos.getZ() >> 4, () -> {
                        calledOnWorker.set(Thread.currentThread() instanceof net.multiforge.runtime.region.RegionWorkerThread);
                        level.addFreshBlockEntities(java.util.List.of(blockEntity));
                        adapter.tick();
                    }))
                    .thenWaitUntil(() -> helper.assertTrue(ticks.get() >= 1, "first tick has not run yet"))
                    .thenExecute(() -> {
                        helper.assertTrue(loadsAtFirstTick.get() == 1, "first tick saw onLoad run " + loadsAtFirstTick.get() + " times");
                        helper.assertTrue(loads.get() == 1, "onLoad ran " + loads.get() + " times");
                        if (calledOnWorker.get()) {
                            helper.assertFalse(firstTickThread.get() instanceof net.multiforge.runtime.region.RegionWorkerThread,
                                    "first tick ran on a region worker: " + firstTickThread.get().getName());
                        }
                        helper.assertTrue(ticks.get() == 1, "first tick ran " + ticks.get() + " times");
                    })
                    .thenSucceed();
        });
    }

    @GameTest(template = TestsMod.TEMPLATE_3x3, timeoutTicks = 300)
    @TestHolder(description = {
            "Every tick of a block entity from a serial package (Mekanism by default) reached on a region worker",
            "runs on the server thread after the regions: Mekanism updates unsynchronised shared state from each tick."
    })
    static void serialBlockEntityTicksRunOnServerThread(final DynamicTest test) {
        test.onGameTest(helper -> {
            MultiThreadedSchedulerHost host = MultiForgeRegionizedRuntime.current();
            helper.assertTrue(host != null, "runtime must be installed");
            net.minecraft.server.level.ServerLevel level = helper.getLevel();
            BlockPos pos = helper.absolutePos(new BlockPos(1, 1, 1));
            java.util.concurrent.atomic.AtomicInteger ticks = new java.util.concurrent.atomic.AtomicInteger();
            java.util.concurrent.atomic.AtomicInteger workerTicks = new java.util.concurrent.atomic.AtomicInteger();
            java.util.concurrent.atomic.AtomicBoolean calledOnWorker = new java.util.concurrent.atomic.AtomicBoolean();
            level.setBlock(pos, Blocks.CHEST.defaultBlockState(), 3);
            // An anonymous subclass: its name starts with this class's, the package list below.
            net.minecraft.world.level.block.entity.ChestBlockEntity blockEntity = new net.minecraft.world.level.block.entity.ChestBlockEntity(
                    pos, Blocks.CHEST.defaultBlockState()) {};
            level.setBlockEntity(blockEntity);
            net.minecraft.world.level.block.entity.TickingBlockEntity ticker = new net.minecraft.world.level.block.entity.TickingBlockEntity() {
                @Override
                public void tick() {
                    ticks.incrementAndGet();
                    if (Thread.currentThread() instanceof net.multiforge.runtime.region.RegionWorkerThread) workerTicks.incrementAndGet();
                }

                @Override
                public boolean isRemoved() {
                    return false;
                }

                @Override
                public BlockPos getPos() {
                    return pos;
                }

                @Override
                public String getType() {
                    return "multiforge:serial_tick_test";
                }
            };
            net.multiforge.neoforge.tick.VanillaTickingBlockEntityAdapter adapter = new net.multiforge.neoforge.tick.VanillaTickingBlockEntityAdapter(level, ticker);
            java.util.List<String> previous = net.multiforge.neoforge.tick.SerialBlockEntities.setPackages(
                    java.util.List.of(RegionTickBehaviourTests.class.getName() + "$"));
            helper.startSequence()
                    .thenExecute(() -> host.taskQueue().queueChunkTask(level.mfWorldRef(), pos.getX() >> 4, pos.getZ() >> 4, () -> {
                        calledOnWorker.set(Thread.currentThread() instanceof net.multiforge.runtime.region.RegionWorkerThread);
                        adapter.tick();
                        adapter.tick();
                    }))
                    .thenWaitUntil(() -> helper.assertTrue(ticks.get() >= 2, "ticks ran " + ticks.get() + " times"))
                    .thenExecute(() -> {
                        net.multiforge.neoforge.tick.SerialBlockEntities.setPackages(previous);
                        helper.assertTrue(ticks.get() == 2, "ticks ran " + ticks.get() + " times");
                        if (calledOnWorker.get()) {
                            helper.assertTrue(workerTicks.get() == 0, workerTicks.get() + " ticks ran on a region worker");
                        }
                    })
                    .thenSucceed();
        });
    }

    @GameTest(template = TestsMod.TEMPLATE_3x3)
    @TestHolder(description = {
            "A ticker whose position becomes null after it was wrapped (Lithium's sleeping block-entity ticker)",
            "is not ticked instead of crashing the region tick with a NullPointerException."
    })
    static void tickerWithNullPosDoesNotTick(final DynamicTest test) {
        test.onGameTest(helper -> {
            BlockPos pos = helper.absolutePos(new BlockPos(1, 1, 1));
            java.util.concurrent.atomic.AtomicReference<BlockPos> currentPos = new java.util.concurrent.atomic.AtomicReference<>(pos);
            net.minecraft.world.level.block.entity.TickingBlockEntity ticker = new net.minecraft.world.level.block.entity.TickingBlockEntity() {
                @Override
                public void tick() {}

                @Override
                public boolean isRemoved() {
                    return false;
                }

                @Override
                public BlockPos getPos() {
                    return currentPos.get();
                }

                @Override
                public String getType() {
                    return "multiforge:null_pos_test";
                }
            };
            net.multiforge.neoforge.tick.VanillaTickingBlockEntityAdapter adapter = new net.multiforge.neoforge.tick.VanillaTickingBlockEntityAdapter(
                    helper.getLevel(), ticker);
            currentPos.set(null);
            helper.assertFalse(adapter.shouldTick(), "a ticker with no position must not tick");
            helper.succeed();
        });
    }

    /**
     * Not {@code TicketType.FORCED}: at distance 2 that ticket equals the one {@code
     * setChunkForced} adds, and this test's end listener runs after the runner has
     * started the next batch. When that batch's structure landed in this chunk, the
     * listener removed its forced ticket and the test waited forever for the chunk.
     */
    private static final net.minecraft.server.level.TicketType RANDOM_TICK_TICKET = new net.minecraft.server.level.TicketType(
            net.minecraft.server.level.TicketType.NO_TIMEOUT,
            net.minecraft.server.level.TicketType.FLAG_LOADING
                    | net.minecraft.server.level.TicketType.FLAG_SIMULATION
                    | net.minecraft.server.level.TicketType.FLAG_KEEP_DIMENSION_ACTIVE,
            true);

    @GameTest(template = TestsMod.TEMPLATE_3x3, timeoutTicks = 400)
    @TestHolder(description = {
            "Random ticks run in the region owning the chunk: unsupported leaves decay",
            "in a forced chunk, and the chunk work was run by region workers."
    })
    static void randomTicksRunInRegions(final DynamicTest test) {
        test.onGameTest(helper -> {
            MultiThreadedSchedulerHost host = MultiForgeRegionizedRuntime.current();
            helper.assertTrue(host != null, "runtime must be installed");
            net.minecraft.server.level.ServerLevel level = helper.getLevel();
            BlockPos rel = new BlockPos(1, 2, 1);
            BlockPos abs = helper.absolutePos(rel);
            int cx = abs.getX() >> 4;
            int cz = abs.getZ() >> 4;
            net.minecraft.world.level.gamerules.GameRules rules = level.getGameRules();
            int oldSpeed = rules.get(net.minecraft.world.level.gamerules.GameRules.RANDOM_TICK_SPEED);
            net.minecraft.world.level.ChunkPos chunk = new net.minecraft.world.level.ChunkPos(cx, cz);
            long before = net.multiforge.runtime.diagnostics.ProbeRegistry.get("region-tick.chunk-ticks");
            // A force-ticking ticket (NeoForge: forceTicks = true) random-ticks the
            // chunk without players nearby; a high speed makes the decay near-certain.
            rules.set(net.minecraft.world.level.gamerules.GameRules.RANDOM_TICK_SPEED, 1024, level.getServer());
            level.getChunkSource().addTicketWithRadius(RANDOM_TICK_TICKET, chunk, 2);
            helper.setBlock(rel, Blocks.OAK_LEAVES.defaultBlockState()
                    .setValue(net.minecraft.world.level.block.LeavesBlock.PERSISTENT, false)
                    .setValue(net.minecraft.world.level.block.LeavesBlock.DISTANCE, 7));
            Runnable restore = () -> {
                rules.set(net.minecraft.world.level.gamerules.GameRules.RANDOM_TICK_SPEED, oldSpeed, level.getServer());
                level.getChunkSource().removeTicketWithRadius(RANDOM_TICK_TICKET, chunk, 2);
            };
            // Restored when the test ends, pass or fail: a timed-out run left the game
            // rule at 1024 and the ticket in place for every later test.
            helper.addEndListener(passed -> restore.run());
            helper.startSequence()
                    .thenWaitUntil(() -> helper.assertTrue(
                            helper.getBlockState(rel).isAir(), "leaves have not decayed yet " + describe(helper, rel)))
                    .thenExecute(() -> {
                        helper.assertTrue(
                                net.multiforge.runtime.diagnostics.ProbeRegistry.get("region-tick.chunk-ticks") > before,
                                "no region ran chunk ticks");
                    })
                    .thenSucceed();
        });
    }
}
