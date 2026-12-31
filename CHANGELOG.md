# CHANGELOG

## mc26.1.2-v2.0.3 — Minecraft 26.1.2

Pin it with `MF_VERSION=mc26.1.2-v2.0.3` (the 26.1.2 line is never GitHub's `latest`):

```
curl -fsSL https://github.com/0xnullsect0r/MultiForge/releases/download/mc26.1.2-v2.0.3/multiforge-update.sh | MF_VERSION=mc26.1.2-v2.0.3 JAVA_HOME=/path/to/jdk-25 sh
```

- **Players tick in their region by default.** Each player's tick now runs on
  the thread of the region that owns it, which takes a large share of the
  server thread's work off it. In a 60-minute All the Mods 11 soak with 10
  players on modded bases, the average went from 16.8 TPS (v2.0.2) to
  20.0 TPS, and the mean tick time dropped from 51 ms to 18 ms (#261).
- **Mods' player-tick handlers keep one thread.** `PlayerTickEvent`
  listeners run on the server thread's serial lane unless they have been
  audited as region-safe (Iron Jetpacks' has been). FTB Quests' handler, which
  crashed when it ran on several region threads at once, is safe now (#261).
  `-Dmultiforge.regionPlayerTicks=false` restores server-thread player ticks.

## mc26.1.2-v2.0.2 — Minecraft 26.1.2

Pin it with `MF_VERSION=mc26.1.2-v2.0.2` (the 26.1.2 line is never GitHub's `latest`):

```
curl -fsSL https://github.com/0xnullsect0r/MultiForge/releases/download/mc26.1.2-v2.0.2/multiforge-update.sh | MF_VERSION=mc26.1.2-v2.0.2 JAVA_HOME=/path/to/jdk-25 sh
```

- **Lootr chests no longer crash the server.** Lootr looks up per-player loot
  data in a level-wide map on every chest tick, and two regions doing that at
  once crashed an All the Mods 11 soak ("Ticking block entity",
  `ConcurrentModificationException`). Lootr's block entities now tick on the
  server thread after the regions, like Mekanism's (#258).
- **Less natural-spawning work on the server thread.** Each region builds its
  own spawn state on its own thread; the result is the same (#258).
- **Players can tick in their region (off by default).**
  `-Dmultiforge.regionPlayerTicks=true` runs each player's tick in the region
  that owns it. It stays off: with it on, FTB Quests' player-tick handler,
  which assumes one thread, crashed an All the Mods 11 soak (#258).

## mc26.1.2-v2.0.1 — Minecraft 26.1.2

Pin it with `MF_VERSION=mc26.1.2-v2.0.1` (the 26.1.2 line is never GitHub's `latest`):

```
curl -fsSL https://github.com/0xnullsect0r/MultiForge/releases/download/mc26.1.2-v2.0.1/multiforge-update.sh | MF_VERSION=mc26.1.2-v2.0.1 JAVA_HOME=/path/to/jdk-25 sh
```

- **No more no-op events queued for the server thread.** An event MultiForge
  runs on the server thread after the regions (MFFS's block-change event, for
  example) was queued even when nothing listened to it. MFFS posts it for every
  block set in the world, so a world without force-field projectors still
  queued every block change: 641,000 in 20 minutes of a 12-player All the Mods
  11 soak. Such an event now runs in place, where it does nothing (#254).

## mc26.1.2-v2.0.0 — Minecraft 26.1.2, first stable release

The first stable MultiForge for Minecraft 26.1.2 (NeoForge 26.1.2.130), the
version All the Mods 11 runs on. It is the same code as `mc26.1.2-v2.0.0-alpha.14`;
what changed is the verdict: the line is now verified and released as stable.
It is still never GitHub's `latest` (that stays the 1.21.1 line), so pin it:

```
curl -fsSL https://github.com/0xnullsect0r/MultiForge/releases/download/mc26.1.2-v2.0.0/multiforge-update.sh | MF_VERSION=mc26.1.2-v2.0.0 JAVA_HOME=/path/to/jdk-25 sh
```

Loading a 1.21.1 world in 26.1.2 upgrades it permanently; the updater refuses
to cross Minecraft versions. Needs Java 25.

### What has been tested

- Every required GameTest (NeoForge's suite and MultiForge's), with every region
  on a worker, in hybrid and in strict mode, in CI on every change.
- The vanilla-parity gate (a fixed-seed world on stock NeoForge and on MultiForge
  at 1 and 4 workers, terrain compared chunk by chunk) in every release nightly,
  plus 40 extra local comparisons on fresh seed worlds: no difference.
- All the Mods 11 **1.0.0** on an 8-core server (Pelican), 40 GB heap, 30
  walking and building protocol bots: boots with no mixin injection failure; no
  crash, no disconnects, no ownership violations, clean saves; GC pauses under
  0.4 s and no full GC; 7.2 TPS with the players spread over six areas. Stock
  NeoForge on the same world and bots was stopped by its watchdog (a 60-second
  tick) before the bots had spread out.

### Known limits

- Players crowded into one area share one region, so one thread does their
  work: about 4 TPS with 30 players in one area on 8 cores (stock NeoForge does
  not survive that load). Spread-out players scale with cores.
- No client debug mod: `multiforge-client` is not ported to 26.1.2.
- Not yet run with real players.

## mc26.1.2-v2.0.0-alpha.14 — Minecraft 26.1.2

**Still alpha. Not for important worlds.** Use it only on a world you can lose.
Loading a 1.21.1 world in 26.1.2 upgrades it permanently. Needs Java 25 and a
pinned release (`MF_VERSION=mc26.1.2-v2.0.0-alpha.14`): `latest` stays on the
1.21.1 line, and this prerelease is never offered to 1.21.1 servers.

Install into a new, empty server directory:

```
curl -fsSL https://github.com/0xnullsect0r/MultiForge/releases/download/mc26.1.2-v2.0.0-alpha.14/multiforge-update.sh | MF_VERSION=mc26.1.2-v2.0.0-alpha.14 JAVA_HOME=/path/to/jdk-25 sh
```

### What changed since alpha.13

- **Player movement allocates less.** The per-move entity-tracking update now
  reuses its buffers and reads each entity section without a stream (#244).

### What has been tested

- All required GameTests pass, with every region on a worker, in hybrid and
  in strict mode.
- All the Mods 11 1.0.0 on an 8-core Pelican server, 40 GB heap, 30 walking,
  building bots over six areas, same world as alpha.13: 7.16 TPS against 6.99,
  9% less work on the server thread. No crash, no disconnects, no ownership
  violations, clean save.

### What has not been tested

- Real players on any modpack, and worlds with real history.
- Upgrading a world from 1.21.1. Do not do this with an alpha.

## mc26.1.2-v2.0.0-alpha.13 — Minecraft 26.1.2

**Still alpha. Not for important worlds.** Use it only on a world you can lose.
Loading a 1.21.1 world in 26.1.2 upgrades it permanently. Needs Java 25 and a
pinned release (`MF_VERSION=mc26.1.2-v2.0.0-alpha.13`): `latest` stays on the
1.21.1 line, and this prerelease is never offered to 1.21.1 servers.

Install into a new, empty server directory:

```
curl -fsSL https://github.com/0xnullsect0r/MultiForge/releases/download/mc26.1.2-v2.0.0-alpha.13/multiforge-update.sh | MF_VERSION=mc26.1.2-v2.0.0-alpha.13 JAVA_HOME=/path/to/jdk-25 sh
```

### What changed since alpha.12

- **Player movement costs the server thread less.** For every move packet the
  server re-checks which nearby entities the player can see, and for each one
  it worked out the entity's tracking range through a fresh passenger stream,
  even for the vast majority that carry no passengers. That case now returns
  the same range directly (#239).

### What has been tested

- All required GameTests pass, with every region on a worker, in hybrid and
  in strict mode.
- All the Mods 11 1.0.0 on an 8-core Pelican server, 40 GB heap, 30 walking,
  building bots spread over six areas: 7.0 TPS against 6.1 on alpha.12 in the
  same world; that work fell from 9.1% to 1.6% of the server thread. No crash,
  no disconnects, no ownership violations, clean save.

### What has not been tested

- Real players on any modpack, and worlds with real history.
- Upgrading a world from 1.21.1. Do not do this with an alpha.

## mc26.1.2-v2.0.0-alpha.12 — Minecraft 26.1.2

**Still alpha. Not for important worlds.** Use it only on a world you can lose.
Loading a 1.21.1 world in 26.1.2 upgrades it permanently. Needs Java 25 and a
pinned release (`MF_VERSION=mc26.1.2-v2.0.0-alpha.12`): `latest` stays on the
1.21.1 line, and this prerelease is never offered to 1.21.1 servers.

Install into a new, empty server directory:

```
curl -fsSL https://github.com/0xnullsect0r/MultiForge/releases/download/mc26.1.2-v2.0.0-alpha.12/multiforge-update.sh | MF_VERSION=mc26.1.2-v2.0.0-alpha.12 JAVA_HOME=/path/to/jdk-25 sh
```

### What changed since alpha.11

- **MFFS force-field projectors no longer stall region ticks.** MFFS posts an
  event for every block set in the world, once per loaded projector, and each
  post made a region wait for the server thread; it was the top such wait on
  All the Mods 11 1.0.0. The event cannot be cancelled and nothing reads its
  result, so it now runs on the server thread after the regions without making
  them wait; each projector still sees every block change before its next tick.

### What has been tested

- All required GameTests pass, with every region on a worker, in hybrid and
  in strict mode.
- alpha.11's tests still stand: All the Mods 11 1.0.0 on an 8-core Pelican
  server with a 40 GB heap and 30 walking, building bots: no crash, no
  disconnects, no ownership violations, clean save.

### What has not been tested

- Real players on any modpack, and worlds with real history.
- Upgrading a world from 1.21.1. Do not do this with an alpha.

## mc26.1.2-v2.0.0-alpha.11 — Minecraft 26.1.2

**Still alpha. Not for important worlds.** Use it only on a world you can lose.
Loading a 1.21.1 world in 26.1.2 upgrades it permanently. Needs Java 25 and a
pinned release (`MF_VERSION=mc26.1.2-v2.0.0-alpha.11`): `latest` stays on the
1.21.1 line, and this prerelease is never offered to 1.21.1 servers.

Install into a new, empty server directory:

```
curl -fsSL https://github.com/0xnullsect0r/MultiForge/releases/download/mc26.1.2-v2.0.0-alpha.11/multiforge-update.sh | MF_VERSION=mc26.1.2-v2.0.0-alpha.11 JAVA_HOME=/path/to/jdk-25 sh
```

### What changed since alpha.10

- **Fewer region waits when effects are applied.** The "can this effect be
  applied" check (`MobEffectEvent$Applicable`) no longer hands off to the
  server thread for the mods whose listeners were audited as region-safe:
  Undergarden, Auroral, Iron's Artifice and Jewelry, Occultism, Reliquary,
  Twilight Forest and Witchery (#224). Other mods' listeners still run on the
  server thread.
- **The nightly keeps the worlds of a failed vanilla-parity run** as an
  artifact, so a rare divergence can be diagnosed (#226).

### What has been tested

- All required GameTests pass, with every region on a worker, in hybrid and
  in strict mode.
- All the Mods 11 **1.0.0** (NeoForge 26.1.2.130) boots with no mixin
  injection failure on alpha.10 and runs at 20 TPS with 4 regions on workers;
  on an 8-core Pelican server with a 40 GB heap and 30 walking, building bots:
  no crash, no disconnects, no ownership violations, clean save.

### What has not been tested

- Real players on any modpack, and worlds with real history.
- Upgrading a world from 1.21.1. Do not do this with an alpha.

## mc26.1.2-v2.0.0-alpha.10 — Minecraft 26.1.2

**Still alpha. Not for important worlds.** Use it only on a world you can lose.
Loading a 1.21.1 world in 26.1.2 upgrades it permanently. Needs Java 25 and a
pinned release (`MF_VERSION=mc26.1.2-v2.0.0-alpha.10`): `latest` stays on the
1.21.1 line, and this prerelease is never offered to 1.21.1 servers.

Install into a new, empty server directory:

```
curl -fsSL https://github.com/0xnullsect0r/MultiForge/releases/download/mc26.1.2-v2.0.0-alpha.10/multiforge-update.sh | MF_VERSION=mc26.1.2-v2.0.0-alpha.10 JAVA_HOME=/path/to/jdk-25 sh
```

### What changed since alpha.9

- **Fewer region waits on All the Mods 11.** Digging and item-attribute
  queries no longer hand off to the server thread for the mods whose listeners
  were audited as region-safe: `PlayerEvent$BreakSpeed` (#217),
  `ItemAttributeModifierEvent` (#220) and `PlayerEvent$HarvestCheck` (#222).
  Other mods' listeners for these events still run on the server thread. With
  30 bots on an 8-core server, ATM 11 went from 7.0 to 8.6 TPS when players
  are spread out (about +22%); players crowded into one area gain little.

### What has been tested

- All required GameTests pass, with every region on a worker, in hybrid and
  in strict mode.
- ATM 11 0.17.0-beta on an 8-core Pelican server with a 40 GB heap and 30
  walking, building protocol bots: no crash, no disconnects, no ownership
  violations, clean save; GC pauses under 0.4 s, no full GC.

### What has not been tested

- Real players on any modpack, and worlds with real history.
- Upgrading a world from 1.21.1. Do not do this with an alpha.

## mc26.1.2-v2.0.0-alpha.9 — Minecraft 26.1.2

**Still alpha. Not for important worlds.** Use it only on a world you can lose.
Loading a 1.21.1 world in 26.1.2 upgrades it permanently. Needs Java 25 and a
pinned release (`MF_VERSION=mc26.1.2-v2.0.0-alpha.9`): `latest` stays on the
1.21.1 line, and this prerelease is never offered to 1.21.1 servers.

Install into a new, empty server directory:

```
curl -fsSL https://github.com/0xnullsect0r/MultiForge/releases/download/mc26.1.2-v2.0.0-alpha.9/multiforge-update.sh | MF_VERSION=mc26.1.2-v2.0.0-alpha.9 JAVA_HOME=/path/to/jdk-25 sh
```

### What changed since alpha.8

- **Lithium's sleeping block entities no longer crash the region tick.** With
  Lithium's `world.block_entity_ticking.sleeping`, a sleeping block-entity
  ticker returns no position; MultiForge passed that to
  `Level.shouldTickBlocksAt` and the region tick crashed with a
  `NullPointerException`. A ticker with no position is now skipped
  (#205, from #202 by ArturGamerHD58).

- **Bench: `-PregionSize` applies to bot swarms too.** It was applied only in
  armor-stand mode, so bot swarms kept 16-chunk sections (#209).

### What has been tested

- All required GameTests pass, with every region on a worker, in hybrid and
  in strict mode, including a new one for a ticker whose position turns null.
- alpha.8's tests still stand: All the Mods 11 0.17.0-beta boots with no mixin
  injection failure and ticks at 20 TPS; ATM 11 on a Pelican panel server
  with 20 walking protocol bots, no crash and no disconnects.

### What has not been tested

- Real players on any modpack, and worlds with real history.
- Upgrading a world from 1.21.1. Do not do this with an alpha.

## mc26.1.2-v2.0.0-alpha.8 — Minecraft 26.1.2

**Still alpha. Not for important worlds.** Use it only on a world you can lose.
Loading a 1.21.1 world in 26.1.2 upgrades it permanently. Needs Java 25 and a
pinned release (`MF_VERSION=mc26.1.2-v2.0.0-alpha.8`): `latest` stays on the
1.21.1 line, and this prerelease is never offered to 1.21.1 servers.

Install into a new, empty server directory:

```
curl -fsSL https://github.com/0xnullsect0r/MultiForge/releases/download/mc26.1.2-v2.0.0-alpha.8/multiforge-update.sh | MF_VERSION=mc26.1.2-v2.0.0-alpha.8 JAVA_HOME=/path/to/jdk-25 sh
```

### What changed since alpha.7

- **Mods that capture Vanilla locals apply again.** MultiForge's patches
  declared new locals (or opened a `synchronized` block) ahead of Vanilla's in
  13 methods, so 27 Vanilla locals sat in other slots and a mixin capturing
  them by position failed with "Critical injection failure". On 1.21.1 this
  crashed Conquest Reforged servers through Radium's
  `entity_movement_tracking` mixin. Every patched method keeps Vanilla's
  locals in their slots now, and the build checks it (`checkMixinTargets`)
  (#193).

- **The modpack egg caps the heap when the server has no memory limit.** Its
  heap is 80% of the container's memory; with the panel's memory at 0 there
  is no limit and the JVM sized the heap from the whole host (432 GB on our
  Pelican node). The egg now adds `-Xmx12G` in that case; set a real limit
  (#195).

### What has been tested

- All required GameTests pass, with every region on a worker, in hybrid and
  in strict mode.
- All the Mods 11 **0.17.0-beta** boots on this build with no mixin injection
  failure and ticks at 20 TPS.
- alpha.7's tests still stand: ATM 11 on a Pelican panel server with 20
  walking protocol bots, no crash and no disconnects.

### What has not been tested

- Real players on any modpack, and worlds with real history.
- Upgrading a world from 1.21.1. Do not do this with an alpha.

## mc26.1.2-v2.0.0-alpha.7 — Minecraft 26.1.2

**Still alpha. Not for important worlds.** Use it only on a world you can lose.
Loading a 1.21.1 world in 26.1.2 upgrades it permanently. Needs Java 25 and a
pinned release (`MF_VERSION=mc26.1.2-v2.0.0-alpha.7`): `latest` stays on the
1.21.1 line, and this prerelease is never offered to 1.21.1 servers.

Install into a new, empty server directory:

```
curl -fsSL https://github.com/0xnullsect0r/MultiForge/releases/download/mc26.1.2-v2.0.0-alpha.7/multiforge-update.sh | MF_VERSION=mc26.1.2-v2.0.0-alpha.7 JAVA_HOME=/path/to/jdk-25 sh
```

### What changed since alpha.6

- **Player movement costs the server thread less.** Every move packet updates
  entity tracking for the entities near the player; MultiForge looked up each
  chunk in view separately (625 at view distance 10) and now does one range
  lookup per section column. On an 8-core Pelican server running All the Mods
  11 with 20 walking players this had been 39% of the server thread, and
  feeding multi-second stalls; on a 40-player swarm the time there fell 42%
  (#184).
- **Fewer worker waits when entities are built.** Curios' `EntityConstructing`
  listener (CuriosCommonEvents in Curios 15) only touches the new entity and
  now runs on the region (#181).
- **A mod's thread-unsafe collection no longer crashes world generation.**
  MFFS's spawn check iterates its frequency grid while another thread changes
  it; with walking players in All the Mods 10 that crashed the server with
  "Exception generating new chunk", on stock NeoForge too. An event listener
  that throws `ConcurrentModificationException` is now run again, and skipped
  for that event with an `event.listener-cme` warning if it keeps failing
  (#188).
- **The updater repoints Pelican's `unix_args.txt`.** The modpack egg starts
  the server through a `unix_args.txt` symlink in the server root; after an
  update or rollback it pointed at the parked version and the server would not
  start (#180).
- **Bench:** `externalSwarm` points protocol bots at a server the bench does
  not own, such as a panel-hosted test server (#182).

### What has been tested

- All 283 required GameTests pass, with every region on a worker, in hybrid
  and in strict mode.
- All the Mods 11 **0.17.0-beta** on a Pelican panel server (8 cores, Wings,
  modpack egg): boots, 20 protocol bots join through NeoForge negotiation,
  walk, place and break blocks. World generation runs at stock NeoForge's
  speed (Chunky, same pack and seed, 8 CPUs: 40.0 vs 39.3 chunks/s).
- The alpha.6 soak (All the Mods 11 0.17.0-beta, 16 bots, 90 minutes, 20.0
  TPS, no ownership violation) still stands.

### What has not been tested

- Real players on any modpack, and worlds with real history.
- Upgrading a world from 1.21.1. Do not do this with an alpha.

## mc26.1.2-v2.0.0-alpha.6 — Minecraft 26.1.2

**Still alpha. Not for important worlds.** Use it only on a world you can lose.
Loading a 1.21.1 world in 26.1.2 upgrades it permanently. Needs Java 25 and a
pinned release (`MF_VERSION=mc26.1.2-v2.0.0-alpha.6`): `latest` stays on the
1.21.1 line, and this prerelease is never offered to 1.21.1 servers.

Install into a new, empty server directory:

```
curl -fsSL https://github.com/0xnullsect0r/MultiForge/releases/download/mc26.1.2-v2.0.0-alpha.6/multiforge-update.sh | MF_VERSION=mc26.1.2-v2.0.0-alpha.6 JAVA_HOME=/path/to/jdk-25 sh
```

### What changed since alpha.5

- **Busy regions stay on worker threads.** A region whose serial-lane
  hand-offs cost more than `serialLaneHotWaitMs` used to move to the server
  thread whatever its own work, piling its whole tick onto the thread every
  region and the level share. It now moves only when its hand-offs cost more
  than its own tick, and goes back when they fall under half of it. On the
  1.21.1 line (v1.14.1) this took an All the Mods 10 soak's server thread from
  43% to 29% of CPU (#175).
- **Diagnostics:** `-Dmultiforge.violations.stacks=true` attaches the calling
  stack to each logged ownership warning, to find which mod reached the site
  (#175).
- **Bench:** modded-block churn uses only placeable blocks and clears each slot
  first, `-PmaxTickTime`, and `console` boots a modpack for stock comparisons
  (#163, #165, #167).

### What has been tested

- All 283 required GameTests pass, with every region on a worker, in hybrid
  and in strict mode.
- All the Mods 11 **0.17.0-beta** (310 mods), 16 protocol bots in 16 separate
  regions with a random modded block set beside each bot every second, 90
  minutes: 20.0 TPS, 20.8 ms mean tick (p99 34.7 ms), 3 region overruns,
  79,775 modded blocks set, 16/16 bots connected throughout, no ownership
  violation, no crash, clean stop.

### What has not been tested

- Real players on any modpack, and worlds with real history.
- Upgrading a world from 1.21.1. Do not do this with an alpha.

## mc26.1.2-v2.0.0-alpha.5 — Minecraft 26.1.2

**Still alpha. Not for important worlds.** Use it only on a world you can lose.
Loading a 1.21.1 world in 26.1.2 upgrades it permanently. Needs Java 25 and a
pinned release (`MF_VERSION=mc26.1.2-v2.0.0-alpha.5`): `latest` stays on the
1.21.1 line, and this prerelease is never offered to 1.21.1 servers.

Install into a new, empty server directory:

```
curl -fsSL https://github.com/0xnullsect0r/MultiForge/releases/download/mc26.1.2-v2.0.0-alpha.5/multiforge-update.sh | MF_VERSION=mc26.1.2-v2.0.0-alpha.5 JAVA_HOME=/path/to/jdk-25 sh
```

### What changed since alpha.4

- **Packs with Mo' Red (ATM 11) tick much faster under block changes.** alpha.4 ran Ex
  Machina's listeners on the serial lane, so every block change on a region
  worker waited for the server thread; under a 12-region ATM 11 swarm that was
  half of all serial-lane traffic. A new mod classification, `deferred`
  (`config/multiforge-mods.toml` or a mod's `multiforge_safety` property), runs
  such listeners on the server thread after the level's regions without making
  the worker wait. It is for listeners that only record what happened and never
  cancel an event or set its result; Ex Machina is now `deferred` by default.
  Same workload: mean tick 36.5 → 19.7 ms, p99 75.6 → 25.4 ms, serial-lane
  hand-offs 639k → 176k, region overruns 6 → 0 (#152).
- **Entities discarded during world generation are removed in place**, as on
  stock, instead of being handed to the server thread with an
  `[Entity.remove] off-thread mutation attempt` warning (#145).
- **Bench:** `-PmodBlocks=true` keeps a modpack's own blocks appearing around
  the swarm's bots so the pack's block entities tick in many regions, and
  `-Pwalk=false` keeps far-apart bots in separate regions (#151).

### What has been tested

- All 283 required GameTests pass, with every region on a worker, in hybrid
  and in strict mode.
- ATM 11 0.16.0-beta, 12 bots in 12 separate regions, a random modded block
  set beside every bot each second (6,167 in ten minutes): no crash, no
  ownership violation, no region overrun, 19.7 ms mean tick.

### What has not been tested

- Real players on any modpack, long runs, and worlds with real history.
- Upgrading a world from 1.21.1. Do not do this with an alpha.

## mc26.1.2-v2.0.0-alpha.4 — Minecraft 26.1.2

**Still alpha. Not for important worlds.** Use it only on a world you can lose.
Loading a 1.21.1 world in 26.1.2 upgrades it permanently. Needs Java 25 and a
pinned release (`MF_VERSION=mc26.1.2-v2.0.0-alpha.4`): `latest` stays on the
1.21.1 line, and this prerelease is never offered to 1.21.1 servers.

Install into a new, empty server directory:

```
curl -fsSL https://github.com/0xnullsect0r/MultiForge/releases/download/mc26.1.2-v2.0.0-alpha.4/multiforge-update.sh | MF_VERSION=mc26.1.2-v2.0.0-alpha.4 JAVA_HOME=/path/to/jdk-25 sh
```

### What changed since alpha.3

- **ATM 11 no longer stops on Ex Machina (Mo' Red).** Its `NeighborNotifyEvent`
  and `VanillaGameEvent` listeners add to one server-wide map; on parallel
  region workers that threw `ConcurrentModificationException` and stopped the
  server with "Exception ticking world" a few minutes into a 30-player run.
  MultiForge now classifies `exmachina` as `legacy` by default, so its
  listeners run on the serial lane; `config/multiforge-mods.toml` can override
  it (#139).
- **Block entities from the 1.21.1 line's fixes** (#136): `onLoad` runs before a
  block entity's first region tick, even for a chunk that loaded after the
  tick's `onLoad` pass; a modded block entity's first tick runs on the server
  thread; and every tick of a block entity in
  `-Dmultiforge.serialBlockEntityPackages` (default `mekanism.`) runs on the
  server thread, so Mekanism multiblocks cannot corrupt their shared queue.
- **Panels behind PROXY protocol** (#137): a loopback status ping without a
  PROXY header is answered; anything else from loopback without a header is
  still closed.
- **Bench:** protocol bots join modded servers (they drop packets naming
  modded registry entries instead of disconnecting, #138), and the harness's
  RCON timeout is configurable (`-PrconTimeout`, #141), a failed run no longer
  leaves its server JVM running (#142), and the parity gate writes every
  chunk's end state before comparing (#137).

### What has been tested

- All 282 required GameTests pass, with every region on a worker, in hybrid
  and in strict mode.
- ATM 11 0.16.0-beta with 30 protocol bots walking, placing and breaking
  blocks for ten minutes (spread 512, view distance 6): all 30 stayed
  connected, no crash, 11.9 TPS (74 ms mean tick) on this build against
  10.3 TPS (82 ms) on stock NeoForge 26.1.2.130 on the same machine. The bots
  formed one region, so this shows stability, not parallel speed-up. Before
  the Ex Machina fix this crashed MultiForge within five minutes.

### What has not been tested

- Real players on any modpack, long runs, and worlds with real history.
- Upgrading a world from 1.21.1. Do not do this with an alpha.

## mc26.1.2-v2.0.0-alpha.3 — Minecraft 26.1.2

**Still alpha. Not for important worlds.** Use it only on a world you can lose.
Loading a 1.21.1 world in 26.1.2 upgrades it permanently. Needs Java 25 and a
pinned release (`MF_VERSION=mc26.1.2-v2.0.0-alpha.3`): `latest` stays on the
1.21.1 line, and this prerelease is never offered to 1.21.1 servers.

Install into a new, empty server directory:

```
curl -fsSL https://github.com/0xnullsect0r/MultiForge/releases/download/mc26.1.2-v2.0.0-alpha.3/multiforge-update.sh | MF_VERSION=mc26.1.2-v2.0.0-alpha.3 JAVA_HOME=/path/to/jdk-25 sh
```

### What changed since alpha.2

- **Strict mode no longer stops on heavy-but-legal ticks.** In
  `mode = "strict"` the region watchdog threw at the 500 ms warning threshold,
  and the tick barrier threw for any region past the 500 ms dispatch deadline,
  so a chunk-generation burst could stop the server. Both now warn at 500 ms
  and throw only past the strict fatal bar (10 s,
  `-Dmultiforge.watchdog.strict-fatal-ms`), judged on the region's own tick
  with designed waits left out. Ported from the 1.21.1 line's v1.12.7 and
  v1.12.9 (#124).
- **A Pelican egg for modpacks on 26.1** (`pelican-egg-modpack.json` in the
  repository, not a release asset). It installs a modpack's server files on
  top of a pinned `mc26.1.2` MultiForge release, and stages the pack download
  on the server volume, since Wings mounts `/tmp` as a 100 MiB tmpfs in
  install containers (#111).

### What has been tested

- All required GameTests pass, with every region on a worker, in hybrid and
  in strict mode.
- The modpack egg installed ATM 11 0.16.0-beta on alpha.2 on a real Pelican
  node, and the server booted.

### What has not been tested

- Real players on any modpack, long runs, and worlds with real history.
- Upgrading a world from 1.21.1. Do not do this with an alpha.

## mc26.1.2-v2.0.0-alpha.2 — Minecraft 26.1.2

**Still alpha. Not for important worlds.** Use it only on a world you can lose.
Loading a 1.21.1 world in 26.1.2 upgrades it permanently. Needs Java 25 and a
pinned release (`MF_VERSION=mc26.1.2-v2.0.0-alpha.2`): `latest` stays on the
1.21.1 line, and this prerelease is never offered to 1.21.1 servers.

Install into a new, empty server directory:

```
curl -fsSL https://github.com/0xnullsect0r/MultiForge/releases/download/mc26.1.2-v2.0.0-alpha.2/multiforge-update.sh | MF_VERSION=mc26.1.2-v2.0.0-alpha.2 JAVA_HOME=/path/to/jdk-25 sh
```

### What changed since alpha.1

- **The client debug mod is back.** `multiforge-client` now installs on a
  26.1 client and ships in this release: the F3 overlay, region-border
  renderer, MSPT heatmap, region pins and the violation panel, with the same
  `multiforge:debug/v1` wire protocol and the same F6 toggle as on 1.21.1.
  The in-world overlays draw through 26.1's gizmo renderer, so they look
  slightly different (slimmer lines, engine-drawn labels) but show the same
  data.
- **The fork is now NeoForge 26.1.2.130** — the build All the Mods 11
  0.16.0-beta ships. All 275 required GameTests pass on the new base.

### What has been tested

- **ATM 11 0.16.0-beta** (305 mods) boots on this build and holds 20 TPS for
  ten minutes with thirty spread players' worth of loaded entities and no
  MultiForge error beyond a handful of first-load listener notices. **No real
  player has joined it**, so gameplay with this pack is untested.
- All 275 required GameTests pass, with every region on a worker, in hybrid
  and in strict mode.
- A server installed from the locally built installer boots to `Done` without
  a mod pack. The updater installs, updates from stock NeoForge 26.1.2.129,
  rolls back and forward, and refuses to move a server between 1.21.1 and
  26.x.

### What has not been tested

- Real players on any modpack, long runs, and worlds with real history.
- Upgrading a world from 1.21.1. Do not do this with an alpha.

## mc26.1.2-v2.0.0-alpha.1 — Minecraft 26.1.2

**Alpha. Not for important worlds.** Use it only on a world you can lose. Loading
a 1.21.1 world in 26.1.2 upgrades it permanently. Needs Java 25 and a pinned
release (`MF_VERSION=mc26.1.2-v2.0.0-alpha.1`): `latest` stays on the 1.21.1 line,
and this prerelease is never offered to 1.21.1 servers.

Install into a new, empty server directory:

```
curl -fsSL https://github.com/0xnullsect0r/MultiForge/releases/download/mc26.1.2-v2.0.0-alpha.1/multiforge-update.sh | MF_VERSION=mc26.1.2-v2.0.0-alpha.1 JAVA_HOME=/path/to/jdk-25 sh
```

### Known gaps

- **No client debug mod.** `multiforge-client` is not ported to 26.1.2, so there
  is no `multiforge-client.jar`, F3 overlay, chunk-border renderer, MSPT heatmap
  or region-pin selection. Servers and normal clients are unaffected.

### What has been tested

- **ATM 11 0.15.0-beta** booted privately on this build and ran 10 idle minutes
  at 20 TPS with two regions and no MultiForge-only errors. **No real player has
  joined it**, so gameplay with this pack is untested.
- All 272 required GameTests pass, with every region on a worker, in hybrid and
  in strict mode.
- A server installed from the locally built installer boots to `Done` without a
  mod pack. The updater installs, updates from stock NeoForge 26.1.2.129, rolls
  back and forward, and refuses to move a server between 1.21.1 and 26.x.

### What has not been tested

- Real players on any modpack, long runs, and worlds with real history.
- Upgrading a world from 1.21.1. Do not do this with an alpha.

### Updating

- **Updates stay on the server's own Minecraft version.** A pinned tag for another
  version is refused before anything is downloaded.

### Changing an entity in another region

A block entity can act on a player or mob that another region is ticking. These
calls are now safe, and what the caller sees is:

- **Attributes:** applied at once, with Vanilla's results.
- **Effects, health, XP, food, equipment:** applied after the current tick.
- **Damage:** applied after the tick. The caller gets `true`, or `false` if the
  target is gone or immune; armor or an event may still reduce or cancel it.
- **Adding to an inventory:** the caller's stack is emptied and the call returns
  `true`. Whatever does not fit drops at the player.
- **Taking from an inventory:** nothing is taken and the caller gets an empty
  result, because the real result cannot be known without risking a duplicate.

## v1.12.0 — PROXY protocol, and updates that cannot change your Minecraft version

**Upgrade if you run MultiForge behind a TCP router or proxy.** Nothing changes
unless you turn the new setting on.

### Networking

- **Real player IPs behind a proxy.** With `[network] proxyProtocol = true`,
  MultiForge reads a HAProxy PROXY protocol v1 or v2 header, so logins, IP bans
  and `/ban-ip` see the player's address instead of the proxy's. This lets
  several servers share one port behind `mc-router`.
- **Only your proxy can use it.** `trustedProxies` lists its IPs or CIDR blocks.
  Any other peer is closed before a byte is read, so a client cannot forge an
  address or bypass the proxy. An invalid setting stops the server at startup.
  With the setting on, direct connections stop working, including panels that
  ping the server directly for player counts.
- **IPv6 IP bans now match.** Vanilla cut the address at its first `:`, so a
  banned IPv6 player was never actually blocked.

### Updates

- **The updater and the replacement zip refuse to change Minecraft version.**
  Loading a world in a newer version upgrades it permanently and a modpack's
  mods only load on their own version, so the check runs before anything is
  changed. `MF_ALLOW_MINECRAFT_CHANGE=1` allows a deliberate migration.

### Dependencies

- Adds `io.netty:netty-codec-haproxy` 4.1.97.Final (Apache-2.0, about 38 KB),
  matching the Netty version Minecraft ships.

## v1.11.3 — natural spawning respects mob caps with Cupboard installed

**Upgrade if your server runs Cupboard** (All the Mods 10 does). Without this
fix, natural spawning can pile up thousands of mobs and stall the server.

### Spawning

- **Mobs spawned on region workers no longer bypass the mob caps.** Cupboard
  holds back entities added from any thread without `server` in its name, and
  releases them on a later add from the server thread. Region workers were
  named `multiforge-tick-N`, so their spawns waited in that queue where no mob
  cap could count them, and spawning kept going. Workers are now named
  `multiforge-tick-N-server`, and their adds reach the world immediately.
  Mobs that already piled up stay in the world until they despawn or are
  removed.

### Client debug mod

- **Loads on NeoForge 21.1.234 and newer 21.1.x clients.** It required 21.1.251,
  which crashed modpacks pinned to an older NeoForge at startup even though the
  mod compiles against 21.1.234.

## v1.11.2 — scheduler fairness, honest MSPT numbers, scanner that sees the usual shapes

A follow-up round from the v1.11.1 audit: smaller correctness fixes, no
known crash paths. **Upgrade at your leisure; nothing here blocks a
running v1.11.1 server.**

### Scheduler

- **A region queued behind a slow one is no longer reported as overrunning
  its deadline.** A worker region's own time is measured from when its tick
  actually starts, not from the batch start — the second region sharing a
  busy worker used to be charged for the wait.
- **Region splits no longer double-count tick time.** Splitting a region
  seeded each new region with the *original* window and left the source at
  full value, so after a split the world's total MSPT read about 1.5× (and
  a three-way split ~1.75×) for five seconds. Splits now conserve the
  seeded history; the heatmap and `region list` stay honest through peels.

### Events (for mod authors)

- Method references registered with `addListener(this::handler)` can now
  declare `@DispatchDomain`/`@Ordering`: cast the reference to
  `net.multiforge.api.event.EventConsumer` and MultiForge reads the
  annotations off the referenced method, exactly as it does for
  `@SubscribeEvent`. A plain `Consumer` reference cannot be introspected on
  modern JVMs, so uncast references keep the old (serial-lane) behaviour.

### Scanner (`/multiforge certify`)

- R02 (`off-thread-Level.setBlock`) now recognises receivers typed as
  `ServerLevel`, `ClientLevel` or a mod-defined `Level` subclass — the
  common shapes it previously missed entirely — and no longer flags helpers
  called from a lambda handed to `enqueueWork`/`execute`.
- R08 (`off-thread-BlockEntity.setChanged`) gained the same family: a mod
  block entity's own `setChanged()` is seen through the subclass receiver,
  Vanilla `serverTick`/`tick` callbacks are exempt, and scheduler-handed
  lambda helpers no longer fire.
- R04 (`unsync-static-mutation`) now flags static writes from the
  worker-side game callbacks too (`serverTick`, entity `tick`/`aiStep`/
  `baseTick`/`die`/`hurt`, random ticks, neighbour updates) — those run on
  region workers like any tick handler.

### Internal

- The GameTest harness's mock players are written from the server thread
  only (the strict-mode suite hung intermittently when the diagnostics
  heartbeat and region workers raced the server thread on a mock
  connection's in-memory channel).
- CI: Gradle actions refreshed; the nightly's updater test accepts a
  same-version update (the first nightly after a release ships found the
  latest release equal to the tree under test).

## v1.11.1 — command blocks, block-entity races, and gates that test the parallel path

A full audit of v1.11.0 found two bugs that can take a server down, a set of
smaller races around the tick barrier, and verification that mostly ran on
one thread. **Upgrade if you use command blocks, datapack functions, or mods
that run commands (KubeJS, quest rewards).**

### Crashes and corruption fixed

- **A command block crashed a small server.** A level with one region (the
  default for a small world), a busy ("hot") region and the global region tick
  on the server thread, under their region's token. Commands, functions and
  teleports started there were "deferred to the server thread" — the thread
  they were on, which ran them at once and deferred them again until the stack
  overflowed. A repeating command block crash-looped the server on every
  start. The same applied to a write into a chunk that loaded mid-tick. Such
  code now runs inline, as in Vanilla: nothing else runs at that moment.
- **Block entities could stop ticking, tick twice, or crash the server.** While
  a worker waited for a chunk load, the server thread ran pending chunk
  promotions for every level and added their block entities to whichever
  region's list the chunk's section mapped to — a list that region's worker
  could be compacting at that moment. Only a region's own tick adds to its
  list now; everything else waits for the next server-thread pass.
- **The tick barrier no longer ends early.** An error thrown by a main-thread
  task during the barrier (a chunk promotion) ended the barrier while workers
  still ran, and the crash save that followed ran concurrently with them. The
  barrier now waits for every worker first.
- **`executeBlocking` on a region worker hung the server** (Vanilla's
  `disconnect` uses it, so does a mod kicking a player from entity code). It
  runs on the serial lane now. A worker joining a chunk future through a path
  nobody counted no longer stalls the barrier until the watchdog fires.
- **The server's profiler** (`/debug start`, `/perf start`) was pushed and
  popped from every region worker at once; workers now leave it alone.

### Behaviour

- **Command blocks on region workers** defer their whole tick with the command,
  so conditional chains and comparator output see the command's own result
  (they used to read 0).
- A mob going through a portal from a worker is no longer reported as a
  cross-region write (and no longer lost in strict mode).
- A block event for a position in another region runs on that region.
- A block entity placed during a region's tick runs NeoForge's `onLoad`
  before its first tick.
- Each region runs scheduled ticks, then random ticks and spawning, then block
  events — Vanilla's order (random ticks used to run first).
- A write rerouted to a region whose last chunk then unloaded is applied on
  the server thread instead of being dropped. A rerouted write that throws is
  reported like the same write made inline.
- NeoForge's `ForcedChunkManager` on a worker is deferred whole to the server
  thread (its saved records were written from the worker).
- Chunks becoming ready to send to players are held to the barrier.
- **Events:** registering the same object twice no longer fires its listeners
  twice (NeoForge ignores the repeat; MultiForge did not), and
  `-Dmultiforge.event-dispatch=off` is a real rollback to NeoForge's bus. A
  deferred listener that throws is logged with where it threw.
- A rerouted `addWithUUID` (and the other paths into `ServerLevel.addEntity`)
  returns what Vanilla would have, like `addFreshEntity`; it returned `false`.
- Global-region work (`ServerDomains.global()`) is no longer treated as a
  cross-region move, so its teleports run at once instead of after the barrier.

### Config and commands

- `multiforge-server.toml` is validated: unknown keys are logged, out-of-range
  values clamped with a warning, and a value of the wrong type stops the server
  with one line naming the key. A bad `region.size` used to leave a world with
  no regions on `config reload`.
- **Region size is at least 8 chunks.** Below that, the gap between regions is
  shorter than mob follow ranges, villager searches and explosions.
- **`/multiforge` subcommands that change state need permission level 3**
  (config changes, region size/pin/unpin, entity heals, certify, clearing
  counters); level 2, which command blocks and functions run at, may only
  read. Topology commands are refused from inside a region tick, and certify
  runs one at a time.

### Install and update

- **Every launcher refuses the wrong JDK.** The installer's own `run.sh` and
  `run.bat` check for Java 21; before, every update replaced the checked
  launcher with NeoForge's bare `java`. `java -jar server.jar` (NeoForged's
  server starter, which reads `run.sh`) keeps working: the release build boots
  the installed server through it (`:neoforge:testProductionServer`).
- **Pelican egg:** pinned versions downloaded nothing (the URL never matched a
  release), the install container had no Java, it offered Java 22 and 25, and
  it accepted the EULA for you. Fixed, and it checks the installer against
  `SHA256SUMS`.
- **Updater:** a missing `SHA256SUMS` is fatal; `--rollback` works without Java
  and keeps `server.jar`; the printed start command names the checked JDK.
  Releases are published as drafts until every asset is attached.
- The converter backs up the original launcher only once.

### Debug client

- The client mod is client-only (`dist = CLIENT`) and no longer carries
  MultiForge's runtime classes, which clashed with the server's. It requires
  Minecraft 1.21.1 and NeoForge 21.1.251+.
- Overlays follow a player after death or leaving the End; a client newer than
  the server is served instead of refused.
- The region list's `owned=` shows how many entities the region's last tick
  ran; it was always 0.
- **Debug clients older than v1.9.0 receive nothing from a v1.9+ server**
  (they refuse its protocol 4). Update the client with the server; the
  v1.8.0 note that "clients from v1.4.0 on keep working" was wrong.

### Verification

- The GameTest server ticks every region on a worker
  (`multiforge.inlineSingleRegion=false`), and a placement test fails if it
  did not; before, most region-tick tests passed with every region on the
  server thread. New tests cover command blocks, `executeBlocking`, portal
  crossings and the fixes above. CI also runs the suite in strict mode.
- The nightly strict swarm spreads its bots so regions tick on workers, and
  fails if none did, if it could not read the probes, or if strict mode was
  not on. The nightly also runs the stress checks and the updater test.
- The release job checks the tag matches the version, boots a server
  installed from the built installer, and checks the installer embeds the
  runtime.
- **What the parity gate compares** is now stated plainly, and it compares
  more: block states, biomes, heightmaps, pending block and fluid ticks, and
  the id and position of every block entity, in 196 full chunks, with entities
  removed and random ticks, spawning, activation range and the push cap off.
  It is not a byte-identical world save.
- Unit tests cover the host's real chunk-ownership lookups (before, only a
  stub), including chunks loaded mid-tick and unloads, and the regionizer
  property test now runs at the region sizes servers use, anywhere up to the
  world border.

### Housekeeping

- Removed dead code: `RegionizedData` and `DomainAssertions` (no production
  callers; `-Dmultiforge.assert` did nothing) and `scripts/install.sh`, which
  accepted the Minecraft EULA for you; `multiforge-update.sh` does fresh
  installs.
- The OTLP exporter (`-Dmultiforge.otel.endpoint`, off unless set) logs a
  failing collector once, and its recovery, instead of a stderr line every
  10 seconds.
- The fork's `licenseCheck` holds `net/multiforge/**` to MultiForge's GPL-3.0
  header; build scripts carry it too. Both Gradle wrappers pin their
  distribution's SHA-256.

## v1.11.0 — no more limbo mobs, and a mob crowd no longer stops the server

- **Upgrading from v1.10: back up the world, then run `/multiforge entities audit` and `/multiforge entities audit heal`.** Entity activation range is new and on by default, and it changes distant mob farms (see below). Steps and kill switches: `docs/install.md#upgrading-to-v1110`.
- **Entities no longer fall into limbo.** In `hybrid` mode, a chunk promotion or demotion that the server thread ran while region workers were moving entities could leave an entity known but never ticked. Such an entity never moved, never counted toward mob caps and never despawned, and it was saved and reloaded like a normal mob. On a busy ATM10 server thousands of water mobs piled up at a force-loaded base until their pushing took about 1 s per tick and the server was stopped. Entity-visibility changes are now held back while workers run and replayed in order at the barrier (`entities.deferVisibility`). A worker's chunk-ticket change (`addRegionTicket`, `removeRegionTicket`, `setChunkForced`) is deferred to the server thread and applies one tick later. In a 240 s stress run (2,400 chunk loads from workers, 1,371 ticket toggles, 319 deferrals) every census gap stayed 0 and nothing needed healing.
- **`/multiforge entities [world] [top N | region <id> | audit [heal]]`** counts entities per world, type and region, finds limbo entities, and heals them by re-applying their missing visibility changes. The server audits and heals every world every minute on its own (probe `entity.limbo.healed`, `-Dmultiforge.entities.autoHeal=false` to only warn), so a damaged world recovers: revived mobs tick, count and despawn again.
- **Entity activation range and a push cap (behaviour change, on by default).** A mob further than its range from every player runs its full tick once every 20 ticks and otherwise only ages. The ranges are 32 blocks; 48 for raiders; 16 for water and ambient mobs. Despawning and growing up keep Vanilla's pace. Non-mobs (items, projectiles, minecarts, Create contraptions), bosses, and busy mobs always tick: targeting, ridden, leashed, hurt, in love, falling or in water. A living entity pushes at most 8 others per tick; cramming damage is unchanged. On a crowd of 15,000 squid, glow squid and cod next to one player, server MSPT went from 915 ms (955 ms in `mode = off`) to 49.9 ms (18.4 TPS); v1.10.0 and stock NeoForge were stopped by the watchdog. At 5,000 mobs it went from about 100 ms to 8.9 ms. Far-away farms, breeders and villagers run slower. Exempt them with `activationExempt` or the `#multiforge:activation_exempt` tag, or turn it off with `activation = false` (`docs/compatibility.md` §3.1). Mode `off` and the parity gate run without either.
- **Slow ticks are no longer mistaken for a hang.** Vanilla's watchdog read the lag a server builds up over steady slow ticks as one hung tick, and stopped a server at about 1 s per tick after a minute. It now measures from the start of the tick in progress. 120 ticks of 1 s survive; a 70 s tick is still stopped at 60 s. From 10 s into a stalled tick, and every 5 s after, the log gets the stacks of the server thread and of every busy region, tagged with region and phase (`-Dmultiforge.hangReport=false` turns this off).
- **Mob caps match Vanilla's.** Regions counted about 200 spawnable chunks around a player instead of Vanilla's 17×17 square (289), so every cap was about 0.69× Vanilla's. A lone player's region now gets exactly Vanilla's cap, and overlapping players are counted once.
- **Less overhead everywhere.** Entity queries on the server thread skip the storage lock and the copy while no worker runs (`perf.lockFreeOutsidePhase`); this covers `mode = off`, a single region and every hot region. On workers, queries allocate nothing. Other changes:
  - region lookups allocate nothing;
  - scheduled ticks visit only chunks with ticks due;
  - block entities tick without a per-tick copy;
  - a block change re-paths only its region's navigating mobs;
  - probe counters and event deferral skip map lookups;
  - each worker caches its last four chunk reads (`perf.workerChunkCache`);
  - the slowest regions are submitted first.
- `/multiforge region list` shows p99 tick time; `chunkmap.tick.*` probes time the entity tracker and chunk unloading.
- Immersive Engineering's `ServerLevel.sendBlockUpdated` mixin applies again (a development build broke it; no release shipped with it).
- **Verification.** The vanilla-parity gate (block states and biomes of 196 full chunks; see v1.11.1) matches stock NeoForge at 1 and 4 workers. Scenarios x1–x4 pass. The GameTests pass in `hybrid` and `strict`: 191/191 required, where `testFeatureGating` is an upstream failure in every mode. New keys and kill switches: `docs/perf-tuning.md#kill-switches`.

## v1.10.0 — a busy modded base runs on a worker again

- **Mods' own per-entity events leave the serial lane.** On an ATM10 server a busy base still ticked on the server thread, with no parallelism, because mods define movement events of their own and post them for every entity, every tick: Relics' `FluidCollisionEvent`, `LivingSlippingEvent` and `EntityBlockSpeedFactorEvent`, Expandability's `LivingFluidCollisionEvent`, Lionfish API's `StandOnFluidEvent` — about 4,000 serial-lane posts per tick. They now run on the owning region, but only for the listeners whose bytecode was read (Relics, Reliquified Artifacts, Artifacts, Cataclysm, in the pack's versions). A listener of another class — another mod, or one a mod update added — keeps the serial lane and is logged once. On the ATM10 bench with 16-chunk regions the busy base now ticks on a worker (it was on the server thread), average tick time fell from 47.5 to 40.9 ms and serial-lane posts from ~4,700 to ~8 per tick.
- **Fire-and-forget events are deferred.** XyCraft posts `ItemEntityTickEvent` for every item entity, every tick, and its collector reads a per-level map and can insert into a collector in another region, so it must not run on a region. A region worker now leaves such an event for the server thread without waiting; it runs after that level's regions finished ticking, when no region runs, and is dropped if its entity was removed meanwhile. Only events nobody reads back and that cannot be cancelled are deferred. `[events] "<class>" = "deferred"` in `config/multiforge-mods.toml` defers another.
- **Listeners that ask which thread they run on stay on the serial lane.** At server start MultiForge reads listener bytecode; a listener that calls `isSameThread` or `getRunningThread` would silently change what it does on a region, so it keeps the lane (Modern Industrialization's chunk listeners on the ATM10 bench). An audited listener that starts writing a static field after a mod update does too. Each is logged once (`event.affinity.pinned`).
- `docs/events.md` lists the audited and deferred events and notes that the serial lane runs while other regions tick, so it does not protect state region code also touches.

## v1.9.0 — the heatmap shows where the cost is

- **Check your region size.** A server with `region.size = 7` (128×128-chunk sections) merges areas up to about 4000 blocks apart into one region, because sections merge with all eight neighbours, diagonals included. A player in the wilderness then shares a region, a thread and a tick cost with a base thousands of blocks away. The default is 4 (16 chunks). Run `/multiforge region size 16` to go back to it; `/multiforge region size` with no argument now shows the current size, and sizes above 32 chunks warn (still applied). The updater never changes your config.
- **The heatmap colours each chunk by its own cost.** It painted every chunk of a region with the region's whole tick time, so a force-loaded base made the wilderness around a distant player red. The server now times each entity, block entity, scheduled tick and chunk tick against its chunk (about 50 ns per timed unit, only while someone watches the heatmap or `/multiforge chunkcost on`), and the client colours per chunk: green under 0.1 ms, yellow under 1 ms, red at 5 ms and above. The HUD shows the region under you and its p50/p95. Older debug clients still get region averages. On the ATM10 bench, an empty area in the same region as a 45 ms/tick busy area now reads 0.011 ms/tick.
- **Region time means the same thing wherever a region ticks.** On a worker thread, serial-lane listeners' run time was left out as waiting; on the server thread it counted. A region's heat jumped when it moved between them. Now only the hand-off itself is left out, in both places.
- **A region moves to the server thread on cost, not a post count.** It goes when serial-lane hand-offs cost it more than 5 ms per tick for 20 ticks (`serialLaneHotWaitMs` in `[tick]`), and comes back after 200 quiet ticks. `serialLaneInlineThreshold = 0` in an older config still turns this off; other old values are ignored and the file is not rewritten.
- **Fewer events go through the serial lane.** `EntityInvulnerabilityCheckEvent`, `LevelEvent.PotentialSpawns` and `GetEnchantmentLevelEvent` run on the owning region; every listener for them in ATM10's 464 mods was checked for shared state. `LivingHealEvent` stays serial: two Relics items skip their effect off the server thread.
- A region that splits or merges keeps its tick-time history, so its heat no longer drops to nothing at a section edge.
- `/multiforge region list` shows each region's p50/p95 tick time; `tickstats` adds `mean10m` and a legend (its `mean` covers everything since boot); `/multiforge chunkcost on|off|report` reads per-chunk cost without a client.
- Mekanism's "Failed to load chunk for searcher cache" is not MultiForge's: the Digital Miner asks on the server thread, which MultiForge does not change (`docs/compatibility.md`).

## v1.8.1 — the heatmap is green in empty wilderness again

- A region ticked on the server thread (a lone region, new in v1.8.0) counted chunk loading and terrain generation as its own tick time, so exploring painted the whole heatmap orange. That wait is now left out, as it is on a worker thread (probe `region.main-thread-chunk-load.inline`).

## v1.8.0 — no more serial-lane stall, one-line updates

- **The serial-lane stall is fixed.** On a large modpack, once a player's area ran on a worker thread, every event with a listener not marked region-safe was handed to the server thread one listener at a time, about 27,000 round trips per tick, and the server fell to about 9 TPS. Now:
  - an event goes to the serial lane once, not once per listener (`-Dmultiforge.event-dispatch.batch=off` restores the old behaviour);
  - a level with a single region ticks it on the server thread, where nothing needs handing off, and a region posting more than 2000 lane events in a tick moves there too until it has been quiet for 200 ticks (`[tick]` in `multiforge-server.toml`; an existing file keeps its values and gets the defaults for the new keys);
  - nine NeoForge events fired from one entity's own tick (breathing, despawn, griefing, target change, visibility, fall, jump, entering a section, Vanilla game events) run on the owning region;
  - an `[events]` table in `config/multiforge-mods.toml` overrides how any event is dispatched.
  - On the ATM10 bench, lane hand-offs went from 99.7k to 0 in two minutes and p95 tick time from 11.6 to 6.6 ms. The parity gate (block states and biomes) matches stock NeoForge, including with a region ticked on the server thread.
- **The stall is visible now.** Region wait time is summed in nanoseconds (it truncated each sub-millisecond wait to 0 ms, so lane waits looked free), serial dispatch is counted per event, mod and dimension (`event.dispatch.serial.*`), `/multiforge probes top <prefix>` lists the largest counters, and `/multiforge region list` shows which thread ticked each region.
- A write to a chunk loaded during the tick counts under `ownership.pending-registration` instead of logging an `owner=none` violation.
- **Debug client (protocol 3).** Region rows show the thread that ticked them (`[tick-6]`, `[server]`), the HUD says whether your dimension runs on worker threads or the server thread, and shows the serial-lane rate. Chunk seams and pin boxes run from the bottom of the world to the build limit. Clients from v1.4.0 on keep working.
- **One-line install and update.** `curl -fsSL https://github.com/0xnullsect0r/MultiForge/releases/latest/download/multiforge-update.sh | sh` in the server directory installs or updates MultiForge. It replaces `server.jar` on every run, so `java -Xms4G -Xmx20G -jar server.jar nogui` always starts the installed version; leaves one version under `libraries/`, with the previous one kept for `--rollback`; and never touches `config/` (including `multiforge-server.toml`), `mods/`, worlds, `server.properties` or `eula.txt`. See `docs/install.md#updating`.
- **`/multiforge certify` works on an installed server.** Releases now ship `multiforge-scanner.jar` and the updater installs it. A missing scanner is reported once instead of failing every mod, and the scanner runs on the server's own Java.
- Releases attach `SHA256SUMS`, `server.jar` (NeoForged's server starter, LGPL-2.1, pinned) and the updater.
- The Pelican egg and the bench harness launch the version `run.sh` names instead of whichever version folder they find first.

## v1.7.1 — the debug client shows the truth

- **Heatmap.** It was scattered red tiles that floated with the player: the server sent one chunk per region section, the client drew each at the player's feet height, and a region's tick time included time spent waiting for the server thread to generate terrain. The server now sends every loaded chunk, and region tick time is the region's own work. The client lays the tint on the terrain surface.
- **Version.** The server reported `@version@` to the debug client, and `MultiForgeApi.VERSION` was always `dev`; both now report the build's version (tested).

## v1.7.0 — a hundred players, far apart

- **Entity tracking scales with far-apart players.** Vanilla re-checked every tracked entity in the level against a player on each of its movement packets, and every player against an entity whenever it changed section. With about 100 players spread out, each loading their own terrain and mobs, stock NeoForge and MultiForge both stopped on the watchdog. Only the trackers and players a change can affect are re-checked now: the ones showing each other now, and the ones within reach of the player's chunk-tracking view. The result is the same as Vanilla's.
  - `-Dmultiforge.tracking.indexed=false` restores Vanilla's full scans.
  - `-Dmultiforge.tracking.verify=<n>` checks one update in n against the full pass (probe `tracking.mismatch`).
  - A per-tick check keeps the index in step with Vanilla's tracker state (probe `tracking.reconciled`).
- 100 bots spread across 4000 blocks hold 15.9 TPS. A 60-minute strict-mode run on that setup (with ZGC) had no ownership violation or region overrun, and a verify run found no mismatch. 200 and 500 far-apart players still saturate the server thread with movement packets; see `docs/verification/README.md`.
- `docs/perf-tuning.md`: use ZGC for many or far-apart players. A full G1 collection pauses every region at once.
- Bench: `-PserverRoot`; a thread dump each minute of a long stop; a 20-minute stop timeout for big worlds.


Everything since v1.5.1. The short version: before this, a production MultiForge server installed an **empty region tick body** and the patched `ServerLevel` skipped Vanilla's own passes, so scheduled ticks, mob AI and block entities most likely never ran on an installed server; nothing in CI booted a server to notice. Now the server ticks every region in parallel under a barrier model, is rebased onto NeoForge 21.1.251, and is checked against stock NeoForge by live runs.

### The tick

- **Barrier tick model** (`docs/design/barrier-tick-model.md`). The server thread runs Vanilla's loop; each level's regions tick on the worker pool between two barriers — random ticks and natural spawning, scheduled block/fluid ticks, block events, entities, block entities — while the server thread services chunk loads and the serial event lane. Ownership is positional (an entity or block belongs to the region owning its chunk). Shared Vanilla state region workers touch is made safe with leaf locks or per-thread instances.
- **Per-region random ticks and spawning (M14).** Each region runs its chunks' random ticks and natural spawning with its own `NaturalSpawner.SpawnState` and mob caps scaled to its spawnable chunks.
- **Honest reroutes.** A cross-region `setBlock`/`addFreshEntity` is rerouted to the owner and returns what Vanilla would have (predicted from the owner's state; a mismatch bumps `reroute.<site>.mismatch`).
- **Regions no longer flicker.** Unloading one chunk used to drop its whole 16×16 section, orphaning every other loaded chunk in it — constantly, around moving players. Sections now leave a region with their last chunk (jqwik property test).
- **No merge deadlock.** A chunk loaded while regions tick (a worker handed the load to the server thread) used to be able to merge the ticking region and wait for it forever; such changes are applied after the barrier. Queued tasks follow their chunk through splits.
- **Designed waits are not overruns.** Time a region spends waiting for the server thread to generate a chunk, or for a serial-lane listener, is excluded from the watchdog and the barrier deadline and totalled in `region-tick.wait-ms.*`. Strict mode used to crash a server as soon as players explored new terrain.
- **Entities tick from Vanilla's list.** Each region ticks its share of `entityTickList`, split by owning region on the server thread, in Vanilla's order. It used to query the entity section tree for every chunk it owned, every tick: the 20-bot swarm went from 11.8 to 15.6 TPS in one region and from 10.5 to 20 TPS across 19.
- **Block drops are captured per thread.** Vanilla's static `Block.capturedDrops` crashed a server when two regions broke blocks at once (leaf decay was enough).
- **Mods' mixins find their targets.** Patches no longer add lambdas to Vanilla classes or move Vanilla bodies, both of which renamed the synthetic lambda methods mixins inject into; Lithium and Ad Astra failed to load before. `:neoforge:checkMixinTargets` enforces it in CI.
- **No deadlock with mods that replace `getChunk`** (Lithium): every task a region worker hands the chunk executor is run at the barrier.
- **A region no longer random-ticks a chunk that a split gave to another region.**
- **Retired:** the M9 shadow chunk system (it observed Vanilla but never drove anything), M4 entity migration, the M5 re-run of global systems on a worker. Vanilla's own code runs those on the server thread, which also restores compatibility with mixins targeting them.

### Events and mods

- The serial lane (`LEGACY_SERIAL`): listeners of mods classified `legacy` run one at a time on the server thread, with cancellation and results kept. Per-mod classification in `config/multiforge-mods.toml` or the mod's `multiforge_safety` property.
- Cancellable events with listeners in several domains dispatch inline in priority order; `addListener(Consumer)` registrations are routed like `@SubscribeEvent` ones; `@SubscribeEvent` methods are called through a `MethodHandle`.
- The debug channel no longer sends to clients that never negotiated it (vanilla clients got a WARN per player per frame), and checks the client's protocol version.
- A mod calling `ServerDomains` before the server installed its runtime no longer stops the server from starting; with `mode = "off"`, `ServerDomains` tasks run on the server thread. `ServerDomains.global()` tasks may write anywhere, as documented. Async task exceptions are logged.

### Config and commands

- `/multiforge config cores|threads|mode|policy|warnPerMin` and `/multiforge region size` apply live: the pool resizes and worlds re-partition. Config files are TOML parsed with night-config.
- `/multiforge tickstats [reset]`: every tick's duration since reset, the true max MSPT, and a ten-minute TPS count.
- `/multiforge chunks <world>` and `/multiforge region pin <id> <world> …` accept `minecraft:overworld` (a plain string argument stopped at the colon).
- Region pins force a rectangle's loaded chunks into one region.

### NeoForge 21.1.251

Rebased from 21.1.1 to 21.1.251, the latest 1.21.1 release, so mods requiring any 21.1.x load. Patches regrouped and re-exported with `scripts/mf-patches.py`.

### Verification and tooling

- CI builds the fork and runs every GameTest (NeoForge's plus MultiForge's region-tick tests) as a gate; the release requires the installer build.
- `:multiforge-bench:determinism` — the vanilla-parity gate: one frozen fixed-seed world ticked on stock NeoForge and on MultiForge, terrain compared chunk by chunk. (Stock NeoForge does not reproduce its own world generation, so the input world is shared.)
- `:multiforge-bench:scenario` — Phase X checks on stock vs MultiForge: cross-region teleports, a raid, the dragon fight, fixture mods.
- Real protocol bots (MCProtocolLib, MIT; bench-only) for the swarm bench; `x8StrictSwarm`; a nightly workflow.
- `multiforge-testmods`: fixture mods for a cross-region writer and a legacy listener.
- The scanner recognises NeoForge 21 tick handlers (nested `EntityTickEvent$Post` etc., `addListener` handlers) and is gated on a corpus of mod jars.
- On a 32-core machine: ATM10 8.2 (464 mods) and the top 20 NeoForge mods run on MultiForge; 50 bots spread 4000 blocks apart hold 19 TPS across 14 regions where stock NeoForge falls behind and crashes; a 60-minute strict-mode run has no ownership violation or overrun.
- Results of every live check, with the runbooks for hardware-sized runs: `docs/verification/README.md`. `scripts/fetch-modrinth-mods.py` builds mod sets for compatibility runs; the swarm accepts a modpack.
- The bench boots installer-built servers directly (no nested `gradlew runServer`, no hardcoded JDK) and reports only measured numbers.

### Dependencies added

- runtime: night-config TOML 3.8.3 (LGPL-3.0; the parser NeoForge ships), typetools 0.6.3 (Apache-2.0).
- bench only: lz4-java 1.8.0 (Apache-2.0), MCProtocolLib 1.21 (MIT) with its Apache-2.0/MIT/LGPL tree.
- tests only: jqwik 1.9.1 (EPL-2.0).

## v1.5.1 — a MultiForge server refused to load any mod at all

Reported from an ATM10 boot: the server started, then died with **192 mod-dependency failures**, every one of the form

```
Mod bigreactors requires neoforge 21.1.152 or above
Currently, neoforge is 1.21.1-v1.5.0.0-beta
```

Mods that asked for nothing more than `[21.1.0,)` were refused too.

### The version string was not a NeoForge version

`upstream/neoforge-1.21.1/build.gradle` derived the fork's version from `gradleutils`, which in this flat vendored repo resolves `git describe --tags` against the **outer** project's release tag — `v1.5.0.0-beta`. That does not start with a digit, so a guard added during the M9 boot work prepended the Minecraft version, yielding `1.21.1-v1.5.0.0-beta`.

`NeoForgeVersion` reports that string as the `neoforge` mod version, and every mod's dependency range is resolved against it with Maven semantics. Maven compares the leading `1` against the `21` in `[21.1.152,)` and places it below **every** floor. Hence: no mod could ever load on a MultiForge server.

The base version is now declared explicitly (`neoforge_base_version`) and the version is `<base>-multiforge-<runtime version>`, e.g. `21.1.1-multiforge-1.5.1`. Verified against maven-artifact 3.8.5: Maven ranks an unrecognised qualifier *after* the bare release, so this satisfies `[21.1.1,)` and everything below while still ranking under `21.1.2`, and it stays self-identifying in crash reports. The scheme still begins with a digit, preserving the `-<digit>` filename boundary that `ModuleFinder` needs (the M9 constraint the old guard existed for).

### The declared base version was wrong by 89 releases

`gradle.properties` claimed `neoForgeVersion=21.1.90`. Diffing this tree's `src/main/java/net/neoforged` against NeoForge's published sources jars says otherwise:

| Compared against | Identical files (of 905) |
|---|---|
| 21.1.1 | **902** |
| 21.1.9 | 893 |
| 21.1.20 | 881 |
| 21.1.90 | 841 |
| 21.1.234 | 762 |

The base is **21.1.1**, the first 1.21.1 release. The only three files differing from it — `NeoForge.java`, `NeoForgeMod.java`, `ServerLifecycleHooks.java` — are MultiForge's own fork-side edits.

Two pins in that same file corroborate it being stale rather than merely inaccurate: `coremods=6.0.4` and `mergetool=2.0.0` match no published 21.1.x at all (every one ships 7.0.3 / 2.0.3). The source diff is authoritative.

### What this means for modpacks

Fixing the string takes ATM10 from *every* mod refused to **75 of 192** loadable. The remaining 117 need APIs added after 21.1.1 — 84 of them need 21.1.151 or later. Current upstream NeoForge is 21.1.234.

Raising `neoforge_base_version` without actually rebasing the sources would let those mods load and then fail on `NoSuchMethodError` deep in gameplay, which is strictly worse than a clean rejection at load. So it stays at the truth, and the rebase is tracked as its own piece of work — see `docs/compatibility.md`.

Encouragingly, the NeoForm version is byte-identical between 21.1.1 and 21.1.234 (`1.21.1-20240808.144430`), so the decompiled vanilla sources do not move; a rebase is NeoForge-patch and glue work, not a Minecraft-mappings migration.

### The mod-safety scanner never ran

Separately: the `mod-safety scanner` CI check has failed on every release since v1.3.17 that touched `upstream/`. Not because it found anything — because `multiforge-scanner.jar` had no `Main-Class` manifest attribute, so `java -jar` printed `no main manifest attribute` and exited 1, which the workflow read as ERROR-severity findings.

Fixed: the jar now carries a manifest and merges its ASM dependency (BSD-3-Clause, GPL-3 compatible), since `java -jar` ignores `-cp` and a manifest alone would only have moved the failure to `NoClassDefFoundError`.

With it running, two more faults surfaced in the same check. The target glob was `upstream/neoforge-1.21.1/build/libs/*.jar`, a directory that has never existed — the fork builds to `projects/neoforge/build/libs` — so the glob never expanded, the literal string was passed as a filename, and the scanner exited 2 on a usage error. And the step runs under `bash -e`, so a nonzero scanner exit aborted it before `exit_code` was ever recorded, leaving the gate reading an empty value.

With all three fixed the scanner finally runs against the fork jar — and reports 194 findings, 169 of them ERROR, essentially all against **vanilla Minecraft**: `DispenseItemBehavior$12.execute` calling `Level.setBlock`, `WeavingMobEffect.spawnCobweb`, and so on. That is not a MultiForge defect. The scanner audits *mod* jars for unsafe region access (`docs/design/scanner-rules.md` §1.1), and every fork artifact necessarily embeds patched vanilla — `neoforge-<v>.jar` carries 8,274 `net/minecraft` classes. There is no fork jar that would be a fair target.

The step is therefore informational: it runs, prints a finding summary, uploads the SARIF, and does not gate. Re-gating needs either a corpus of real mod jars or an ignore-file scoped to `net/minecraft` (the scanner already has `--ignore-file`). A red X that means nothing only teaches people to ignore CI.

Jar selection is also now newest-first and excludes every derived artifact (`-installer`, `-userdev`, `-universal`, `-unsigned`, `-sources`). Both mattered: `build/libs` accumulates old versions on a dirty tree, and an earlier iteration of this fix accidentally selected the *installer* jar — which has no `net/minecraft` classes at all, so the scan looked clean and briefly suggested the check could stay a gate.

- `gradle.properties` + `upstream/neoforge-1.21.1/gradle.properties` bumped 1.5.0 → 1.5.1.

## v1.5.0 — the drop-in replacement ZIP now actually converts a server

Reported from a live test: unzip the archive, swap in its launcher, run it, and get

```
Error: Could not find or load main class net.multiforge.runtime.bootstrap.Main
```

Method 2 has never worked. Three independent reasons, any one of them fatal:

1. **`net.multiforge.runtime.bootstrap.Main` does not exist.** Not in the runtime jar, not anywhere in this repo — `grep -rn "package net.multiforge.runtime.bootstrap"` returns nothing. It was named only by the two launcher templates the archive shipped.
2. **The classpath could not have booted a server anyway.** `-cp "libraries/multiforge/*"` resolved to one 348 KB Minecraft-free library jar: no Minecraft, no NeoForge, no ModLauncher, no mods.
3. **The premise was wrong.** MultiForge is a *fork* — the regionized tick loop lives in patches to `net.minecraft.*` and `net.neoforged.*` classes inside the patched NeoForge jar. Dropping a library beside a stock NeoForge server leaves the stock, unpatched server running.

The archive also cannot simply ship a finished install: that tree is ~180 MB and contains Mojang's `server-1.21.1.jar` plus the `-srg` / `-slim` / `-extra` / `-unpacked` derivatives built from it. Redistributing those is not permitted — which is exactly why NeoForge, and Forge before it, ship an installer that downloads from Mojang and patches locally.

So the archive now embeds the fork installer and a converter that runs it in place. That is a genuine in-place conversion and the only lawful shape for one.

### The archive

```
multiforge/multiforge-installer.jar     the MultiForge installer
install-multiforge.sh / .bat            the converter
config/multiforge-server.toml.example
README-MULTIFORGE.txt
```

~9.8 MB, up from ~320 KB. `install-multiforge.sh` preflights JDK 21, backs up `run.sh` / `run.bat` / `user_jvm_args.txt` to `*.pre-multiforge-<timestamp>.bak`, runs `--installServer .`, rewrites `run.sh` to carry the same preflight, and writes `config/multiforge-server.toml` and `eula.txt` if absent. Nothing under `world/`, `mods/`, or the rest of `config/` is touched.

### The launcher operators actually get had no JDK preflight

v1.3.18 added a JDK-21 preflight and claimed "the launcher scripts refuse to run on the wrong JDK". It went into `run.multiforge.sh` — the launcher that could never run. The `run.sh` the fork installer writes is stock NeoForge's, calling bare `java` with no version check, so the JDK-26 failure that release set out to prevent was still fully reachable through Method 1. The converter now rewrites `run.sh` with the preflight.

### The preflight message never printed the version it detected

v1.3.18's script used `cat >&2 <<'PREFLIGHT_FAIL'` — a *quoted* heredoc delimiter, which suppresses expansion. The message added specifically to name the offending JDK printed the literal text `${JAVA_MAJOR:-unknown}` and `$JAVA_BIN`. Unquoted now, and verified against a faked JDK 26: `MultiForge requires JDK 21. Found: 26 at /path/to/java`.

### Other removals and fixes

- **`install` subcommand deleted** from the `multiforge-installer` module. It laid out a directory whose `run.sh` had the same nonexistent main class, so it could never work either. `build-zip` now requires `--installer <fork installer jar>` and refuses without one — the archive cannot be built empty again.
- **The module no longer bundles `multiforge-runtime.jar`.** Embedding it is what produced an archive that looked plausible and booted nothing. The jar drops from ~315 KB to ~8 KB; it is a build tool, not an operator download.
- **`scripts/install.sh` rewritten.** It called the deleted `install` subcommand with the wrong argument shape, and prompted for a `license.key` plus ran a `multiforge-license-cli verify` — license gating that CLAUDE.md ground rule 2 records as removed on 2026-09-06. It now wraps the fork installer and preflights JDK 21.
- **`release.yml`** builds the archive in `build-fork-installer` rather than `build-jars`, since it now needs the fork installer as an input. If that job fails, no archive ships — correct, as an archive without an installer is inert.

### Verified end-to-end

Not just built — run. A simulated stock NeoForge directory (world, mods, configs, `run.sh`, `user_jvm_args.txt`) was converted with the real archive, and the result booted a MultiForge-patched server to `You need to agree to the EULA`, with `--fml.neoForgeVersion 1.21.1-v1.4.1.0-beta` in the ModLauncher banner. World, mods, and configs verified byte-intact; backups verified present. Both preflights verified against a faked JDK 26.

`MainTest` rewritten accordingly. The old tests asserted only that files were *created*, which is how a launcher naming a nonexistent class survived six releases; the new ones assert what the scripts say — that nothing references `net.multiforge.runtime.bootstrap`, that the converter runs `--installServer`, that the heredoc is unquoted, and that the README keeps the redistribution rationale so nobody "simplifies" the archive back into being unlawful.

- `gradle.properties` + `upstream/neoforge-1.21.1/gradle.properties` bumped 1.4.1 → 1.5.0.

## v1.4.1 — the config screen's labels were wrong

v1.4.0 shipped the per-overlay config screen with translation keys that matched nothing NeoForge looks up, so the screen rendered raw key strings and, worse, one wrong label. Found while answering "how do I open the config UI" — the screen opened fine, but nothing in it was named correctly.

Two separate mistakes:

- **The group headings used invented keys.** `multiforge_debug.configuration.section.overlays` and friends resolve to nothing. `ConfigurationScreen` derives a subsection's title from `getTranslationKey(key)` and its button from that plus `.button` (`ConfigurationScreen.java:906-908`) — a different shape entirely. Its own `.section.` scheme (`:310`) is keyed by config *filename*, not by group.
- **A leaf-name collision.** With no explicit `translation(...)`, the screen falls back to `<modId>.configuration.<leaf key>` (`:539`) — the *leaf*, not the path. The boolean `overlays.hud` and the group `hud` both have the leaf name `hud`, so both resolved to `multiforge_debug.configuration.hud` and the group inherited the boolean's label.

Fix: every value and group now carries an explicit `.translation(...)` key (`Builder#translation` before `push` sets the group's, `ModConfigSpec.java:853-854`), namespaced by path — `configuration.overlays.hud` for the setting, `configuration.group.hud` for the group. `en_us.json` rewritten to match, with labels, tooltips, and subsection button text.

- **New `MultiForgeDebugConfigTest`** cross-checks the spec's declared keys against the lang file in both directions: every declared key has a label, every setting has a tooltip, every group has a button label, no duplicates, and no orphaned `configuration.*` entries left in the lang file. Verified non-vacuous by introducing a typo and watching two of its assertions fail. It compares the files as text because moddev only puts the NeoForge classpath on `main`, so a test cannot load `ModConfigSpec` — enough for the failure mode being guarded.
- **`docs/client-mod-guide.md` §2.8** now spells out how to reach the screen (Mods → MultiForge Debug Client → Config), notes that changes apply on close with no restart, and says plainly that F6 is not a way into it.

## v1.4.0 — finish the client debug mod: real region seams, the panels it always advertised, per-overlay config

An audit of `multiforge-client` against its own shipped metadata and docs found the mod was not finished. Four things were advertised in `neoforge.mods.toml`, in class javadoc, and in `docs/debugging-violations.md` but did not exist; the chunk-border overlay was drawing fabricated data that another doc told operators to debug with; and three rendering/state bugs were live. This release closes all of it, and raises the debug wire protocol to version 2.

### Bugs

- **The heatmap was drawing ~64 blocks above the player.** `HeatmapRenderer` translated only X and Z into the camera-relative frame that `RenderLevelStageEvent` supplies, leaving Y in absolute world space — so every quad landed at world `Y = camY + playerY`, a sheet of coloured squares over the player's head rather than under their feet. `ChunkBorderRenderer` and `PinRenderer` had always subtracted `camPos.y`; the heatmap now does too. An in-file comment had explicitly rationalised the omission, which is presumably why it survived from v1.3.5.
- **Client state was never cleared on disconnect.** `DebugSessionHandler` reset only the SUBSCRIBE latch; `DebugHudState` had no `clear()` at all. Leaving a MultiForge server left the HUD drawing that server's build label, region count and TPS indefinitely — and because the heatmap and pin renderers gate only on a world-id *string*, and `minecraft:overworld` matches everywhere, its heat tiles and pin boxes rendered on top of the player's own singleplayer world. New `DebugHudState.clear()` wipes every server-supplied field on `LoggingOut`; the F6 preference deliberately survives, since that is the user's, not the server's.
- **The client ignored `HELLO.protocolVersion`.** Protocol §8 states a client MUST read it before subscribing and MUST NOT subscribe to a version it does not understand. The client read the field, stored it, and subscribed regardless. `DebugPacketCodec` now names `MIN_SUPPORTED_PROTOCOL` (the constant §10 said Track C1 would introduce and never did) and exposes `supportsProtocol(int)`; the client refuses to subscribe outside the range and says so in the HUD instead of appearing broken.

### Chunk borders now show real ownership — wire protocol 2

From v1.3.5 through v1.3.18 `ChunkBorderRenderer.pickRegionId` hashed each chunk's coordinates modulo the live region count. The seams it drew were an artifact of *how many* regions existed, re-shuffled on every merge/split, and had no relationship to ownership. The class javadoc admitted this while `docs/debugging-violations.md` simultaneously instructed operators to use the overlay to diagnose real cross-region bugs.

The server always had the answer available: `ThreadedRegionizer.regionAtChunk(int, int)` is a lock-free `ConcurrentHashMap` read, documented safe from any thread and already called from main-thread event handlers elsewhere in the fork. Nothing shipped it over the wire.

- **New `CHUNK_OWNERSHIP` packet kind (`0x06`)** carrying `DebugPayload.OwnershipUpdate(worldId, sectionChunkShift, List<SectionOwner>)`. Entries are keyed by section *origin* chunk; the shift travels with the payload so a client can map any chunk to its section without knowing the server's `regionSize`. Ownership is per-section because that is where it genuinely changes — not a coarsening of finer data.
- **New `F_OWNERSHIP` subscribe bit (`0x10`)**, plus `F_ALL` as the canonical "every stream this build defines" constant. `DebugChannelServer` widened its inbound mask strip from `& 0x0F` accordingly.
- **New `OwnershipEmitter`** in the runtime, mirroring `TpsHistogramEmitter`'s per-world shape, installed per dimension on `LevelEvent.Load`.
- **`ChunkBorderRenderer` reads the real mapping** and has no hash fallback. With no ownership frame for the current dimension — overlay off, or a pre-v1.4.0 server — it draws nothing. Inventing a plausible boundary is the defect being fixed. An unknown *neighbour* is likewise not treated as a seam, or the overlay would draw a wall around the edge of the streamed area instead of around a region.
- `PROTOCOL_VERSION` 1 → 2. Both additions are backward-compatible per §8, so the channel name is unchanged: a v1.4.0 client on a v1.3.x server simply never sets the new bit, and a v1.3.x client on a v1.4.0 server never receives the new kind.

### Panels that were advertised but never built

- **Violation panel** (right edge). Promised in `neoforge.mods.toml`, in `MultiForgeDebugMod`'s and `DebugHudState`'s javadoc, and in `docs/debugging-violations.md` since M6. In reality the events landed in a 200-entry ring and only their *count* was ever drawn. Now renders `HH:mm:ss [modId] site — detail`, newest first, detail ellipsised so one long event cannot push the panel off-screen.
- **Region list panel** (top-left, under the summary). `DebugHudState.f3Lines()` has produced `region-<id> mspt=X/Y owned=N sections=M` since M6, and `docs/debugging-violations.md` documented that exact format as what the operator sees — but the method was dead outside its own unit test. Now drawn, capped, with a `… N more region(s)` line when truncated.
- Both panels' line builders are static and pure, which is what makes the new `DebugHudRendererTest` possible without a Minecraft runtime.

### Per-overlay config + a config screen

The mod had exactly one control: F6, all-or-nothing, which hid the overlays while the server kept pushing every stream. The subscription mask had supported per-stream opt-in since the protocol was frozen and nothing used it.

- **New `MultiForgeDebugConfig`** (`ModConfigSpec`, `config/multiforge_debug-client.toml`): individual toggles for all six overlays, row caps for both panels, and the seam/pin render extents that were previously hardcoded constants.
- **Config screen** via `IConfigScreenFactory` + NeoForge's auto-generated `ConfigurationScreen` — the Mods list now has a working Config button.
- **New `SubscriptionManager`** replaces v1.3.16's boolean latch with a tracked mask, re-sending SUBSCRIBE only when the desired mask actually changes. Turning an overlay off now stops the server sending that stream. Idle traffic stays zero, so the v1.3.15 SUBSCRIBE-spam bug does not return. This also restores protocol §6's "permission re-evaluated on every SUBSCRIBE" cadence, which the once-per-connection latch had made unreachable.

### Heatmap and ownership are now filtered per viewer

`TpsHistogramEmitter` applied no view-radius filter whatsoever, despite `DebugPayload.HeatmapUpdate`'s javadoc promising "per-chunk heat within the client's view radius" — it broadcast every loaded section in the world to every subscriber at 4 Hz. A player in the Nether received (and discarded client-side) every Overworld frame, and a large world could approach `MAX_FRAME_BYTES`, the codec's ceiling being 65 536 entries.

The producing emitters are Minecraft-free and have no access to a player position, so the narrowing lives fork-side: `DebugChannelServer.broadcast` now routes `HeatmapUpdate` and `OwnershipUpdate` through a per-viewer path that skips players in other dimensions and clips entries to each player's view distance, memoising the encode per chunk position so co-located players share one. Ownership widens the radius by one section so a section covering the edge of the view still reaches the client.

### `multiforge.debug.view` is now enforced — defaulting to allow-all

Protocol §6 named the SUBSCRIBE handler as the sole enforcement point for this node. Nothing enforced it: every emitter was installed with `PermissionFilter.ALWAYS_ALLOW` and the handler performed no check, so any player with the jar received the server's full telemetry.

New `DebugPermissions.VIEW` registers `multiforge.debug.view` on `PermissionGatherEvent.Nodes` and `handleClientFrame` consults it, zeroing the mask and logging (rate-limited per player, 60 s window) on denial. **The default resolver allows everyone**, which is a deliberate amendment to §6's original operator-level-2 default: the overlays are diagnostic convenience rather than privileged information, and a player who can see why their base is lagging is more useful than one who cannot. The node exists so servers that disagree can deny it through any permission handler.

### Docs

- **`docs/design/client-debug-protocol.md`** — Phase 0 amendment: `CHUNK_OWNERSHIP` in §2 and a new §7.7 schema, its cadence in §3, `F_OWNERSHIP` in §5, the allow-all default in §6, `PROTOCOL_VERSION` 2 and `MIN_SUPPORTED_PROTOCOL` in §8, and §10's stale "not yet a named constant" bullet narrowed to what is genuinely still open (there is still no client-version echo).
- **`docs/client-mod-guide.md`** — §2.2 still described the pre-v1.3.16 renderer ("borders around every chunk", "world-edge Y", "translucent walls") and said nothing about the data being fabricated; rewritten. New §2.6 (violation panel), §2.7 (region list), §2.8 (config table). §3 rewritten for per-stream subscription. §5's "server side is not yet wired" entry has been wrong since v1.3.14 — replaced, along with new entries for unsupported protocol version and permission denial. §6 claimed "No keybindings, no config screen" two sections after documenting the F6 keybind, and invited users to file an issue for a feature that shipped in v1.3.15.
- **`docs/debugging-violations.md`** — the section telling operators to debug ownership with the chunk-border overlay now says when that overlay can be trusted; the heatmap bullet states its per-region resolution; the violation-panel bullet is finally true.
- **`docs/README.md`** — `client-mod-guide.md` was not linked from the index at all.
- **`neoforge.mods.toml`** — description updated to match what the mod now does.

### Tests + CI

- New `DebugHudStateTest` (clear semantics, F6 preference survival, section-shift ownership lookup including negative coordinates, world scoping, replace-not-merge), `DebugHudRendererTest` (all three panels' builders), `SubscriptionManagerTest` (mask changes, idle silence, `F_OWNERSHIP` stripping on a protocol-1 server, reset on disconnect). `DebugPacketCodecTest` and `DebugChannelClientTest` extended for the new kind, the protocol window, and the channel-id pin that keeps the two `DebugFramePayload` copies from diverging.
- **`:multiforge-client:test` never ran in PR CI.** `ci.yml` enumerated modules explicitly and omitted the client behind a comment claiming moddev was not wired — false since v1.3.5, and `release.yml` has been building the module all along. New `client-build` job runs it, gated by a `paths` filter so the NeoForm decompile cost only lands on PRs that can actually break it.

### Deferred, with reasons

- **Shared `multiforge-wire` module** to dedupe `DebugFramePayload` between the client and the fork. The shared type extends `CustomPacketPayload`, so it needs Minecraft on the classpath and cannot live in the MC-free runtime; a new moddev-enabled module for 54 lines is not worth the fork-build cost. A test now pins the channel-id string on both sides instead.
- **Sub-section ownership fidelity** via `NewChunkHolder.owningRegion()`. Section granularity is the real boundary; the two differ only for chunks with no holder.
- **Real per-chunk MSPT instrumentation.** The heatmap value is a region average, as `TpsHistogramEmitter`'s own javadoc has always said. Making it genuinely per-chunk is a scheduler-instrumentation project.

- `gradle.properties` + `upstream/neoforge-1.21.1/gradle.properties` bumped 1.3.18 → 1.4.0.

## v1.3.18 — JDK 21 preflight in the installer-generated launcher scripts + loud docs warning

User's `~/MultiForge-Test/new-atm10-server.sh` (test harness for MultiForge against the ATM10 modpack) never reached `Done` — every `startserver.sh` cycle crashed at mod-scan with `Unsupported class file major version 70` and `MixinPreProcessorException: Attach error for cryonicconfig.mixins.json:server.MainMixin`. Root cause: the user's system-default `java` was JDK 26 (Oracle HotSpot 26.0.2). SpongeMixin — bundled by cryonicconfig and effectively every other 1.21.1 mod — ships a class-file reader that only understands Java 21 bytecode (major version ≤ 65) and rejects anything newer, crashing before ModLauncher can wire NeoForge. Not a MultiForge bug (upstream SpongeMixin), but the failure mode was completely opaque and MultiForge's own scripts/docs made no attempt to detect a wrong JDK. This release fixes what MultiForge can fix.

- **`multiforge-installer/src/main/java/net/multiforge/installer/Main.java`** — both `runShScript()` and `runBatScript()` (the templates that generate `run.multiforge.sh` and `run.multiforge.bat` inside `multiforge-replacement.zip`) now start with a JDK preflight. The scripts prefer `$JAVA_HOME/bin/java` when set, otherwise the `java` on `$PATH`, parse the `java -version` string, and refuse to run on anything but major version 21 with a message that names the detected version, the resolved path, the `Unsupported class file major version 7X` failure the user would otherwise hit, and remediation (`sudo pacman -S jdk21-temurin` / `apt install temurin-21-jdk` / `brew install temurin@21`, then `JAVA_HOME=/path ./run.sh`). Non-zero exit before ModLauncher ever starts, so the user gets a clean single-page error instead of a five-thousand-line mixin cascade.
- **`docs/install.md`** — Requirements section expanded from a one-line "Java 21" into a loud "**JDK 21 exactly**" warning that names the SpongeMixin trap, the common cause (user installed the "latest" JDK from their distro), and the `JAVA_HOME=... ./run.sh` workaround. New troubleshooting entry decoding `Unsupported class file major version 7X` (70 = JDK 26, 69 = JDK 25, …) with the same remediation.
- `gradle.properties` + `upstream/neoforge-1.21.1/gradle.properties` bumped 1.3.17 → 1.3.18.

Not shipped in the repo but worth noting: the user's local `~/MultiForge-Test/new-atm10-server.sh` test harness was rewritten with the same preflight logic and a hard 15-minute cap on the `startserver.sh` wait loop (previous version could loop indefinitely, growing `installer.log` in the process).

## v1.3.17 — stable-alias `multiforge-replacement.zip` in the release

- **`.github/workflows/release.yml`** — `build-jars` step now stages a `multiforge-replacement.zip` alias next to the versioned `multiforge-<v>-replacement.zip`. Same pattern the fork installer's `multiforge-installer.jar` has had since v1.3.3 and the client mod's `multiforge-client.jar` has had since v1.3.5. Users can link `.../releases/latest/download/multiforge-replacement.zip` and get the newest drop-in ZIP without needing to know the version. Release-body downloads section extended to name the stable alias.

Version bump 1.3.16 → 1.3.17.

## v1.3.16 — debug-mod UX cleanup (seven bugs surfaced by live testing)

User installed v1.3.14 server + v1.3.15 client and reported seven distinct bugs on a real playthrough. This release fixes all of them in one pass.

### Server console

- **SUBSCRIBE spam gone.** The client's `DebugPayloadRegistration` used to send a `SUBSCRIBE_ALL` frame on *every* incoming HELLO, and v1.3.14's `HeartbeatEmitter` re-broadcasts HELLO at 4 Hz as a keepalive — so the server console logged `SUBSCRIBE from <name> (mask=0xf)` four times per second per connected client. Fix has two halves:
  - **Client** — `DebugChannelClient` gains a once-per-connection `subscribed` latch. `DebugPayloadRegistration` only fires SUBSCRIBE on the first HELLO now; `DebugSessionHandler` resets the latch on `ClientPlayerNetworkEvent.LoggingOut` so hopping between servers works.
  - **Server** — `DebugChannelServer.handleClientFrame` only logs INFO when the received mask differs from the stored value; duplicate SUBSCRIBEs are silently applied.

### `/multiforge` commands

- **`/multiforge chunks <world>` now works.** The M9 `ChunkHolderManager` bridge was already installed on the fork; the dispatcher just didn't have a lookup Function into it. `MultiForgeCommandBinder` now uses the 3-arg dispatcher constructor with `world -> host.chunkManagerForOrNull(world)` — the reply now shows real chunk-shadow stats instead of "Chunk-system bridge not installed".
- **`/multiforge region pin ...` is now visible to the client.** Pre-v1.3.16 the command binder and the debug channel each loaded their own `RegionPinManager` instance from the same JSON, so command-side mutations never reached the debug-side emitter. New `MultiForgeServerState.pinManagerFor(server)` holder returns the same instance to both sides (`WeakHashMap` keyed by `MinecraftServer`, cleared on `ServerStoppingEvent`). Client sees the pin box appear within 250 ms.
- **`config` and `region mode`/`size` commands warn about restart-required.** Every persisting subcommand reply now appends `(applied on next server restart — live-reload not yet wired; see docs/multiforge-command.md)`. Live-reload of the running `MultiThreadedSchedulerHost` is deferred to M6.

### Client overlays

- **F3-style HUD moved to top-left, always visible.** Previously drew at bottom-left (contradicting `docs/client-mod-guide.md`) AND only when F3 was open (also contradicting the doc). Now: always visible when overlays are enabled and a HELLO frame has arrived.
- **Chunk-border renderer rewrite — no more pillar farm.** Old code drew a full-height AABB per chunk in a 9×9 grid around the player: 12 edges per cube, 4 vertical pillars per chunk corner, adjacent chunks sharing corners → a forest of vertical beacons following the player, with red/blue flashing at high altitude from Y-depth z-fighting between the full-world-height edges of adjacent chunks. New code walks the seams between adjacent chunks and draws a single line strip on each edge where the neighbours belong to different (hash-picked) regions; Y is clamped to a 48-block band around the player. Operator now sees just the region seams, no corner pillars, no z-fighting above clouds. Real per-chunk region-ownership is a wire-protocol change deferred to v1.4.
- **`PinRenderer` draws a real bounding box.** Pre-v1.3.16 only rendered a floating text label at the pin's centre — the doc promised a box; code didn't match. Now draws a proper `LevelRenderer.renderLineBox` in the same 48-block Y-band, with the pin's id billboarded above the box's NE-top corner.

### Docs + versioning

- `docs/client-mod-guide.md` §2.1 corrected (HUD position + always-visible); §2.4 corrected (real box + label).
- `docs/multiforge-command.md` Deferred behaviour section extended to explicitly cover `region size` and `region mode`.
- `gradle.properties` + `upstream/neoforge-1.21.1/gradle.properties` bumped 1.3.15 → 1.3.16.

## v1.3.15 — user-configurable keybind toggles the client mod's overlays

Adds a client-side toggle for the whole debug overlay stack (F3-style HUD, chunk borders, tick-cost heatmap, region-pin boxes). Default key: **F6** (unbound in Vanilla). User can remap or clear the binding under **Options → Controls → MultiForge Debug**.

- **New: `multiforge-client/…/MultiForgeKeyMappings.java`** — declares one `KeyMapping` (`key.multiforge_debug.toggle_overlays`) under a new `key.categories.multiforge_debug` category. `KeyConflictContext.IN_GAME`, `GLFW_KEY_F6` default. Registered via `RegisterKeyMappingsEvent` on the mod bus (in `MultiForgeDebugMod`'s constructor alongside the existing payload-handler registration).
- **New: `multiforge-client/…/KeyInputHandler.java`** — `@SubscribeEvent` handler for `ClientTickEvent.Post`. Drains any queued clicks via `consumeClick()`, flips `DebugHudState.overlaysEnabled` (new field, default `true`), and shows a status chat line (`MultiForge overlays: on/off`) as feedback.
- **Modified: `DebugHudState.java`** — new `AtomicBoolean overlaysEnabled` (default `true`), plus `overlaysEnabled()` getter and `toggleOverlays()` returning the new value.
- **Modified: `DebugHudRenderer`, `ChunkBorderRenderer`, `HeatmapRenderer`, `PinRenderer`** — each gains an early-exit `if (!state.overlaysEnabled()) return;` at the top of its event handler.
- **New: `multiforge-client/…/assets/multiforge_debug/lang/en_us.json`** — English strings for the category (`"MultiForge Debug"`) and binding (`"Toggle overlays"`) so the Controls menu shows real names instead of raw translation keys.

Default is ON — the mod behaves exactly like pre-v1.3.15 unless the user explicitly presses F6 (or their remapped key) to hide the overlays.

## v1.3.14 — wire the server side of `multiforge:debug/v1` so client overlays actually populate

v1.3.13 fixed the "Incompatible client!" disconnect by making the client's channel registration optional. Clients could now connect, but nothing appeared in the debug HUD or overlays because **no server-side of the channel existed** — no `RegisterPayloadHandlersEvent` listener ever ran on the server, no emitters were instantiated, no `PacketDistributor.sendToPlayer(...)` call site anywhere. The five emitter classes (`HeartbeatEmitter`, `RegionMapEmitter`, `PinListEmitter`, `TpsHistogramEmitter`, `ViolationEmitter`) shipped in the runtime jar were unreachable.

- **New: `upstream/neoforge-1.21.1/src/main/java/net/multiforge/neoforge/debug/DebugChannelServer.java`** — the missing bridge. On the neoforge mod bus, registers the `multiforge:debug/v1` payload channel as OPTIONAL (matches the client), handling inbound `SUBSCRIBE` frames per-player. On `NeoForge.EVENT_BUS`, hooks `ServerAboutToStart` (instantiates the four periodic emitters + heartbeat), `ServerStopping` (closes all handles), `PlayerLoggedIn` (sends unconditional `HELLO`), `PlayerLoggedOut` (clears per-player state), and `LevelEvent.Load`/`Unload` (installs one `TpsHistogramEmitter` per active world). Every emitter feeds a single fan-out sink that broadcasts each frame to every player whose subscription mask enables its stream (F_REGIONS/F_HEATMAP/F_PINS/F_VIOLATIONS per protocol §5).
- **New: `upstream/neoforge-1.21.1/src/main/java/net/multiforge/neoforge/debug/DebugFramePayload.java`** — deliberate duplicate of `multiforge-client/…/DebugFramePayload.java`. Same `Type.id()` (`ResourceLocation("multiforge:debug/v1")`), same `StreamCodec` shape, so both sides interoperate on the wire. Cannot live in `multiforge-runtime` (Minecraft-independent per CLAUDE.md); cannot live in `multiforge-client` (fork build doesn't depend on client module). Deferred cleanup: extract a shared `multiforge-wire` module.
- **`upstream/…/NeoForge.EVENT_BUS`-side glue**: `NeoForgeMod.java` gets one added line calling `DebugChannelServer.installOnModBus(modEventBus)` alongside the existing NeoForge event-handler registrations; `ServerLifecycleHooks.handleServerAboutToStart` gets one line calling `DebugChannelServer.installGameBusHooks()` right before the `ServerAboutToStartEvent` is posted.

Effect after v1.3.14: an op with the v1.3.14 client mod installed connects to a v1.3.14 MultiForge server. The three-line HUD (build + regions/workers/tps + worstP95/warns) populates within one second (HELLO arrives on channel-open). The chunk-border, heatmap, and pin overlays fill in as the client's SUBSCRIBE round-trips complete.

Deferred (not v1.3.14 scope):

- Permission-node gating via `multiforge.debug.view` (currently everyone in `PLAYERS` receives frames their SUBSCRIBE mask allows; per-viewer op-level filtering is a follow-up).
- Sharing the `RegionPinManager` between the `/multiforge region pin` command binder and the debug-channel pin emitter — currently each loads a fresh instance from the same JSON file, so runtime pin changes need a reload cycle to appear in the client overlay.
- Dropping HELLO's 4Hz keepalive cadence to something lighter (1Hz).

## v1.3.13 — mark `multiforge:debug/v1` channel optional so clients can connect anywhere

User reported connection rejected after installing v1.3.12 client jar:

```
Channel [multiforge:debug/v1] failed to connect: This channel is missing on the server side, but required on the client!
Client disconnected with reason: Incompatible client! Please use NeoForge 1.21.1-v1.3.12.0-beta
```

Root cause: `multiforge-client/src/main/java/net/multiforge/client/DebugPayloadRegistration.java` registered the channel via `event.registrar("1").playBidirectional(...)`, which defaults to REQUIRED. NeoForge's channel-negotiation phase rejects any connection whose peer doesn't advertise every REQUIRED channel — so the mod blocked connections to (a) every non-MultiForge server, and (b) every current MultiForge server too, because the server-side of the channel isn't wired yet on the fork.

The mod's `neoforge.mods.toml` description explicitly promises "the panel stays inert if the server does not advertise multiforge:debug/v1" — that only works if the channel is OPTIONAL.

- **DebugPayloadRegistration** — insert `.optional()` in the registrar chain: `event.registrar("1").optional().playBidirectional(...)`. Client can now connect to any NeoForge server; the debug HUD/renderers stay inert on servers that don't advertise the channel.

Follow-up (deferred): wire the *server side* of the `multiforge:debug/v1` channel on the MultiForge fork so the debug HUD actually gets frames when connected to a MultiForge server. Separate release.

## v1.3.12 — bundle `multiforge-runtime` + `multiforge-api` classes into `multiforge-client.jar`

v1.3.11 got `multiforge-client.jar` past FML's mods.toml parse, but the mod then crashed at construct-time on a stock NeoForge 21.1.249 client with:

```
java.lang.NoClassDefFoundError: net/multiforge/runtime/diagnostics/wire/DebugPayload$PinList
  at net.multiforge.client.DebugHudState.<init>(DebugHudState.java:41)
```

Root cause: the client jar contained only `net.multiforge.client.*` classes. `DebugHudState`, `DebugPayloadRegistration`, and the four renderers reference wire-protocol types from `net.multiforge.runtime.diagnostics.wire.*` (`DebugPayload` + its inner records, `DebugPacketCodec`, `DebugPacketKind`) — those classes ship in `multiforge-runtime.jar`, which is embedded as `META-INF/jarjar/multiforge-runtime-*.jar` inside the fork's universal jar server-side, but has no path onto a stock NeoForge client. The `implementation(project(":multiforge-runtime"))` gradle dep resolved the classes at *compile* time but the shipped jar's runtime classpath had nothing.

- **multiforge-client/build.gradle.kts** — new `tasks.jar { from(zipTree(...)) }` block that merges `multiforge-runtime`'s and `multiforge-api`'s class files directly into the client jar. Server-only runtime classes come along as dead code (harmless — class-loading is lazy; the client execution path never touches region/scheduler/chunk classes). Explicit excludes:
  - `META-INF/services/**` — avoids a v1.3.4-style `securejarhandler` "Invalid service type name" crash from the runtime's `SchedulerHost` SPI file landing in the client jar's module descriptor.
  - `META-INF/MANIFEST.MF` — client keeps its own manifest, no duplicate error.
  - `META-INF/maven/**` — drops the mavenLocal-published pom debris from the merge.
  - `multiforge-runtime.properties*` — pre-existing runtime-jar debris (the template file that survives runtime's `processResources` when the `filesMatching` pattern doesn't match); belongs in the runtime jar cleanup, not the client jar.

Also (same release):
- **`/multiforge help`** — new subcommand printing an intuitive one-screen reference for every `/multiforge` subcommand (worker pool / region topology / diagnostics / scanner). Same output now fires on a bare `/multiforge` too (previously printed a terse `Usage: /multiforge <config|region|…>` line). Aliases: `help`, `?`, `--help`, `-h`. `Unknown subcommand` responses now direct the user to `/multiforge help`.
- **Tab-completion for `/multiforge`** — `MultiForgeCommandBinder` now builds a full Brigadier tree instead of a single greedy-string catchall. Ops get real Brigadier autocomplete on every subcommand, argument-type checking (integer args are bounded — e.g. `config cores 1..128`, `region size 1..256`), and typed suggestions (`region mode` offers `player-only` / `full-world`; `region pin <id> <world>` and `chunks <world>` suggest the loaded dimensions via `SharedSuggestionProvider.suggestResource`). Every terminal node still routes through the same `MultiForgeCommandDispatcher.dispatch(String[], Consumer<String>)` so subcommand behavior stays centralized in the runtime.

## v1.3.11 — expand `${version}` in `multiforge-client`'s `neoforge.mods.toml`

Every release from v1.3.7 through v1.3.10 shipped a `multiforge-client.jar` with a literal `version = "${version}"` in its bundled `META-INF/neoforge.mods.toml` — FML rejects it at scan with `Illegal version number specified version` and refuses to load the mod. Reported by a user who dropped `multiforge-client.jar` into a stock NeoForge 21.1.249 client's `mods/` folder:

```
Exception message: net.neoforged.neoforgespi.locating.InvalidModFileException:
  Illegal version number specified version (multiforge-client.jar)
  at net.neoforged.fml.loading.moddiscovery.ModInfo.<init>(ModInfo.java:77)
```

Bug was invisible in server-side testing (the mod jar is never loaded there) and only surfaces on a real NeoForge client's mod scanner.

- **multiforge-client/build.gradle.kts** — new `processResources { filesMatching("META-INF/neoforge.mods.toml") { expand(mapOf("version" to project.version.toString())) } }` block. Mirrors the pattern already in `multiforge-runtime/build.gradle.kts` (which templates its own `multiforge-runtime.properties.in`). Root cause: the `net.neoforged.moddev` 2.0.78 plugin does NOT auto-configure Groovy-template expansion on `neoforge.mods.toml`.

## v1.3.5 — ship `multiforge-client` as a real mod jar + wire `/multiforge` into Brigadier

Two user-visible correctness gaps closed in the same release.

### Gap A — `multiforge-client` is now a distributable NeoForge mod jar

Prior to v1.3.5 the client debug mod lived in the repo only as source: `multiforge-client/build.gradle.kts` carried a `compileOnly` on the NeoForge `-universal` classifier (only ~1.4k of the ~8k needed classes), six of the nine `.java` files failed to compile, and the built jar contained three classes and no `FMLModType` manifest — not a mod. `docs/install.md:288` pointed users at the source directory, which is a dead link from an install doc.

- **`settings.gradle.kts`** — added `maven("https://maven.neoforged.net/releases")` to `pluginManagement.repositories { }` so the `net.neoforged.moddev` plugin resolves, and added `mavenLocal()` to `dependencyResolutionManagement.repositories { }` so the vendored fork's mavenLocal-published multiforge-runtime + multiforge-api artifacts are visible outer-side.
- **`multiforge-client/build.gradle.kts`** — replaced the compileOnly-`:universal` workaround with the `net.neoforged.moddev` plugin (`version = "2.0.78"`), which supplies a real NeoForge compile classpath (NeoForm-produced vanilla + NeoForge patches, merged). Targets `neoForgeVersion=21.1.90` from the outer `gradle.properties`. Deleted the ~40-line comment block that documented the missing wiring.
- **`multiforge-client/src/main/resources/META-INF/neoforge.mods.toml`** — dropped the `logoFile = "logo.png"` reference (no `logo.png` on disk); corrected the license field from `"Proprietary — see LICENSE …"` (stale, from pre-v1.2.0) to `"GPL-3.0-only"`; fixed the issue-tracker URL casing.
- **`.github/workflows/release.yml`** — `build-jars` job now also runs `:multiforge-client:build`; the assemble step stages the built jar into `release/` under both `multiforge-client-<v>.jar` and stable-alias `multiforge-client.jar` (matches the fork installer's pattern so docs can link `.../releases/latest/download/multiforge-client.jar`). Release-body Downloads section describes the new asset. `GRADLE_OPTS=-Xmx6G` bumped to match `scanner.yml`'s fork-build (moddev's NeoForm decompile is the largest step).
- **`docs/install.md`** — client-mod link swapped from source-dir path to stable-alias release URL, with drop-into-`mods/` instructions.
- **`RELEASING.md`** — asset enumeration extended for `multiforge-client-*.jar` + `multiforge-client.jar` (and the previously-undocumented `multiforge-installer.jar` stable alias).

### Gap B — `/multiforge` command is registered on Brigadier

Live-verified on a v1.3.4 server: an op user typing `multiforge` in chat, and the server-console typing the same, both hit `Unknown or incomplete command … multiforge<--[HERE]`. `/neoforge` worked, so Brigadier was healthy. Root cause: `multiforge-runtime/src/main/java/net/multiforge/runtime/commands/MultiForgeCommandDispatcher.java` was a pure-Java parser (`Consumer<String>` output); no code anywhere in the runtime, fork, or patches wrapped it in a Brigadier tree, constructed it, or subscribed to `RegisterCommandsEvent`. The class shipped in the runtime jar but was unreachable. Every command documented in `README.md § In-game commands` was dead.

- **`upstream/neoforge-1.21.1/src/main/java/net/multiforge/neoforge/commands/MultiForgeCommandBinder.java`** — new file. Loads `MultiForgeConfigStore` from `<serverDir>/config/multiforge-server.toml` and `RegionPinManager` from `<serverDir>/config/multiforge-region-pins.json` (both files are created on first successful mutation; missing/malformed files log a `ViolationLogger.warn` and fall back to defaults so the command tree still installs). Constructs a `MultiForgeCommandDispatcher(configStore, pins)` and registers a `RegisterCommandsEvent` listener on `NeoForge.EVENT_BUS` that binds `/multiforge` to a Brigadier tree with a greedy-string args argument. `.requires(src -> src.hasPermission(2))` restricts to ops + server console per README's "op-only" language.
- **`upstream/neoforge-1.21.1/src/main/java/net/neoforged/neoforge/server/ServerLifecycleHooks.java`** — call `MultiForgeCommandBinder.register(server)` from `handleServerAboutToStart`, gated on the same `freshInstall` flag used by `MultiForgeGlobalSystemsInit.install(...)` so a re-used GameTestServer JVM doesn't double-register the command.

Follow-up gap not in v1.3.5 scope: `/multiforge config cores N` writes to disk but the live `MultiForgeConfig` inside `MultiThreadedSchedulerHost` isn't re-plumbed to the store's `subscribe(...)` hook, so worker-pool changes still require a restart. Same pre-existing limitation as M6; separate M-milestone.

## v1.3.4 — fix `processResources` rename bug that crashed boot + fix README EULA step

v1.3.3 got the fork installer down the wire correctly, but the resulting server crashed on boot with:

```
IllegalArgumentException: multiforge-runtime.properties: Invalid service type name: 'multiforge-runtime' is not a Java identifier
  at cpw.mods.securejarhandler/cpw.mods.jarhandling.impl.SimpleJarMetadata.computeDescriptor(SimpleJarMetadata.java:47)
```

- **multiforge-runtime/build.gradle.kts** — `processResources` was calling `rename { "multiforge-runtime.properties" }` from inside a `filesMatching { }` block. In Kotlin DSL, that `rename(Closure)` resolves to the outer `AbstractCopyTask.rename` method, which runs the closure against **every file in the copy** — the closure unconditionally returns `"multiforge-runtime.properties"`, so every file got renamed to that. `META-INF/services/net.multiforge.api.spi.SchedulerHost` ended up as `META-INF/services/multiforge-runtime.properties`, which broke the SchedulerHost SPI AND crashed `securejarhandler` on boot because "multiforge-runtime" is not a valid Java identifier. Fix: replace the outer `rename` call with `name = "multiforge-runtime.properties"` on the `FileCopyDetails` inside `filesMatching`, and widen the pattern to `**/multiforge-runtime.properties.in` so the template is actually matched and expanded.
- **README.md + docs/install.md Method 1** — swapped the EULA step from `sed -i 's/eula=false/eula=true/' eula.txt` to `echo "eula=true" > eula.txt`. The fork installer doesn't seed `eula.txt`, so `sed -i` on a nonexistent file failed silently; users had to know to write it manually. Also removed the phantom `eula.txt` entry from the installer's file-layout diagram.

## v1.3.3 — `multiforge-installer.jar` stable alias points at the fork installer

v1.3.2 shipped both the working fork installer (`multiforge-1.3.2-installer.jar`, produced by `build-fork-installer` CI job) AND the broken pure-Java installer (`multiforge-installer-1.3.2.jar` + `multiforge-installer.jar` stable alias, produced by `build-jars` job). The README's `curl` command downloaded the stable alias, which resolved to the broken pure-Java installer — every user who followed the README got `Error: Could not find or load main class net.multiforge.runtime.bootstrap.Main`.

- **release.yml** — moved the `multiforge-installer.jar` stable-alias `cp` from `build-jars` (pointing at the broken pure-Java jar) into `build-fork-installer` (pointing at the working fork jar). Extended the fork installer's upload-artifact path glob to include both filenames. Reworded the release-body Downloads section to describe the fork installer's `--installServer <dir>` CLI (not the pure-Java `install --install-dir` shape).
- **README.md** — `java -jar ../multiforge-installer.jar install --install-dir .` → `java -jar ../multiforge-installer.jar --installServer .` (NeoForge installer shape).
- **docs/install.md Method 1** — same CLI swap; rewrote the "This drops" file-layout block to reflect the fork installer's real output (`libraries/net/neoforged/neoforge/<v>/`, top-level `run.sh` + `user_jvm_args.txt`, no `libraries/multiforge/` at top of tree); rewrote the "Installer CLI reference" block to describe NeoForge's actual `--installServer`/`--installClient`/`--extract`/`--help` args.

The pure-Java `multiforge-installer/` module stays around because its `build-zip` subcommand still synthesizes the Method 2 drop-in replacement ZIP. Follow-up cleanup will delete it entirely once the drop-in-ZIP flow is either fixed or dropped.

## v1.3.2 — B2 binary-patch integration + regionizer noise + Pelican egg + CI

First release where a fresh `--installServer` produces a fully-functional MultiForge server. Prior to v1.3.2 the shipped installer wrote a broken layout; v1.3.1 (the M12 boot fix) got the server past mod-loading but B2 global subsystems still failed to register.

### P — B2 binary-patch integration (the real bug fix)

`binarypatcher` (net.minecraftforge:binarypatcher:1.1.1, invoked by NeoGradle's `generateServerBinaryPatches`) runs in **whitelist mode** when `--patches` is non-empty: only classes with a matching `.patch` file in the patch dir get a binary diff generated. NeoGradle wires `--patches` = `upstream/neoforge-1.21.1/patches/` (NeoForge's own tree only), so our `multiforge-patches/**/*.java.patch` never reached binarypatcher. Classes we seed-from-base and patch (WorldBorder, Raids, LevelTicks, ServerFunctionManager, ServerScoreboard, CustomBossEvents, ChunkGenerationTask, ChunkHolder, ThreadedLevelLightEngine, ProcessorMailbox, LevelAccessor) compiled correctly into the fork jar but the shipped installer's `server.lzma` had no binary diff for them. Runtime code hit `NoSuchMethodError: 'void net.minecraft.world.level.border.WorldBorder.mfTickBody()'` at boot.

- **P.1** — New `stageMultiforgePatchesForBinaryPatcher` Sync task in `multiforge-patches.gradle` flattens `multiforge-patches/**/net/minecraft/**/*.java.patch` into `build/multiforge-patches-staging/<target-path>.patch` (the layout binarypatcher expects). `net/neoforged/**` patches excluded — they target NeoForge's own hand-written source, not vanilla, and staging them causes JPMS split-package errors. Uses `Sync` (not `Copy`) so stale destination files get cleaned.
- **P.2** — Wires the staging dir into `generateServerBinaryPatches`/`generateClientBinaryPatches`/`generateJoinedBinaryPatches` via `.getPatches().from(...)` + `dependsOn`. Live verification: `mfTickBody` string count in `output.lzma` went from 0 → 3; fresh install + boot completes with `Done (2.803s)`, zero `NoSuchMethodError`, zero `failed to register B2low`, all 8 global subsystems bind cleanly.

### R — Regionizer noise (dimensions that never load chunks)

- **R.1** — New `RegionizerEagerInit.materialiseAll(server, host)` in the fork bridge iterates `server.getAllLevels()` on `ServerAboutToStartEvent` and calls `host.regionizerFor(...)` for each. Ensures dimensions like `the_end` and `the_nether` that never see `ChunkEvent.Load` at boot get a regionizer up front. `regionizerFor` is idempotent (`computeIfAbsent`), so lazily-loaded worlds remain safe.
- **R.2** — `LevelTickDispatchProbes.noRegionizerSkip` gains a per-world `ConcurrentHashMap` sentinel: probe counter still bumps unconditionally, but `ViolationLogger.warn` fires exactly once per world (site = `"region-tick.no-regionizer-skip::" + worldId`). Removes the pre-fix log spam where every unloaded dim warned every tick, competing for a single rate-limit bucket.

### E — Pelican Panel / Pterodactyl egg

- **E.1** — New `pelican-egg.json` at repo root. PLCN_v1 schema. Startup command mirrors NeoForge's own `run.sh` (`java @user_jvm_args.txt @unix_args.txt nogui`). Install script downloads the MultiForge fork installer JAR from the latest release, runs `--installServer`, and symlinks the generated `libraries/net/neoforged/neoforge/<v>/unix_args.txt` to `/mnt/server/unix_args.txt`. 4 variables: `MULTIFORGE_VERSION` (default `latest`, resolves via GitHub API), `DOWNLOAD_URL` (template with `{VERSION}` substitution), `MC_VERSION` (display only, default `1.21.1`), `SERVER_JARFILE` (fallback name). No `LICENSE_KEY` — GPL-3, no gating.
- **E.2** — `docs/install.md` gains "Method 3 — Pelican Panel / Pterodactyl egg" section; `README.md` gains third install bullet.
- **E.3** — Release workflow attaches `pelican-egg.json` as a release asset; release-body template mentions it with a Method 3 link.

### C — Release CI + fallback

- **C.1** — New `build-fork-installer` job in `.github/workflows/release.yml` runs `./gradlew :setup :neoforge:applyMultiforgePatches :neoforge:signInstallerJar` and stages the output as `release/multiforge-<v>-installer.jar`. `continue-on-error: true` (fork build has been GHA-preempted historically); `gh-release` still publishes from `build-jars` alone if the fork job fails, via `if: always() && needs.build-jars.result == 'success'`.
- **C.2** — New `RELEASING.md` at repo root documents the maintainer's release flow: standard (tag → CI → verify), fallback if `build-fork-installer` failed (local `./gradlew :setup :neoforge:signInstallerJar` + `gh release upload --clobber`), post-release verification (`curl` the download URL, install into a temp dir, grep boot log), version bumping (gradle.properties in both outer + fork), and rollback.

### Also

- Version bump: `gradle.properties` and `upstream/neoforge-1.21.1/gradle.properties` both from 1.3.0 → 1.3.2 (v1.3.1's tag was cut without a version bump; catching up in the same commit).
- Install docs and README's "two ways" language corrected to "three ways" now that the Pelican egg is a documented method.

### Deferred past v1.3.2

- MC 1.21.2+ / Fabric support
- Top-20 mod compat matrix + 24h ATM10 soak
- `multiforge-client` gradle wiring via NeoForge `moddev` plugin
- Fork-compile CI stability if GHA still preempts even on ubuntu-24.04-large
- v1.3.0 GHCR package deletion (still user's UI action)

## v1.3.1 — M12 live-boot fix + Docker/GHCR removal

- **fix(m12):** `DispatchingEventBus.addListener(Consumer)` family broke NeoForge's ASM consumer-type introspection ("Failed to resolve consumer event type: RoutingListenerWrapper@…") because a plain wrapper class doesn't carry the invokedynamic lambda bootstrap NeoForge inspects. Fix: pass the raw Consumer through unwrapped for the addListener family; `@DispatchDomain` routing still applies to `@SubscribeEvent` methods registered via `register(Object)`. Unit tests couldn't catch this — surfaced only in live server boot.
- **chore:** removed Docker + GHCR support entirely. The published image was never wired to actually boot a server (bundled the installer but no server main class). Users install via Method 1 (fresh installer JAR) or Method 2 (drop-in replacement ZIP).
- **docs(install):** new `docs/install.md` guide covering both install methods with EULA, config, systemd, rollback, troubleshooting.
- **chore:** removed the `sync-downloads-repo` workflow (obsolete post-GPL-3).

## v1.3.0 — Full B3 (per-region entity/block-tick) + M12 (event routing)

The final two blueprint milestones needed for a completely working product: the entity-AI hot loop finally runs on region workers (the whole point of parallelization), and event dispatch honors `@DispatchDomain` transparently for every listener.

### B3 (M13) — Per-region entity, block-entity, and scheduled block/fluid tick wiring

Prior state: v1.2.0's `RegionizedTickCoordinator.dispatchLevelTick` ran the residual per-level tick body (`entityTickList.forEach(::tickNonPassenger)`, `blockEntityTickers.tick()`, `blockTicks.tick` / `fluidTicks.tick`, `chunkSource.tick`) on the main server thread via a trailing `vanillaBody.run()`. Region workers only handled chunk loading + globals. Full B3 pulls the residual work into per-region phase bodies and removes the trailing call.

- **B3.0** — Design doc `docs/design/m13-b3-region-tick.md` (819 lines) + correction to `docs/blueprint.md:512-516` (§M8 sub-step 6b was incorrectly marked DONE — 6b landed only the fan-out barrier, not the actual per-chunk decomposition).
- **B3.1** — Runtime foundation: `ChunkHolderManager.holdersOwnedBy(RegionId)`, `HolderManagerRegionData.blockEntityTickers` per-region slice, `TickingBlockEntityRef` MC-free abstraction, `Region.ownedChunkSnapshot()` via `RegionChunkSource` functional interface (avoids region↔chunk package cycle), split/merge redistribution invariance.
- **B3.2** — `BLOCK_FLUID_TICKS` phase wired: `ScheduledTickRunner` interface + `ScheduledTickRunnerBridge`; thin patches for `ServerLevel.mfTickBlockFluidTicksForChunk` + `LevelTicks.mfContainerForChunk` (per-chunk drain never touches neighbor's entries).
- **B3.3** — `ENTITY_AI` phase wired: `EntityTickRunner` + `EntityTickRunnerBridge`; `ServerLevel.mfTickEntitiesForChunk` extracts the `entityTickList.forEach` iteration; `OwnerToken` correctness guard warns + skips on wrong-owner; `MIGRATING`-state entities skipped.
- **B3.4** — `BLOCK_ENTITIES` per-region phase wired **layered after** the existing global-only `phaseGlobalSystemsTick`: `BlockEntityTickRunner` + `VanillaTickingBlockEntityAdapter` + `BlockEntityTickerBridge`; `Level.updateBlockEntityTicker` routes into the owning region's slice; `Level.tickBlockEntities` guarded to skip when regions handle it.
- **B3.5** — Removed trailing `vanillaBody.run()`. `dispatchLevelTick` refactored to the frozen target shape from `docs/design/global-region.md:773-793`. Three fallbacks (bootstrap-skip, no-regionizer-skip, dispatch-failure) now `ProbeRegistry.bump` + `ViolationLogger.warn` — visible, not silent (v1.2.0's naive removal `a4c6bd9` was reverted precisely because it was silent). `git grep vanillaBody upstream/neoforge-1.21.1/src/main/java/net/multiforge/` returns zero.

### M12 — Transparent event-bus routing

Prior state: `@DispatchDomain` + `@Ordering` annotations existed in `multiforge-api/` but `IEventBus.post` ignored them.

- **M12.0** — Design doc `docs/design/m12-event-routing.md` (697 lines). Discovered via `javap` decompile of `net.neoforged:bus:8.0.1` that `EventBus.registerListener` is private — so `DispatchingEventBus` does its own `@SubscribeEvent` reflection scan + `addListener` rather than intercepting the internal path.
- **M12.1** — Runtime dispatcher: `AnnotationScanner` (3-tier: method → class → EventTypeDomainMap → LEGACY_SERIAL), `DomainDispatcher` (full decision tree), `DispatchExecutor` (MC-free interface), `RoutingListenerWrapper`, `DispatchingEventBus` (implements `IEventBus`), `AsyncEventPool` (bounded, `-Dmultiforge.event-async-pool.size` configurable). Added `net.neoforged:bus:8.0.1` as explicit runtime dep.
- **M12.2** — Fork bridge: `LazyDispatchingEventBus` (extends dispatcher, lazy `attachExecutor` via CAS) so `NeoForge.EVENT_BUS` can be initialized at class-load before MultiForge is installed; `SchedulerBackedDispatchExecutor` implements `DispatchExecutor` over `MultiThreadedSchedulerHost` (`enqueueRegion` via `RegionizedTaskQueue.queueChunkTask`, `enqueueGlobal` mirrors host's own pattern, `enqueueAsync` forwards to `AsyncEventPool`, `resolveEventLocation` pattern-matches ~14 event base classes). Patch: `multiforge-patches/09-events/net/neoforged/neoforge/common/NeoForge.java.patch` (first patch targeting NeoForge's own hand-written source; small `multiforge-patches.gradle` infra fix to resolve per-patch apply-target directory). `-Dmultiforge.event-dispatch=off` safety valve. `MultiForgeGlobalSystemsInit.install()` attaches the executor at `ServerAboutToStart`.
- **M12.4** — `EventTypeDomainMap` — 32 default entries covering the highest-value NeoForge events (tick/lifecycle/spawn/death/interaction/chat/command/server-lifecycle). Class-hierarchy walk in `lookup()` handles subclasses without explicit entries.

### /67 round-6 findings from v1.2.0 — all already fixed

CRITICAL F1 (silent tick disable from initial B3 attempt) reverted as `7b68c27`. Six HIGH findings (add-then-check races in `addSettledListener` + `enqueueOutbound`, `BossEvent`/`Scoreboard` global-worker reentry, installer fail-open, scanner R03/R09 gaps, `Entity.onPositionChanged` double-fire) all fixed inline before v1.2.0 shipped.

### v1.2.0 addendum — the license flip

The v1.2.0 shape shipped a re-license from proprietary to GPL-3.0-only (`f91b732`) — omitted from the v1.2.0 changelog entry below. Full removal of `multiforge-license/`, `multiforge-license-cli/`, Ed25519 signing infrastructure, and every `MULTIFORGE_LICENSE` env/token reference. `CLAUDE.md` rule #1 flipped. `README.md` rewritten. Repo public on GitHub.

### Deferred past v1.3.0

- **X.4** client HUD manual smoke on live NeoForge client (needs live client)
- **X.1/X.2/X.3/X.8** actual bench evidence collection — scripts landed under `docs/verification/m456/`, operator runs the benches
- B3 + M12 live smoke on the operator's workstation (unit tests + fork compile green; live server run recommended before production use)
- `multiforge-client` gradle wiring via NeoForge `moddev` plugin
- Fork-compile CI GHA-preemption (advisory, needs beefier runner)
- Scanner CI empty-SARIF-on-exit-1 anomaly triage
- Top-20 mod compatibility matrix
- 24-hour ATM10 soak test
- MC 1.21.2+ / Fabric support
- OSS onboarding polish (CONTRIBUTING.md, CODE_OF_CONDUCT.md, SECURITY.md)

## v1.2.0 — M4 + M5 + M6 landing

### M4 — Entity migration (`multiforge-patches/05-entity-migration/`, `06-networking/`)

- **A1** — Runtime hardening: `EntitySnapshot.payload` moved from `String`-stub to `CompoundTag` NBT + `passengers: List<EntitySnapshot>` for whole-tree capture; `EntityRegistry.retiredRefs` cache (ConcurrentHashMap + `ScheduledExecutorService` 200-tick TTL) so stale-UUID cross-region tasks resolve deterministically to `RETIRED`; `MigratingEntityRef.beginPassengerTreeSnapshot` DFS + single-pass CAS with abort-and-restore on any failure; `EntityMigrationCoordinator.completeAt` refuses destination insert until target holder ≥ `BORDER` via new `ChunkHolderManager.scheduleWhenHolderAt`; `ProbeRegistry.recordMigration` hooks + violation emit on abort.
- **A2** — Vanilla `Entity.setPosRaw` / `onMove` / `teleportTo` / `changeDimension` hop patches; `PersistentEntitySectionManager.onMove` swaps to `MigratingEntityRef.updateLocation`; `ServerLevel.addFreshEntity` funnels through `EntityRegistry.register`; 500-mob cross-region stampede + 5-deep passenger stack stress test.
- **A3** — Networking: `ServerGamePacketListenerImpl.handleMovePlayer` triggers `beginMigration` on cross-region move (blocks Vanilla `setPos` while `MIGRATING`); `Connection.send` queues packets to `MigratingEntityRef.pendingOutbound` during migration, drained in FIFO order via new `addSettledListener`; `PlayerList.placeNewPlayer` wires `PlayerJoinCoordinator` Netty→global→spawn-chunk-region hop end-to-end.
- Correctness fix: `MigratingEntityRef.forceTerminalFromMigrating` (single-CAS `MIGRATING`→`RETIRED`) replaces the old two-step `abortMigration()`-then-`retire()` that could fire settled-listeners twice.

### M5 — Global subsystems (`multiforge-patches/08-globals/`)

- **B1** — `GlobalSystems.tickAll` wired at phase 4 (`BLOCK_ENTITIES`) of the synthetic global region's tick body.
- **B2 low-risk (5)** — `WeatherSystem`, `TimeSystem`, `WorldBorderSystem`, `ScoreboardSystem`, `BossEventSystem`. Wrap-and-rename pattern on each Vanilla `tick()`; `GlobalSystemsBridge.xxxReady()` early-return guard.
- **B2 high-risk (3)** — `RaidsSystem` (raider spawn routes via `EntityMigrationCoordinator.spawnInDestRegion`, never direct entity-list touch); `DragonFightSystem` (new `TicketType.DRAGON` pins end-podium chunks; cross-region effects for portal/egg drops); `CommandDispatchSystem` (single-region commands → caller's region; multi-region → global; cross-region `/tp` → A3's networking hop).

### M6 — Tooling

- **C1** — Client debug mod (`multiforge-client/`): `@Mod("multiforge_debug")` scaffold + 4 renderers (HUD, chunk-border, heatmap, pin) + 5 server-side emitters (heartbeat, region-map, violation, pin-list, TPS histogram). See [docs/design/client-debug-protocol.md](docs/design/client-debug-protocol.md).
- **C2** — Mod-safety scanner (`multiforge-scanner/`): ASM 9.7 bytecode walker with 12 rules (R01-R12, see [docs/design/scanner-rules.md](docs/design/scanner-rules.md)). JSON + SARIF v2.1.0 emitters. `.multiforgeignore` fingerprint suppression.
- **C3** — 8 new operator docs: [concurrency-contract](docs/concurrency-contract.md), [scheduler-api](docs/scheduler-api.md), [events](docs/events.md), [legacy-compat](docs/legacy-compat.md), [mod-porting](docs/mod-porting.md), [debugging-violations](docs/debugging-violations.md), [perf-tuning](docs/perf-tuning.md), [certification](docs/certification.md). New `/warn` and `/certify` commands.
- **C4** — Ops hardening: Docker healthcheck real (mcstatus server-list-ping, no `|| exit 0`); real OTEL exporter honoring `-Dmultiforge.otel.endpoint` (hand-rolled OTLP-HTTP, non-blocking on region worker); installer Ed25519 signature check + `--require-signed` flag (default `true` for release builds, fails closed on missing `.sig`); bench `:atm10` fetch helper; scanner CI workflow (`.github/workflows/scanner.yml`).

### /67 round-6 review — CRITICAL + 6 HIGH findings, all fixed

- **CRITICAL (fork B F1)** — reverted the initial B3 commit (`a4c6bd9`). Removing the trailing `vanillaBody.run()` silently disabled `entityTickList.forEach(this::tickNonPassenger)`, `blockEntityTickers.tick()`, scheduled block/fluid ticks, and `serverChunkCache.tick()` on the MultiForge-installed path. Region workers' `BLOCK_FLUID_TICKS` and `ENTITY_AI` phases have no production wiring yet (only tests set them). Full B3 (per-region entity/block-tick wiring) is deferred to a follow-up milestone.
- **HIGH (fork A)** — `addSettledListener` + `enqueueOutbound` add-then-check races. Fixed with re-check-after-add + `FiredOnceListener` at-most-once wrapper.
- **HIGH (fork B F2)** — `BossEventSystem`/`ScoreboardSystem` `tryRoute` deferred same-thread mutations to next tick's mailbox drain when caller was already on the global-region worker; Vanilla's return-after-mutate contract broken. Fixed via `GlobalRegionThreadMarker` ThreadLocal; same-thread reentry runs inline.
- **HIGH (fork C, 3)** — installer fails-open when `.sig` resource missing (fixed with `--require-signed` flag + `SignatureCheck` fail-closed); scanner R03 missed polymorphic Future receivers (fixed with per-scan `TypeHierarchy` index); R09 disk-I/O allowlist missed common idioms (fixed by extending to `read*/write*` prefixes across `java/io/*Stream` + `java/nio/channels/*Channel` + wrapped-stream cases).
- **HIGH (fork D)** — `Entity.onPositionChanged` fired twice per move-tick (both `setPos` post-call and `setPosRaw` post-call hunks bound the hook); dropped the outer hunk, kept the inner funnel.

### Phase X

- **X.5** — `:multiforge-scanner:test` green (12/12 rules, R07-R12 tests + report emitters + ignore-file).
- **X.6** — 8 new C3 docs pages linked from `docs/README.md`.
- **X.7** — /67 round-6 (4 lenses in parallel forks); findings fixed as listed above.
- **X.1/X.2/X.3/X.8** — bench-verification harness scaffolded under [docs/verification/m456/](docs/verification/m456/) + [multiforge-bench/verification/m456/](multiforge-bench/verification/m456/) with `--dry-run` smoke passing; actual bench evidence collection deferred to the operator per that README's "How to run" runbook (needs a live MC server + physical infrastructure).
- **X.4** — client HUD sanity requires a live NeoForge client; pending manual operator test.

### Deferred past v1.2.0

- Full B3: per-region entity + block/fluid-tick wiring into the `ENTITY_AI` / `BLOCK_FLUID_TICKS` scheduler phases so the trailing `vanillaBody.run()` can be removed cleanly.
- Phase X.1/X.2/X.3/X.8 actual bench evidence collection (scripts + docs are landed; runs are the operator's).
- Phase X.4 manual client HUD smoke test.
- `multiforge-client` gradle wiring via the NeoForge `moddev` plugin so `./gradlew :multiforge-client:compileJava` passes through the ordinary build (currently verified only by direct javac against the fork's built classes, per the module's own build.gradle.kts commentary).

## v1.1.1 — M9 chunk-system port (CI stabilization)

Follow-up: fork-compile CI job continuation flag; race fixes in AutoSaveRunner + PhasedRegionTickBody tests.

## v1.1.0 — M9 chunk-system port

Per-region `ChunkMap` / `DistanceManager` / `ThreadedLevelLightEngine` / `RegionFile` facades; `ChunkHolderManager` + `NewChunkHolder`; `AutoSaveRunner` + `RegionJournal` WAL; MCA I/O; Vanilla-parity semantic NBT diff.

## v1.0.0 — M8 scheduler landing

Regionized tick pipeline; `ThreadedRegionizer` + `TickRegionScheduler` + `PhasedRegionTickBody` + `RegionizedTaskQueue`; `RegionListener` merge/split hooks.

## v0.9.0-m9 → v1.0.0

M0–M8 foundational milestones.
