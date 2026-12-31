# Handoff: where MultiForge stands (2026-12-27, updated after #204/#205)

Written for the next agent (Jarvis / Claude Code). Rebuilt from the ZCode "MultiForge" session
(last run 2026-12-08) and ZCode's project notes. ZCode ran on GLM; from here on work happens in
Claude Code. House rules are in CLAUDE.md, CONTRIBUTING.md and RELEASING.md; this file is state.

## The two release lines
| Line | Branch | Tags | Latest |
|---|---|---|---|
| Minecraft 1.21.1 (ATM10) | `develop` → `main` (PRs, required checks on `main`) | `v1.X.Y` | **v1.14.2** (2026-12-11, NeoForge 21.1.268) |
| Minecraft 26.1.2 (ATM11) | `port/26.1.2` (worktree `~/MultiForge-port`) | `mc26.1.2-v2.X.Y-alpha.N` | **mc26.1.2-v2.0.0-alpha.8** (2026-12-13, prerelease) |

The 26.1 line is a separate MC version: **never merge `port/26.1.2` (or branches built on it) into
`develop`/`main`.** Fixes move between the lines as backports.

## What the last session did (2026-12-08)
- A player on the live ATM10 server reported that "Upgrade: Pollen Sieve" wouldn't go into an
  Advanced Beehive. Root cause was MultiForge's: `DispatchingEventBus.register(Object)` had no
  `java.lang.reflect.Method` branch, so FML's per-method registration of mixed-bus
  `@EventBusSubscriber` classes was silently dropped (Productive Trees' `EventHandler` among them).
  The 26.1 line already had the fix (c01e1077); backported in PR #117.
- Released **v1.12.8** (PRs #117, #118, #119; tag on 2c97322e) and updated the live ATM10 server
  from 1.12.6 to 1.12.8 with no players online (procedure below).
- The post-tag nightly then failed once in the strict-mode swarm: the tick barrier still threw at
  the 500 ms dispatch deadline instead of #102's 10 s strict fatal bar. Fixed in PR #120
  (`fix/strict-dispatch-overrun-fatal-bar`), CI and a branch nightly green; **merged into
  `develop` on 2026-12-09**, not released yet.

## What the 2026-12-09 Claude Code session did
- Released **v1.12.9** (#123 bump, #126 develop → main, tag on main 60f91672): #120's strict
  barrier fix. Release-candidate nightly green; the updater install and boot check passed.
  The live ATM10 server is still on v1.12.8; updating it is Ari's call.
- **#124** merged into `port/26.1.2`: the 26.1 line had neither half of the strict fatal bar
  (#102 watchdog, #120 barrier). Both are now there.
- **#111** (ATM11 egg) rebased onto `port/26.1.2` (4 commits), retargeted there and merged.
- **#125** (`fix/backport-cross-region`) rebased onto develop; the v1.13.0 bump was dropped, and
  so was its parity-gate commit (already on develop as 601f8fae). Patch conflicts were hunk
  headers in `Level.java.patch` only. CI and a branch nightly (parity gate, scenarios, strict swarm) green; merged into develop.
- Released **v1.13.0** (#128 bump, #130 develop → main, tag on main 0bfa95fb) with #125.
  Release-candidate nightly green; a fresh updater install boots on 1.13.0.
- Released **mc26.1.2-v2.0.0-alpha.3** (#129 bump, tag on `port/26.1.2` be12022e) with #124 and
  #111. Branch nightly green; prerelease, `latest` stays on v1.13.0; a fresh install boots on JDK 25.

## ATM10 outage and v1.13.1 (2026-12-10, Claude Code with Ari's explicit authorization for 60622)
- **Outage:** the live ATM10 server was down from 2026-12-09 05:42 UTC. The CraftyController
  container restarted abruptly at 05:45 (logs of the server, Crafty and syslog just stop; no crash
  report, no OOM in the cgroup). Crafty had **no autostart unit**, so neither the panel nor its
  auto-start servers came back. Fixed: `/etc/systemd/system/crafty.service` (enabled, runs
  `main.py -d` as `crafty`). Why the container restarted is not visible from inside it; 60622 is
  not on `proxmox-host`'s cluster. Disk IO inside 60622 was very slow afterwards (1-2 MB/s reads).
- **MultiForge bug found in an older crash** (2026-12-08 06:11, v1.12.6): Mekanism's
  `MultiblockManager.markTicked` appends to an unsynchronised `ArrayDeque` on every tick;
  parallel region workers corrupted it until `OutOfMemoryError: Requested array size exceeds VM
  limit`. Fixed in #132: block entities in `-Dmultiforge.serialBlockEntityPackages` (default
  `mekanism.`) tick on the server thread after the regions. Released as **v1.13.1** (#133, #134).
  The 26.1 line likely needs the same backport.
- **Live server now:** ATM10 **8.6** (was 7.1) on MultiForge 1.13.1 (was 1.12.8). Ari's extra
  mods carried over: WorldEdit, Simple Voice Chat, inv_view, Noisium, Chunky. Config was overlaid
  (pack files replaced, extra files kept). Rollback material in
  `/var/opt/minecraft/backups/atm10-pre-update-20261210/`: `pre-update-tree/` (old mods, config,
  kubejs, defaultconfigs, local, datapacks, run.sh, server.properties, json lists) and
  `incremental-since-2026-12-08_19-05.tar.zst` (every file changed after Crafty's full backup
  `backups/c27b8b65…/baa6f21c…/2026-12-08_19-10-13.zip`). MultiForge rollback: updater `--rollback`.
- **ATM10 8.7 was blocked** (Curios 9.6.1 / Compact Machines 7.0.89 need NeoForge ≥ 21.1.265 /
  21.1.267); **unblocked by v1.14.0** (below). The live server is still ATM10 8.6 on v1.13.1.

## ATM11 / 26.1 work (2026-12-10, Claude Code, autonomous run)
- **Gap audit 1.21.1 → 26.1.** Since the port branched (8eb2d20c) five develop fixes were missing
  on `port/26.1.2`; #125's cross-region fixes and FakePlayer/effects/strict-bar already had port
  equivalents (#125 was a backport *from* the port). Ported: **#136** (88a74631 onLoad before the
  first region tick, 4e837c37 modded first tick on the server thread, e9e4a383/#132 Mekanism serial
  block-entity ticks), **#137** (97612716 PROXY local status, 601f8fae parity-gate end state).
  26.1's `AbstractSkeleton` needs no patch (goal reassessment is in `onEquipItem`, behind the
  `LivingEntity.setItemSlot` guard).
- **ATM11 bot swarms now work.** MCProtocolLib bots could never join a modded 26.1 server (modded
  data-component ids); **#138** drops undecodable packets. **#141** `-PrconTimeout`: a `/tp` into
  fresh ATM11 terrain blocks the server thread > 30 s on stock too. **#142/#143** (both lines): a
  failed bench run's `System.exit` skipped `close()`, so server JVMs were orphaned, kept ticking in
  the bench dir, corrupted the next world ("Overworld settings missing") and skewed every later
  measurement. Check `pgrep -ax java | grep unix_args` before trusting a local bench number.
- **First real ATM11 crash found and fixed:** Ex Machina (inside Mo' Red) mutates one server-wide
  `HashMap` from `NeighborNotifyEvent`/`VanillaGameEvent` listeners (region-domain events) →
  `ConcurrentModificationException`, "Exception ticking world", ~4 min into a 30-bot run.
  **#139** adds a built-in classification table to `ModSafetyClassifier` (`exmachina = legacy`;
  operator config and the mod's `multiforge_safety` win). Backported to 1.21.1 as **#140** (merged
  into develop, unreleased). New mods with this pattern go in `ModSafetyClassifier.BUILT_IN`.
- Local ATM11 pack: `~/mf-packs/atm11-0.16.0-beta` (ServerFiles-0.16.0-beta.zip, sha256 `3ae826a6…`,
  the Pelican egg's PACK_URL). Run:
  `./gradlew :multiforge-bench:swarm -Pplayers=30 -Pticks=12000 -Pspread=512 -PrenderDistance=6
  -PrconTimeout=180 -PmodpackDir=$HOME/mf-packs/atm11-0.16.0-beta -PextraJvmArgs=-Xmx12G
  -Pinstaller=<fork installer> [-Pserver=stock]` with JDK 25. The port fork workspace is set up
  on AriPC (`upstream/neoforge-26.1.2`, `setup` takes ~2 min with a warm cache; GameTests ~3 min).
- **Released mc26.1.2-v2.0.0-alpha.4** (#144, tag on `port/26.1.2` 4f5529d8): #136–#142.
  Branch nightly green, release workflow green, a fresh updater install boots on JDK 25.
  Measured (AriPC, ATM 11 0.16.0-beta, 30 bots, 10 min, spread 512, view 6): MultiForge 11.9 TPS /
  74 ms mean vs stock 10.3 TPS / 82 ms; one region formed, so stability rather than speed-up.
- Since alpha.4, merged, unreleased: **#145** (port) / **#146** (develop): `Entity.remove` of an
  entity in no level's storage (worldgen discards on `Worker-Main`) is done in place instead of
  rerouted. On 1.21.1 the 05-entity-migration Entity patch's context had to follow the 01 change.
  **Released v1.13.2** (#148 bump, #149 develop → main, tag on main ff30a8ef) with #140, #143, #146.
  Release-candidate nightly green; a fresh updater install boots on 1.13.2. The live ATM10 server
  stays on 1.13.1 (Ari's call; it likely has no Mo' Red).
- Multi-region ATM11 stress (30 bots, spread 2048, view 6): ATM11 worldgen saturates AriPC. Stock
  NeoForge was watchdog-killed early (server thread in `ServerChunkCache.getChunk` → `managedBlock`);
  MultiForge ran the full 10 min (10.2 TPS) and hit the same stall at the end. Not a MultiForge bug,
  but a real player spread that wide on a weak host will hit it on any server. Spread 512 is the
  useful local setting.
- **Modded-block churn found the real ATM11 hot spot.** `-PmodBlocks=true` (#151) keeps setting
  random modded blocks (one mod at a time) beside each bot; `-Pwalk=false` keeps far-apart bots in
  separate regions. 12 bots at spread 3000 → 12 regions. Under that load Ex Machina as `legacy` was
  54% of all serial-lane dispatches. **#152** adds `ModSafety.DEFERRED` (`deferred`): listeners of
  such a mod posted on a region worker go through `SerialLane.defer` (server thread after the
  regions, no wait); Ex Machina's built-in entry is now `deferred`. Mean tick 36.5 → 19.7 ms, p99
  75.6 → 25.4 ms, hand-offs 639k → 176k, overruns 6 → 0. Not backported: 1.21.1 keeps `legacy`
  for exmachina (safe; ATM10 likely has no Mo' Red). The churn excludes test/debug blocks
  (`sfm:test_barrel_tank` throws on creation, on stock too).
- **Released mc26.1.2-v2.0.0-alpha.5** (#153, tag on `port/26.1.2` 632f1ae5): #145, #151, #152.
  Branch nightly green; a fresh updater install boots on JDK 25.
- **Next ATM11 perf step:** the serial lane is now led by `BlockDropsEvent` (~300k/10 min, partly
  the bots' own breaking), `ItemAttributeModifierEvent` (~176k), then many mods at 20–65k each
  (utilitarian, apothic_attributes, neovitae, thaumaturge, curios…). The safe route is auditing
  those listeners and registering them with `EventTypeDomainMap.registerAudited(event, REGION,
  listenerClasses…)`, or `deferred` per mod where they only record. Probe file:
  `<outputFile>.probes.txt`, keys `event.dispatch.serial.mod.*` / `.event.*`.
- Housekeeping: Dependabot #73/#112/#114/#115 merged (develop CI green after); #113 (Spotless 8)
  and #116 (Gradle 9 wrapper) closed: the outer 1.21.1 build stays on Gradle 8 on purpose. Merged
  local branches and stale Dependabot remote branches deleted. Kept `experiment/rebase-21.1.234`
  (reference for the 21.1.268 rebase) and `origin/release/1.21.x` (the port's branch point).
  Issues are disabled on the repo.

## v1.14.0: fork on NeoForge 21.1.268 (2026-12-10, Claude Code, autonomous run)
- **Homies reports / issues:** none exist. Jarvis's Homies watcher writes to
  `~/Projects/homies-reports/<date>-<id>/` on AriPC; that directory has never been created, and
  GitHub issues are disabled on the repo. Work came from this file's priorities instead.
- **Fork rebase 21.1.251 → 21.1.268** (#155): NeoForge's `1.21.1` branch has no per-build tags;
  the build number is the branch's commit count (base `6c69a6559` = 9600 commits = .251,
  `2ffbdab6d` = 9617 = .268). Applied `git diff 6c69a6559 2ffbdab6d` with
  `git apply -p1 --directory=upstream/neoforge-1.21.1 --reject`: one reject (`tests/build.gradle`),
  none in MultiForge's patch set. The fork's own Gradle moved to 9.8.1 (upstream); MultiForge pins
  the wrapper's `distributionSha256Sum`, so that line had to be updated (to gradle.org's published
  value). The outer build stays on Gradle 8. Note `testframework/.../AbstractTest.java.rej` is a
  stale file committed with the original vendoring, not from this rebase.
- Verified: 240/240 GameTests hybrid + strict (CI floor 216 → 240), parity gate PASS vs stock
  21.1.268 at 1/4 workers, ATM10 8.7 (468 mods) boots like stock (same 101 pack ERROR lines,
  0 refused mods). **Released v1.14.0** (#156, #157, tag on main c4aa94fa); release-candidate
  nightly green incl. the updater moving 1.13.2 → 1.14.0; a fresh install boots.
- ATM10 8.7 server files: `https://mediafilez.forgecdn.net/files/10130/202/ServerFiles-8.7.zip`
  (sha256 `328782f7…b9960`), unpacked at `~/mf-packs/atm10-8.7`. CurseForge file ids come from
  `https://api.cfwidget.com/minecraft/modpacks/all-the-mods-10` (client zips only; the server pack
  is an "additional file" with a nearby id, path `files/<id/1000>/<id%1000 unpadded>/<name>`).
- **Bench tooling backported to 1.21.1** (#159): tolerant bot codec, `-PrconTimeout`,
  `-PmodBlocks`, `-Pwalk=false`, and NeoForge negotiation + the `mftest_channels` fixture (1.21.1's
  handshake has the same shape for bots). First real-bot ATM10 run (v1.14.0, 12 stationary bots,
  spread 3000, modded-block churn, 10 min): 12/12 joined, 13 regions, 19.4 TPS, 20.8 ms mean,
  0 ownership violations, clean stop.
- **Perf follow-up (ATM10):** 1.44M serial-lane posts in that run, led by XyCraft Machines'
  `CollectorBlockEntity.onItemTick` on XyCraft's own `ItemEntityTickEvent` (fired every item-entity
  tick; 6.2M dispatches). The body reads XyCraft's per-level `FastVolumeLookup` and inserts into
  collector block entities possibly in other regions, so it must stay serial; the cost is the
  hand-off even when its game-time throttle returns at once. Options: a `deferred`-style mode
  (exists on the 26.1 line only, #152) is not safe here because the listener edits the item entity
  and the collector; better would be posting the event on the server thread only for items near a
  collector, which needs XyCraft's cooperation or a targeted patch. Next hot spots:
  `EnderManAngerEvent` (1.5M), `EntityConstructing` (845k), Curios (819k).
- Dependabot #158 (awaitility 4.4.0, test-only) merged.

## ATM10 8.7 soak on v1.14.0 (2026-12-10)
- **A clean hour.** `/tmp/run-atm10-soak.sh` shape: `:multiforge-bench:swarm -Pplayers=16
  -Pticks=72000 -Pspread=3500 -PrenderDistance=6 -PrconTimeout=240 -PmaxTickTime=-1 -PmodBlocks=true
  -PmodBlockPeriodMs=1000 -Pwalk=false -PmodpackDir=~/mf-packs/atm10-8.7 -PextraJvmArgs=-Xmx20G`
  with `-Pinstaller` = the v1.14.0 release installer. Run 5: 16/16 bots connected all hour, 17 regions,
  28,394 modded blocks churned, 0 ownership violations, 0 limbo, clean stop; 15.0 TPS over the last
  10 minutes (60 ms mean), 136 region overruns.
- **Four earlier runs stopped on mod bugs the churn exposed, none MultiForge's**, each reproduced on
  stock 21.1.268 with `:multiforge-bench:console -Pserver=stock -PmodpackDir=…` (#162) or Vanilla's own
  `validateBlockState`: EvilCraft display stand NPE (bare stand ticks), Copycats `wrapped_copycat`
  and SFM test block (block entity rejects its own block), Draconic chaos crystal leaving its block
  entity under a Reliquary pedestal (ClassCastException). The churn now uses only blocks with an item
  model, clears each slot to air first, and skips those blocks (#164, #166; 26.1: #165, #167).
  `-PmaxTickTime=-1` (#161) keeps the watchdog from killing soaks during bot placement, where a
  `/tp` into fresh ATM10 terrain generates synchronously for >60 s (stock too).
- **Perf follow-up:** XyCraft's `ItemEntityTickEvent` is already *deferred* on this line (27.7M
  deferred posts/hour; the `event.dispatch.serial.*` probes count them again when they run on the
  lane, so read `event.dispatch.deferred*` too). Real worker waits: 5.2M hand-offs/hour, led by
  `EnderManAngerEvent` (BWG, Undergarden, Occultism, Curios listeners; Undergarden's sets targets on
  nearby endermen, so it cannot go to the region as is), `EntityConstructing` (Curios,
  PneumaticCraft). TPS fell from ~19 (10-min run) to 15 over the hour; next step is a spark profile
  saved locally (`spark profiler start … --save-to-file`, no upload) during a soak to split server
  thread time between deferred posts, the bench's ~32 RCON commands/s, and region overruns.

## ATM11 0.17.0-beta on alpha.5 (2026-12-10)
- ATM11 **0.17.0-beta** (2026-12-09, 310 mods, same NeoForge 26.1.2.130: no rebase needed; adds
  Extended Crafting, Packing Tape, Dank Storage, RFTools Storage…). Server files:
  `https://mediafilez.forgecdn.net/files/10158/395/ServerFiles-0.17.0-beta.zip` (sha256
  `239892bd…f8d2af`), unpacked at `~/mf-packs/atm11-0.17.0-beta`.
- 30-minute churn swarm on the alpha.5 release installer (16 stationary bots, spread 3500, churn 1 s,
  `-PmaxTickTime=-1`): 16/16 connected throughout, 16 regions, 19.1 TPS (29.6 ms mean), 21,254 modded
  blocks set, 0 ownership violations, 0 limbo, clean stop. Pelican's ATM11 server (pack 0.16, alpha.2)
  is untouched; moving it to 0.17 + alpha.5 is Ari's call.

## ATM10 perf: hot regions, EnderManAngerEvent, violation stacks (2026-12-10)
- **Homies:** `~/Projects/homies-reports` created, still empty. On the Jarvis VM (`ssh
  jarvis@100.104.112.17`) `jarvis.db` has no `homies_reports` table and `db.py` doesn't define it;
  the journal shows only "Homies guild detected". Reported to Jarvis; it's Jarvis code.
- **Profile** (90-min ATM10 8.7 soak on v1.14.0, JFR `settings=profile` 30 min, local only; parse
  with `jfr print --events jdk.ExecutionSample --stack-depth 12 | ~/mf-tools/jfr_stream.py` or
  `jfr_callers.py` — never `--json`, which was 28.8 GB): the server thread was 43% of all samples,
  each of 32 workers 2–3%. 210k region ticks ran on it as **hot** regions
  (`region-tick.inline.hot`): the rule moved any region whose serial-lane hand-offs cost > 5 ms for
  20 ticks, whatever its own compute. **#171**: a region now goes hot only when its hand-offs also
  exceed its own tick time, and goes back when they fall under ¼ of the threshold or ½ its own time.
- **#169**: NeoForge 1.21.1 posts `EnderManAngerEvent` before Vanilla's view-cone test for every
  player near every enderman each check (6.1M dispatches/hour). On a region worker the post is now
  skipped for a player outside the cone (Vanilla answers false then). 26.1 already posts after the
  look check, so the port needs nothing.
- **#170**: `-Dmultiforge.violations.stacks=true` attaches the calling stack to logged violations.
  It traced the soak's `addFreshEntity` reroutes into chunk [0, 0] to Ice and Fire's
  `SeaSerpentEntity.updateScale`, which adds its part entities before positioning them (they move
  to the serpent on their next tick). The reroute is correct; it's a mod quirk, not a MultiForge bug.
- **Result** (same 90-min soak and JFR window, develop e7b839ee vs v1.14.0): server thread 43.2% →
  29.4% of CPU samples, region ticks on it 27.2% → 0.0% (`region-tick.inline.hot` 209,969 → 0),
  mean tick 47.9 → 29.7 ms, p99 58.6 → 53.5 ms, overruns 112 → 68, TPS (last 10 min) 19.4 → 20.0;
  0 ownership violations and clean stop in both. What's left on the server thread is Vanilla chunk
  management (`processUnloads`, chunk saves, `tickChunks`).
- The bench's RCON client opens a connection per command (≈22 thread starts/s on the server during
  a churn soak); bench-side overhead worth fixing if soak numbers need to be tighter.

## v1.14.1 and alpha.6 (2026-12-10/11)
- **Released v1.14.1** (#173 bump, #174 develop → main, tag on main 91d2988c): #169, #170, #171 and
  bench #161–#166. Release-candidate nightly green; a fresh install boots as 1.14.1.
- **#175** ported #170 and #171 to `port/26.1.2` (#169 isn't needed there). ATM11 0.17.0-beta,
  90-min soak on that build (16 bots / 16 regions / churn 1 s, `/tmp/run-atm11-soak.sh`): 20.0 TPS,
  20.8 ms mean, p99 34.7 ms, 3 overruns, 79,775 modded blocks, 0 violations, clean stop, no hot
  regions. **Released mc26.1.2-v2.0.0-alpha.6** (#176, tag on `port/26.1.2` a6361157); branch nightly green, a fresh install boots on JDK 25.
- Bench scripts and results now live in `~/mf-tools` (`soak-atm10.sh <installer> <tag> <ticks>
  [jvm args]`, JFR parsers) and `~/mf-results`; `/tmp` is wiped on reboot. The Homies queue
  (`~/Projects/homies-reports`) was still empty on 2026-12-11.
- Not done, on purpose: the bench's RCON client reconnecting per command (documented design; the
  vanilla server handles it; cheap next to a 50 ms tick).

## ATM11 on Pelican, v1.14.2 and alpha.7 (2026-12-11)
- **Pelican test server** (`c6266a6a`) moved to ATM11 0.17.0-beta + alpha.6, then alpha.7 via the
  release's `multiforge-update.sh`. Helpers on the node: `/root/mfw.sh` (Wings API: `power
  start|stop|kill`, `cmd "<console>"`, `state`), `/root/place-rings.sh` (bot placement), backups in
  `/root/backups` (volume tar, `server.properties.orig`, panel DB copy). Panel DB is
  `/var/www/pelican/database/database.sqlite` (server id 2); its variables now name pack 0.17
  (`PACK_URL` mediafilez `files/10158/395`, sha `239892bd…d2af`). Chunky 1.5.66 (GPL-3) was added
  to the server's mods and the overworld pregenerated to radius 2000.
- Boot on Pelican takes ~7–8 min (8 cores; KubeGroovy compiles scripts on the main thread for
  ~56 s; potionsmaster logs ~900 `listResources` lines). The ~26 boot ERROR lines are pack noise.
- **Bots on Pelican:** `:multiforge-bench:externalSwarm` (#182) points bots at a running server; it
  needs offline mode, `allow-flight=true`, the bots whitelisted (offline UUIDs) and
  `mftest-channels` in the server's mods (its `multiforge-bench-channels.txt` → `-Pchannels`).
  Don't place bots with `/spreadplayers` into fresh terrain (sync generation → watchdog, stock
  too); place them one at a time and keep them ≥ ~600 blocks apart or they merge into one region.
- **Fixed:** #179/#180 updater repoints the egg's root `unix_args.txt` symlink; #183/#184 indexed
  tracking scans section columns, not 625 chunk streams per move (was 39% of the Pelican server
  thread with 20 walking bots); #181 Curios 15 `EntityConstructing` audited; #187/#188 a listener's
  `ConcurrentModificationException` is retried then skipped with `event.listener-cme` (MFFS
  `FrequencyGrid` crashed ATM10 walking swarms, **stock 21.1.268 crashes the same way**).
- **Released v1.14.2** (#185, #189, tag on `main`) and **mc26.1.2-v2.0.0-alpha.7** (#186, tag on
  `port/26.1.2` 9742f6e2); both release-candidate nightlies green. Pelican updated alpha.6 → alpha.7
  with the release's `multiforge-update.sh`, which repointed `unix_args.txt` itself; panel variable
  `MULTIFORGE_VERSION` set to 2.0.0-alpha.7.
- **alpha.7 on Pelican, 20 walking bots** on the pregenerated world (two rings, 1900/900 blocks):
  no crash, no disconnects, 2,000 blocks placed/broken; 9 regions on workers, overworld 9.3 TPS
  (107 ms) because bots wandered into one 63-section region (82 ms p50) that one worker must tick;
  the container used only ~2 of 8 cores. Idle it runs 20 TPS at ~4 ms. Natural spawning is the
  biggest per-region cost. Afterwards the server was put back for real players: `online-mode`,
  secure profiles and whitelist as before (`/root/backups/atm11-server.properties.orig`), bot
  whitelist entries and `mftest-channels` removed; Chunky stays installed.
- Measured: worldgen throughput is at parity with stock (ATM11, Chunky, 8 CPUs: 40.0 vs 39.3
  cps). ATM10 with **walking** bots (all earlier soaks used `walk=false`) is worldgen-bound: 16
  bots walking into fresh terrain need ~56 chunks/s; v1.14.1 managed 5.2 TPS there. Results in
  `~/mf-results/walk-*`, `gen-*`, `track-*`, `pelican/`.

## Conquest Reforged, v1.14.3 and alpha.8 (2026-12-12/13)
- **Bug (from the Conquest agent, `~/Projects/conquest-server/MULTIFORGE-FEEDBACK.md`):** Radium 0.13.1's
  `util.entity_movement_tracking` mixin crashed Conquest Reforged on v1.14.2 at the first entity load
  ("Critical injection failure: LVT ... onMove"). The 05 patch declared `mf$found` before Vanilla's
  `entitysection`, so the slot the mixin captures held a boolean.
- **#191:** `checkMixinTargets` now also compares Vanilla local slots (pristine compiled with `-g`, by
  name and type, parameters skipped). It found 40 locals in 13 methods on 1.21.1; all fixed, none
  allow-listed. Techniques are in `multiforge-patches/README.md`: scope `mf$` locals in a `{ }` block,
  declare the Vanilla local before a `synchronized`, reuse a Vanilla local, or use a field.
  `ServerLevel.tick`'s block/fluid drain is inline again (`mfTickBlockFluidTicksAll` removed).
  `scripts/mf-patches.py fixup` stages whole files; splitting a file's hunks across groups took a
  helper (`/tmp/mfsplit/split.py`, blame-based, not kept).
- Verified: v1.14.2 reproduces the crash locally with Conquest's exact Radium jar; the fix runs clean.
  The full Conquest server mod set (pack 1.7.0; jars in `~/mf-packs/conquest-test`, MedievalArmsCR
  copied from Pelican) boots on v1.14.3 with every Radium mixin on except the stock-too
  `moving_block_shapes`. **Released v1.14.3** (#192 bump). #196 adds Conquest Reforged to
  `docs/compatibility.md` §2.
- **Distant Horizons pregen (feedback item 3), local A/B** (`~/mf-packs/dh-test`, DH 3.4.0, idle
  server, `dh pregen start minecraft:overworld 0 0 160`): stock ~430 chunks/s, MultiForge ~345, both
  finish, 0 "has expired", 0 violations. The Pelican stall (0-1 cps, expired sections) did not
  reproduce. It happened there with Chunky and a flying player at the same time on 8 vCPUs, which
  points at load rather than a MultiForge deadlock. It's unconfirmed until the Pelican case is A/B'd on
  stock.
- **26.1 (done by a parallel builder session):** #193 ports the gate (27 locals in 13 methods,
  including 26.1-only `EnvironmentAttributeSystem$ValueSampler.getDimensionValue`). Lithium 0.24.7
  for 26.1 reads a field in `onMove`, so 26.1 wasn't hit that way. #195: the modpack egg adds
  `-Xmx12G` when panel memory is 0. MaxRAMPercentage had sized the heap from the Proxmox host: the
  Pelican ATM11 JVM had MaxHeapSize 432 GB and had committed 69 GB in a 68 GB LXC. The live server
  now has panel memory 32768 (DB backups in `pelican:/root/backups`, Wings resynced).
  **Released mc26.1.2-v2.0.0-alpha.8** (#194, tag on `port/26.1.2` 9c6bf3be; release-candidate
  nightly green). Pelican updated alpha.7 → alpha.8 with the release updater (panel
  `MULTIFORGE_VERSION` = 2.0.0-alpha.8): Done in 350 s, no injection failures, answers at
  `atm11.nullsect0r.dev`.
- Two builder sessions ran at once on this repo (Aetheris started both); they split by release line
  over SendMessage. Check `ListAgents` before starting.

## Null-pos ticker fix and first ATM11 cross-region attempt (2026-12-26/27)
- **#202** (outside contributor, reviewed as untrusted): Lithium's sleeping block-entity ticker returns
  null from `getPos()`; `VanillaTickingBlockEntityAdapter.shouldTick()` passed it to
  `shouldTickBlocksAt` → NPE in the region tick. Merged with a GameTest
  (`tickerWithNullPosDoesNotTick`) as **#204** (develop 79eb9d85) and backported as **#205**
  (`port/26.1.2` 9ea9e44a). CI green on both heads; unreleased on both lines.
- **ATM11 cross-region swarm, attempt 1** (`~/mf-tools/xregion-atm11.sh`, alpha.8 release installer,
  ATM11 0.17.0-beta, 16 walking bots, spread 1024, `-PregionSize=4` (invalid), mobs 40, churn 1 s, `-Xmx14G`):
  **did not exercise cross-region paths**: one region of 46 16×16-chunk sections ticked on the server
  thread. `-PregionSize=4` is below the minimum (8 chunks, `MultiForgeConfig.MIN_REGION_SIZE_SHIFT`;
  the command rejects it by design), so the default size stayed, and walking bots on 1024-block rings merged. From 12:21 the server stalled
  for minutes (hang reports cycle through Epitaphs' `scheduleBackup` NBT save, ticker routing, Ice and
  Fire AI; old gen 91% of 14 GB), so RCON timed out. 3,072 placements / 3,057 breaks, 16/16 connected,
  0 ownership violations logged. Also seen: a >10 s one-time `ThreadAffinityScanner` scan of a signed
  jar on the server thread at the first `RightClickBlock` post. Next: `-Pwalk=false`, spread ≥ 2048,
  `-Xmx20G`, `-PregionSize=8` at the smallest.
- **Attempts 2 and 3** (2026-12-27; stationary bots, spread 2048, `-PregionSize=8`, `-Xmx20G`): neither reached
  the measuring phase. Attempt 2 lost the server during bot placement: a `/tp` into fresh terrain held the
  server thread > 240 s (sync worldgen, stock too; see #141). Attempt 3 (`-PrconTimeout=600`) was killed
  by **systemd-oomd** at 13:00 after 16/16 bots joined. Aetheris runs Gradle jobs in
  `aetheris-lane-gradle.slice`, with `memory.high` 12 GiB and `memory.max` 16 GiB (the lane slice: 31/37 GiB).
  A 20 GB ATM11 heap cannot fit there, and attempt 1's 14 GB heap sat past `memory.high`. Reclaim
  throttling explains its minutes-long stalls better than MultiForge does. **ATM11 swarms need a
  larger lane, or need to run outside the Aetheris gradle slice (Ari's call).** Placement also needs
  `-PrconTimeout=600` at spread 2048, or a pregenerated world. Still unanswered: whether ≥ 2 regions form
  on ATM11 and what the cross-region probes (`*:cross-region`, `chunk.promotion.deferred`) show.
- **Attempts 4-6, under the 16 GiB cap** (2026-12-27, `-Xmx12G`, view 4, walking bots, mobs 20, churn 1 s,
  3 min). Attempt 4 (6 bots, spread 400) gave one region. **Bench bug:** `SwarmBench` applied `-PregionSize`
  only in armor-stand mode, so every bot swarm before this one ran with 16-chunk sections (fixed: #208
  develop, #209 port). Attempt 5 (same, with the fix): 8-chunk sections, still one region at spread 400.
  **Attempt 6 (4 bots, spread 1500): 4 regions ticking on workers** (17,946 worker region ticks), 20.0 TPS,
  5.7 ms mean / 10.7 ms p99, RSS peak 9.3 GB, 0 ownership violations, 0 limbo, 0 overruns, clean stop.
  Deferred cross-thread paths ran: `waypoint.deferred` 4,204, `entity.visibility.deferred` 388,
  `chunk.promotion.deferred` 9, serial-lane hand-offs 23,181. **Not yet exercised: direct cross-region
  mutations** (`reroutes` 0, no `*:cross-region` probe): the regions stayed far apart. Next is spread
  ~700-1000 with walking bots, so regions border each other and split and merge. No pregenerated world was
  needed at view 4, and the swarm task can't load one anyway (`-PworldSource` is console-only). The
  bench task exits 1 even on a clean run (`runBots` returns `minConnected == players && runner.isAlive()`).
  Unexplained, but the JSON is complete.
- **Attempt 7** (4 bots, spread 800): **2 neighbouring regions on workers** (39 + 11 sections, splitting
  and merging as the bots walked), but no JSON or probes. `gh pr merge --delete-branch` for #209 deleted
  the `~/MultiForge-port` worktree (the branch was checked out there) while the run used it, and the
  bench died at the end with `NoClassDefFoundError`. The worktree was re-added at `port/26.1.2`.
  Everything committed was on origin. Lost: ignored build output only (no btrfs snapshots); the remains
  are in `~/MultiForge-port.leftover-20261227`. **Don't use `--delete-branch` for a branch checked out
  in a worktree.** Rerun attempt 7 to read the `*:cross-region` probes.

## ATM11 production readiness, first verdict (2026-12-27, alpha.8): NOT READY for many players
- **Cross-region (AriPC, `~/mf-tools/xregion-svc.sh`, a transient user service in `mf-bench.slice` with
  MemoryMax 28G, outside the Aetheris gradle lane, approved by Ari).** Attempt 8 (4 walking bots, spread 800,
  8-chunk regions, 12G): 2 neighbouring regions on workers, 12,395 worker ticks, 17.2 TPS, 0 violations,
  0 limbo, clean stop. Cross-thread paths ran (510 worker chunk loads served by the server thread, 1,653
  visibility and 3,628 waypoint deferrals, ticket changes deferred), but there were still **0 reroutes /
  no `*:cross-region` probe**. One 26 s stall (Artifacts swim hook on the server thread) happened while
  AriPC was short on memory.
- **Full size on Pelican** (scratch copy of c6266a6a in `/root/mf-scratch/atm11`, Docker `yolks:java_25`,
  `-Xms40G -Xmx40G` + the egg's G1 flags + GC log, 56 GB container cap, offline, port 25599, view 10).
  Bots run on Pelican itself (`/root/mf-scratch/run-bots.sh`, bench classpath in `benchdist/`; through
  the AriPC→proxy SSH tunnel every bot timed out in the configuration phase). The live server was stopped
  during the test (0 players) and restarted afterwards.
  - 30 walking/building bots, joined in 3 groups of 10: 30/30 stayed connected, 0 disconnects, ~4,800
    blocks placed and broken, 0 crashes, 0 ownership violations, no hang reports, clean stop (save 19 s).
  - **Clustered near spawn (6 groups on a 350-block ring): one region of 95 sections on the server thread,
    3.9 TPS (190 ms mean, 276 ms p99), ~1.2 of 8 cores used.**
  - **Spread (6 groups on a 1200-block ring): 6 regions on workers, 7.0 TPS (103 ms mean, 157 ms p99),
    ~3 cores used.** Each region ticks in 18-35 ms; the server thread waits at the barrier. Workers waited
    13.2 s in total on 101,539 serial-lane hand-offs, the likely cost. 55 mod-listener CMEs were recovered
    (`event.listener-cme.recovered`).
  - **Mass join hurts:** 30 bots at 2 joins/s stalled the server (27 s behind) in the configuration phase
    (ATM11 sends big recipe/config payloads per player), and Vanilla timed out the bots. A restart with
    many players reconnecting at once will kick people.
  - **Memory:** with 30 players the live set after young GC was ~4.5 GB; the container's peak RSS was 23 GB.
    GC: 100 pauses, mean 67 ms, p99 293 ms, max 391 ms, **0 full GCs**. A 40-48 GB heap is stable but
    generous. 40G heap + ~8 GB off-heap fits Ari's 48 GB target; LXC 60627 has 68 GB, shared with the
    Conquest server (8G heap), so leave ~10 GB headroom.
- **Blocking production:** the tick rate. Even spread, 30 players give ~7 TPS on Pelican's 8 cores. Next:
  profile the serial-lane hand-offs on ATM11 (`event.dispatch.serial.mod.*`; audit/defer the top mods as
  on 1.21.1), stock A/B at 30 bots for a baseline, more cores for the LXC if the host has them, a staggered
  join or proxy-side login queue, and pregenerating to the world border.

- **Serial-lane hot list from the Pelican 30-bot soak** (probe dump at the end of
  `pelican:/root/mf-scratch/atm11/server.out`): `PlayerEvent$BreakSpeed` 474,800, `ItemAttributeModifierEvent`
  151,720, `PlayerEvent$HarvestCheck` 75,968, `LivingEquipmentChangeEvent` 53,677,
  `PlayLevelSoundEvent$AtPosition` 50,011; by mod: utilitarian 82k, thaumaturge 76k, silentgear 58k,
  mahoutsukai 55k, neovitae 54k, apotheosis 51k, witchery 50k. **BreakSpeed triage:** the pack's 21 handlers in
  19 classes (AdvancedAE, Apotheosis, ApothicEnchanting, Undergarden ×2, Allthemodium, Hephaestus ×2,
  Iron's Lib, JustDireThings, Mahoutsukai, Modular Routers, Occultism, Silent Gear, Thaumaturge ×2, Witchery)
  write no field or static and call no collection/world mutator *in their own body* (`javap` scan). Their
  callees were then audited (Apotheosis Omnetic affix/gem → `OmneticUtil`, Placebo per-stack cache;
  Mahoutsukai `StrengtheningSpellEffect`, which may clear a component on the player's own held stack).
  **#217 (port, da784165): the 19 classes run BreakSpeed on the region**; AE2's `SkyStoneBreakSpeed` keeps
  the lane. Unreleased. Next: an installer with #217 (alpha.10 or a local fork build; the port worktree's
  fork workspace is gone, so run `setup` again), then rerun the Pelican 30-bot soak
  (`/root/mf-scratch/run-bots.sh`, swap the scratch server's installer) and compare with 7.0 TPS spread /
  3.9 clustered. Then do HarvestCheck and ItemAttributeModifierEvent the same way.
- **#217 measured on Pelican** (local fork build `~/mf-tools/port-installer.sh`, installed into the same
  scratch world, same 30-bot protocol, 40G): BreakSpeed serial posts ~474.8k/20 min → 20.4k/~8 min
  (≈ −90%), but serial-lane hand-offs stayed ~99k, now led by `ItemAttributeModifierEvent` (103k),
  `LivingEquipmentChangeEvent` 36k, `PlayLevelSoundEvent$AtPosition` 33k, `LivingEntityUseItemEvent$Tick`
  31k. Clustered 3.57 TPS (217 ms) vs 3.9 before: no gain; spread 7.59 TPS (99 ms, p99 141) vs 7.04: +8%.
  Clean stop, 0 violations, 0 disconnects. One event at a time is not enough; the serial lane's total
  volume is what costs. Next is ItemAttributeModifierEvent (posted per stack per attribute query).
- **#220 (port, a5534503): 20 audited `ItemAttributeModifierEvent` listener classes run on the region**
  (Twilight Forest's TravellersGearEvents, which rewrites the stack's components, stays serial). Measured
  with #217 + #220 (same protocol): **spread 8.61 TPS (90 ms mean, p99 130)** vs 7.04 baseline / 7.59
  #217 alone, ≈ +22%; **clustered 4.10 TPS** vs 3.9. 0 disconnects, 0 violations, clean stop. Serial
  list now: `LivingEquipmentChangeEvent` 67k, `PlayLevelSoundEvent$AtPosition` 50k, BreakSpeed 35k
  (unaudited listeners left), `EntityJoinLevelEvent` 33k, `FinalizeSpawnEvent` 33k,
  `MobEffectEvent$Applicable` 33k, `HarvestCheck` 28k.
- **#222 (HarvestCheck) and #224 (`MobEffectEvent$Applicable`, 11 classes; Architectury's bridge stays
  serial)** audited and merged on the port. **Not movable as is:** `LivingEquipmentChangeEvent`
  (Architectury, Tesseract and Oritech forward to arbitrary handlers; Apotheosis fires advancement
  triggers; Twilight Forest sends packets) and `PlayLevelSoundEvent$AtPosition` (Utilitarian's sound
  muffler returns early unless `MinecraftServer.isSameThread()`, so on a region it would silently stop
  muffling, the Relics pattern). Reusable scan: `~/mf-tools/audit-listeners.sh <mods dir> <event>`.
- **Released mc26.1.2-v2.0.0-alpha.10** (#223 bump, tag on `port/26.1.2` 7683ec64; release run
  52225821313 green, 12 assets, prerelease, `latest` still v1.14.4) with #217, #220, #222. #224 is merged
  after the tag and unreleased. **Pelican ATM11 updated alpha.8 → alpha.10** with the release's
  `multiforge-update.sh` (checksum OK, `unix_args.txt` repointed, backup in `.multiforge-backup/`, panel
  `MULTIFORGE_VERSION` = 2.0.0-alpha.10, DB backup `/root/backups/pelican-db-*-pre-alpha10.sqlite`): boots
  to `Done`, 0 injection failures. Still not open to the community.
- **Parity gate, rare divergence (open):** the alpha.10 branch nightly failed once with 1 chunk
  (overworld -45,-50) differing from stock, with the same digest at 1 and 4 workers (deterministic for that
  seed world). The rerun passed and 16/16 local runs on fresh seed worlds passed
  (`~/mf-tools/parity-loop.sh`). The stock seed world is regenerated every run (its digest differs every
  night), so the failing world is gone; the nightly artifact holds logs only. Probably pre-existing and rare
  (the events changed in alpha.10 cannot fire in the gate's player-free world). Next: make the gate keep
  and upload the two worlds of a failing run (or print `WorldDiff` per category) so the next one can be
  diagnosed. **#226 (port) / #227 (develop): the nightly now uploads
  `parity-worlds-<sha>` when the gate fails.**
- **Where per-listener audits stop paying (2026-12-28):** `FinalizeSpawnEvent` has EnderIO obelisk
  managers (per-level sets written by block entities in other regions), NeoVitae's lantern index (loads
  chunks), Occultism and Apotheosis spawning entities, KubeGroovy script events and Architectury's bridge.
  Those must stay serial, so each post still hands off once and moving the simple listeners (Witchery,
  WSTweaks, Gateways, Ice and Fire, EvilCraft, Twilight Forest) saves next to nothing.
  `EntityJoinLevelEvent` has the same KubeGroovy/Architectury blockers. The rest of the ATM11 serial lane
  needs a different lever: a cheaper hand-off (batching a region's serial posts per tick instead of one
  wait each), or more cores (OWNER-ONLY: LXC 60627 has 8). #224 (MobEffectEvent$Applicable) waits for the
  next prerelease.
  Note: installing with the NeoForge installer into an egg volume leaves the root `unix_args.txt`
  symlink on the old version; repoint it (the release updater does this itself).

## ATM11 production server (Pelican), state 2026-12-30

- **Where:** Pelican panel on LXC 60627 (8 cores, 68 GB), server `c6266a6a` ("multi-forge-modpack261"),
  egg "MultiForge Modpack (26.1)"; public name `atm11.nullsect0r.dev` through mc-router on the Proxy VM
  60604 (`/root/mc-router/routes-config.json`); a status ping from outside answers (26.1.2, protocol 775).
- **Software:** All the Mods 11 **1.0.0** server files (newest stable on CurseForge; sha256 `b14dd330…f7e83a`,
  panel `PACK_URL`/`PACK_SHA256` set) on MultiForge **mc26.1.2-v2.0.0**, the first stable 26.1 release
  (https://github.com/0xnullsect0r/MultiForge/releases/tag/mc26.1.2-v2.0.0; #250 stable-tag plumbing, never
  `latest`; #251 bump with `multiforge_patches_enabled=true`; tag on `port/26.1.2` e94dbf39; release nightly
  52808206137 and release run 52813966600 green; prerelease=false, `latest` still v1.14.7). Installed
  2026-12-30 with `update-live.sh`: `Done` at 18:53:06 UTC, 0 injection failures, 24 ERROR lines (pack
  noise, as on every boot). Chunky kept; overworld pregenerated to r2500.
- **Memory:** panel memory 49152 MB (container limit ~54 GB); the egg's `MaxRAMPercentage=80` gives
  **MaxHeapSize 40.3 GiB** (checked with `jcmd 1 VM.flags`). The Conquest server on the same LXC has ~10.5 GB.
  GC log: `logs/gc.log` (5 × 20 MB rotation).
- **server.properties:** MOTD "Homies International | All the Mods 11 / MultiForge – play at
  atm11.nullsect0r.dev" (§ colours), the pack's 64×64 `server-icon.png`, `online-mode=true`,
  `white-list=false`, `max-players=20`, view/simulation distance 10/10, `max-tick-time=60000`.
  Backups of earlier versions: `/root/backups/atm11-server.properties.*`, `atm11-user_jvm_args.*`.
- **Restart policy:** Wings crash detection is on (`/etc/pelican/config.yml`: `crash_detection`,
  `detect_clean_exit_as_crash: true`), so a crash or a watchdog stop is restarted by Wings (the Docker
  restart policy itself is `no`, Wings owns restarts). **Daily restart** 10:50 UTC (02:50 PST) with
  in-game warnings at 10/5/1 min: `/root/atm11-daily-restart.sh` (root crontab), log
  `/root/backups/atm11/restart.log`.
- **Backups:** nightly 10:15 UTC, `/root/atm11-backup.sh` (root crontab): `save-off` + `save-all flush`,
  tar of world, config, kubegroovy, defaultconfigs, local and the server/permission files, `save-on`;
  7 kept in `/root/backups/atm11/` (~1 GB each), log `backup.log`. First archive 2026-12-30 17:57 UTC
  (144 overworld region files). Full volume before the 1.0.0 move:
  `/root/backups/atm11-volume-pre-1.0.0-20261228-1853.tar.gz`. Restore: stop the server, untar into the
  volume (`-C /var/lib/pelican/volumes/c6266a6a-…`), `chown -R 999:999`, start.
- **Monitoring:** AriPC `atm11-up.timer` (systemd user timer, every 5 min,
  `~/Projects/multiforge-watch/atm11-up.sh`): a status ping of `atm11.nullsect0r.dev`; critical desktop
  notification after 2 failed checks and one when it recovers; log
  `~/.local/state/multiforge-watch/atm11-up.log`. `multiforge-watch.timer` (2 h) flags failed nightlies,
  new PRs and new ATM11 pack releases.
- **Update / rollback:** `/root/mf-scratch/update-live.sh <tag> <version>` (refuses with players online;
  checksum-verified release updater; panel DB backup; `MULTIFORGE_VERSION` panel variable; waits for
  `Done`). Rollback of MultiForge: run the release's `multiforge-update.sh` with `--rollback` in the
  volume (the previous version is kept in `.multiforge-backup/`), or `update-live.sh` with the older tag.
  Pack rollback: the pre-1.0.0 volume archive above.
- **Load-test evidence:** 30 walking/building bots, 40 GB heap, same world: spread over six areas 7.16 TPS
  (alpha.14 code, server thread −9% CPU vs alpha.13), clustered in one area 3.95 TPS; no crash, no
  disconnects, no ownership violations, clean saves, GC pauses < 0.4 s, no full GC. Stock NeoForge 26.1.2.130
  on the same world and bots: watchdog stop (60 s tick) before placement.

### Launch settings and the production load test (2026-12-30/31)
- **Applied to the live server** (backups `/root/backups/atm11-{server.properties,ops.json,whitelist.json}.*`):
  `view-distance=8`, `simulation-distance=8`, `white-list=true`, `enforce-whitelist=true`,
  `max-tick-time=180000` (was 60000), whitelist + op level 4: `nullsect0r` (Ari, UUID 735b2d1b-6116-4f5c-93cd-4f6a1a26c9ba,
  taken from the Conquest server's ops.json on the same node). Add players with `whitelist add <name>`.
- **Load test** (`/root/mf-scratch/soak-prod.sh` builds the scenario, `soak-loop-walk.sh` measures; scratch copy
  of the production volume in `/root/mf-scratch/atm11-soak`, mc26.1.2-v2.0.0, 40 GB heap, view/sim 8): 12
  protocol bots in 3 groups (walking, building), a base at (0,600) with a 15×15-chunk forceload, 900 chests +
  1,800 chained hoppers fed with 1,000 item entities every 90 s, 300 persistent mobs in a pen, an AE2
  controller + creative energy cell + 400 molecular assemblers (ATM11 1.0.0 has AE2 and Powah, no Create or
  Mekanism; `ae2:fluix_glass_cable` is not the block id, so the assemblers are not networked). Every 5 min:
  `multiforge tickstats` (TPS, mean/p50/p95/p99/max MSPT), `docker stats` (CPU, RSS, network), error,
  exception, violation, overrun and disconnect counts; results `/root/mf-scratch/results/soak60*.txt`.
  **Pass/fail:** TPS ≥ 19 sustained (worst 5-min window ≥ 17) with 12 players, peak MSPT < 1 s outside
  chunk-generation spikes, 0 crashes, 0 ownership violations, 0 disconnects.
- **Findings so far:** with 4 "explorers" teleported 1,500-4,000 blocks every 45 s, and then flown by 45-block
  `/tp` steps at ~15 blocks/s into terrain beyond the pregenerated r2500, the **watchdog stopped the server
  twice** (crash reports `crash-2026-12-30_23.59.55`, `crash-2026-12-31_00.16.47`): the server thread waits in
  `ServerChunkCache.getChunk` for a teleport destination that must be generated synchronously, behind the
  explorers' generation queue; all region workers idle. A `/tp` forces that synchronous load (stock does the
  same, see above); players moving by packets do not. Window w2 of the first run (teleports): p50 55.8 ms,
  mean 280.8 ms, max 49.4 s, 12/12 connected, 0 violations. Consequences for production: `max-tick-time`
  raised to 180 s (an op `/tp` far into unexplored land no longer kills the server); pregenerate further
  (Chunky r4000, started on the live server after the test, ~12 h at ~20 chunks/s on 8 cores).
- **Walking soak (no teleports), mc26.1.2-v2.0.0, `atm11-soak4.service`, started 00:36 UTC, 60 min**, results
  `/root/mf-scratch/results/soak60d.txt`. Window 1: **9.99 TPS** (mean 89.8 ms, p50 84.8, p99 163.4, max
  244 ms), 12/12 players, CPU 228% of 800%, RSS 22.8 GiB, net 25 MB in / 82 MB out per 5 min, 0 violations,
  0 disconnects, 1 overrun: **fails the TPS ≥ 19 bar.** 60-s JFR: the server thread is the bottleneck
  (parked 0.7 s of 60; region workers parked 37-48 s): `DispatchingEventBus` 24% (serial-lane mod events),
  **`ServerChunkCache.tickChunks` 20% on the server thread** (suspect: the 15×15 forceloaded base or other
  chunks ticked outside the regions, investigate first), `handleMovePlayer` 17% (tracking 10%), spawning 7%,
  waypoints 4%. The busiest worker (the base region): entity ticks 42%, spawning 31%, hoppers 9%.
  Server-thread breakdown under `tickChunks`: Vanilla's `collectSpawningChunks` (~10%) and
  `NaturalSpawner.createState`, plus MultiForge's queueing of region chunk ticks/spawning; the chunk ticks
  themselves already run in the regions. The 24% `DispatchingEventBus` was mostly **deferred posts: 1.87M**,
  of them **641k MFFS `SetBlockEvent` with no listener at all** (no projectors in the world).
- **Fix #254 (port) → mc26.1.2-v2.0.1:** a deferred event with no installed listener is posted in place (it
  does nothing) instead of being queued for the server thread; cached per event class like `needsSerialLane`.
  Unit test `aDeferredEventWithNoListenerIsNotQueued`. Released as **mc26.1.2-v2.0.1** (#255, tag 1c435f0a,
  release nightly 52878123841, release run 52882074357, stable, `latest` still v1.14.7):
  https://github.com/0xnullsect0r/MultiForge/releases/tag/mc26.1.2-v2.0.1. **Live server on v2.0.1** since
  02:20:23 UTC 2026-12-31 (`Done`, 0 injection failures, 24 ERROR lines of pack noise).
- **60-min soak on the fix** (`soak60e`, 01:12-02:12 UTC, same scenario, mob pen reset to 300): TPS per 5-min
  window 10.71, 15.32, 17.95, 15.27, 13.28, 13.36, 13.91, 15.25, 13.76, 18.17, 18.92, 19.58 (**mean ≈15.5**;
  mean MSPT 45.6-84.7 ms, p99 89-152 ms, peak 3.7 s in one window), vs the baseline's 9.99, 8.56, 7.98, 11.54,
  14.04; 12/12 players for the hour, 0 disconnects, **0 ownership violations, 0 crashes**, 1 region overrun,
  ~7,400 blocks placed and broken, RSS 22-28 GiB, CPU 2-5 of 8 cores, network ~2 MB/min in / 2 MB/min out,
  GC 514 pauses, mean 78 ms, p99 364 ms, max 439 ms, no full GC. New ERROR lines only pack noise (Witchery
  attachments, one worldgen block entity). **Verdict against the bar (TPS ≥ 19 sustained, worst window ≥ 17):
  FAIL** for this synthetic worst case (1,800 hoppers + 1,000 item entities every 90 s + 300 mobs + 225
  force-loaded chunks + 12 players), although stable; it reached 18-19.6 TPS in the last 15 minutes as the
  base settled. Remaining server-thread cost after the fix: mods' own server/player tick handlers ~29% of it
  (Thaumaturge `AuraTickHandler.onServerTick` the largest, then Iron Jetpacks, FTB Quests, JourneyMap,
  KubeGroovy), Vanilla chunk management and spawn-candidate collection ~26%, player movement ~12%. Those run
  on the server thread on stock too; the region workers stay ~70% idle.
- **Pregeneration to r4000** started on the live server 2026-12-31 02:3x UTC (Chunky, ~2.3 h left at
  22 chunks/s); check with `chunky progress`.

### Mod-content stress test (2026-12-31, `modsoak1`)
- **Pack reality:** ATM11 1.0.0 ships **no Mekanism, no Create, no Thermal, no Immersive Engineering, no Industrial
  Foregoing, no Draconic Evolution**. Its tech mods: AE2 (+ExtendedAE), Refined Storage, Integrated Dynamics,
  EnderIO, Oritech, Powah, RFTools, Pipez, LaserIO, Modern Dynamics, SFM, Functional/Sophisticated Storage,
  Mystical Agriculture, Productive Bees, spark. The bases use those.
- **Harness (repeatable):** `/root/mf-scratch/build-bases.sh <console> 10 1200` builds 10 bases on a 1,200-block
  ring (y=150 platforms, 5×5-chunk forceload each): Powah creative cells + blazing cables, 40 EnderIO machines
  (SAG mill, alloy smelter, slice & splice, soul binder), 40 Oritech machines (pulverizer, foundry, centrifuge,
  assembler), an AE2 network (controller, creative cell, 7 drives, 7 molecular assemblers, 7 pattern providers,
  7 interfaces, a 3×3×3 crafting CPU with 16k storage and accelerators), Refined Storage (creative controller,
  13 disk drives, 13 autocrafters on cable), a 9×9 Mystical Agriculture inferium farm on supremium growth
  accelerators, 7 Productive Bees advanced hives + 20 bees, a 25-block Pipez line, Functional Storage
  controller + drawers. `mod-soak.sh` runs it all with 12 bots (one per base + 2) and `soak-loop-walk.sh`.
  **Limit:** machines are powered and ticking but have no queued recipes (patterns and inventories need item
  data not reliably settable by command); farms, bees and mobs are active.
- **Result, 60 min, 12 players, mc26.1.2-v2.0.1:** TPS per 5-min window 13.43, 9.45, 8.54, 8.61, 7.96, 7.75, 7.73,
  8.63, 8.28, 8.38, 8.41, 8.33, 9.47 (`/root/mf-scratch/results/modsoak1.txt`): **average 8.84 TPS** (13 windows),
  mean MSPT 107 ms, p99 max 176 ms, **worst tick 4.2 s**; 12/12 connected, 0 disconnects, 0 ownership violations, 0 crashes; RSS 23-25 GiB; CPU 130-195% of
  800%; GC p99 313 ms, max 401 ms, no full GC. **Fails the bar** (avg ≥ 19 TPS, no tick > ~200 ms).
- **Profile** (JFR 120 s + 60 s, aggregated with `/root/mf-scratch/modprofile.py`; spark profile saved locally at
  `atm11-soak/config/spark/profile-2026-12-31_02.59.36.sparkprofile`, not uploaded): **the server thread is
  the limit** (parked 1 s of 120; each of the 8 region workers parked ~100 s). The mod machines themselves are
  cheap (Powah 0.5% of worker time, EnderIO/Oritech/AE2/RS below that); worker time is Ice and Fire mobs 6.6%,
  Lootr 3.8%, entity AI and item entities. Server thread, inclusive: region dispatch 44%, **chunk ticking 23%**
  (Vanilla `collectSpawningChunks` 10%, `NaturalSpawner` 8%, MultiForge queueing 6%), **player ticks 18%**
  (mod player-tick handlers 11%), **movement packets 16%** (tracking 9%), **server-tick handlers 11%**
  (Thaumaturge `AuraTickHandler`, once a second over every loaded chunk of every level, 7%; Curios 5%).
- **Cap per base** (`cap-test.sh`, same bases after the soak): 8 players 18.15 TPS (mean 49 ms, p99 86 ms, one
  2.6 s spike); 0 players (the 4-player step lost its bots) 5.4 ms mean, max 132 ms: the 10 bases themselves are
  cheap, the cost grows with players (12 players 107 ms). **About 8 players on such bases at ~18 TPS on this
  8-core node with v2.0.1.** Live server restarted afterwards (04:17 UTC, `Done`, 0 injection failures, public
  ping OK), Chunky r4000 resumed at 42%.
- **What would move it (next cycle, needs Ari's OK where it changes the tick model):** tick players in their
  region instead of on the server thread (Folia-style; ~18%); collect spawn candidates and spawner state per
  region (~17%); a mixin that runs Thaumaturge's aura balancing per region (~7%). Movement handling (~16%) stays
  on the server thread with packet processing.

### Tick-model cycle (Ari-approved, 2026-12-31): spawn state per region, region player ticks, Lootr crash
- **#258 (port), released as mc26.1.2-v2.0.2** (#259, tag 84d59583, release nightly 52907674201 green, release run
  52912206163; https://github.com/0xnullsect0r/MultiForge/releases/tag/mc26.1.2-v2.0.2; stable, `latest` still v1.14.7):
  1. **Per-region spawn state:** each region builds its own `NaturalSpawner.createState` + categories on its worker
     (`ServerChunkCache.mfPrepareSpawnState`, lazily before its first spawning chunk) instead of a server-thread loop
     over every region. The level-wide state (`lastSpawnState`, read by Vanilla's statistics dump and mods) stays.
  2. **Region player ticks, implemented but OFF by default** (`-Dmultiforge.regionPlayerTicks=true`): the region owning
     a player's chunk runs `ServerGamePacketListenerImpl.tickPlayer` after its entities (`EntityTickRunnerBridge`),
     `tick()` reuses the result; a player with a container open or in an unowned chunk keeps the server-thread tick.
     All required GameTests passed with it on, but the ATM11 soak **crashed with it on**: FTB Quests'
     `ServerQuestFile.withPlayerContext` pushes and pops a shared `ArrayDeque` from its PlayerTickEvent listener,
     which then ran on several region threads (`NoSuchElementException`, "Ticking player",
     `crash-2026-12-31_05.05.59`). Turning it on needs PlayerTickEvent listeners audited per mod first.
  3. **Lootr crash fix:** Lootr's chests read per-player data from an unsynchronised level-wide `HashMap`
     (`DataStorage.getSectionSavedData` → `computeIfAbsent`) every tick; two regions at once crashed a soak
     (`ConcurrentModificationException`, "Ticking block entity", `crash-2026-12-31_04.43.09`; this can happen on
     2.0.1 too). `noobanidus.mods.lootr.` joins `mekanism.` in the default serial block-entity packages.
  Not done: per-region spawn-candidate collection (`collectSpawningChunks`, ~10%) and a Thaumaturge aura mixin
  (~7%; the pass balances every chunk with its neighbours, so a per-region version needs border handling).
- **60-min soak, 10 players, 10 mod bases, v2.0.2 build (`modsoak10d`, 24 GB heap so the live server stayed up):**
  TPS 13.88, 13.31, 14.04, 13.14, 14.03, 15.18, 19.09, 18.74, 19.91, 20.00, 20.00, 20.00: **average 16.78**, the
  last 20 minutes 19.98; mean MSPT 50.7 ms, worst p99 117 ms, **worst tick 1,565 ms**; 0 crashes, 0 ownership
  violations, 0 disconnects; RSS ≤ 18.5 GiB; GC 238 pauses, p99 337 ms, max 535 ms. Server-side movement
  checks: 0 "moved wrongly", 0 "moved too quickly", 0 floating kicks. **Bar (avg ≥ 19, no tick > ~200 ms):
  not met** (16.78 average; spikes to 1.5 s). The first 30 minutes run 13-15 TPS while the fresh bases settle
  (crops, bees, mobs), then 19-20.
- **Live server on v2.0.2** after the soak (`update-live.sh`), whitelist `nullsect0r` only, view/sim 8.

### Region player ticks on (2026-12-31, mc26.1.2-v2.0.3): the TPS bar is met
- **#261 (port):** `PlayerTickEvent$Pre/Post` lost their blanket REGION mapping in `EventTypeDomainMap`, so
  unaudited listeners (FTB Quests, KubeGroovy, …) run on the serial lane. Iron Jetpacks' `PlayerTickHandler`, the
  costliest one, is `audited` (it touches the player, the player's jetpack and energy through a per-thread
  transfer `Transaction`, and InputHandler key state written outside the region phase). Region player ticks are
  **on by default**; `-Dmultiforge.regionPlayerTicks=false` turns them off. Released as mc26.1.2-v2.0.3 (#262, nightly 52926838162 green, release run 52931379340; stable, `latest` still v1.14.7). Live server updated to 2.0.3 (Done 08:44:08 UTC), whitelist `nullsect0r` only.
- **60-min soak, 10 players, 10 mod bases (`modsoak10f`, same world and 24 GB heap as `modsoak10d`):** TPS per
  4.6-min window 20.00, 20.00, 19.48, 20.00 ×10: **average 19.96**, first 30 min 19.91, lowest window 19.48;
  mean MSPT 17.9 ms (v2.0.2: 50.7), worst p99 72 ms; 0 crashes, 0 disconnects, 0 kicks, 0 "moved wrongly"/
  "too quickly"/floating; bots 6,180 placed = 6,180 broken, 4 position corrections; GC max pause 129 ms.
- **Still over ~200 ms: the autosave tick.** Window maxima 87-1,315 ms; the one window without an autosave peaked
  at 87 ms. JFR: Vanilla's 5-minute `saveAllChunks` (`PersistentEntitySectionManager.autoSave`,
  `SavedDataStorage.collectDirtyTagsToSave`, chunk serialisation) plus, once after start, FTB Quests rewriting all
  71 chapter files (~460 ms, `FTBQuestsEventHandler.onWorldSaved`). Stock NeoForge does the same; fixing it means
  spreading Vanilla's autosave over ticks (a parity-sensitive change to the save path, not done).
- Scratch helpers on Pelican: `mod-soak10.sh` now links `unix_args.txt` to the newest installed build (it had been
  hard-wired to 2.0.1), `longticks.py` (server-thread stretches without idle, from a JFR sample dump).

### What Ari must do (OWNER-ONLY)
1. **Real-player playtest**: join `atm11.nullsect0r.dev` with the ATM11 1.0.0 client (CurseForge/Prism,
   same pack version), check: login and spawn, the MOTD and icon in the server list, chunk loading while
   flying/elytra, a few machines (AE2 network, Mekanism-style multiblock if present, a Create contraption),
   a dimension change (Nether/End, a modded dimension), a death and respawn, and `/neoforge tps` while 2+
   players are in different areas. Report anything odd with the time.
2. View/simulation distance are now 8/8 and the whitelist is on with you (`nullsect0r`) as the only op:
   change them if you want, and `whitelist add` the players for launch.
3. Proxmox: LXC 60627 is not on `proxmox-host` (a one-node cluster); if the host it is on has spare cores,
   give it more (spread play scales with cores).
4. If more cores can be given to LXC 60627, do it (spread play scales with cores).
5. Announce the server to the Homies community once the playtest is good.

## Open work (updated 2026-12-28)

### Done since the list was written (agent items)
- **ATM11 wide-swarm cross-region hunt on Pelican:** alpha.10, 40 GB scratch copy, 30 walking/building bots in
  6 clusters on a 500-block ring (`/root/mf-scratch/run-bots.sh`, placement as in the readiness section):
  4 neighbouring regions on workers merged to 2 as bots walked, 6.0 TPS over 10 min (p99 301 ms),
  **0 ownership violations, 0 limbo, 0 exceptions, 0 disconnects**, 3 region overruns (508-760 ms), clean
  save. Logged: about 56 deferred chunk-ticket warnings from Thaumaturge `WardHandler.isWarded` (reached
  from its BreakSpeed listener, audited in #217), which reads the dug block's chunk with `Level.getChunk`.
  The deferral is MultiForge's designed path; the chunk is the digging player's own, but the #217 audit
  missed that read. Still no direct cross-region write (`*:cross-region` probes 0): bots walk between
  regions but don't write into another region's chunks.
- **Parity-gate rare divergence:** 20 more local runs on fresh seed worlds with the alpha.10 release
  installer at 1 and 4 workers (40 comparisons, `~/mf-tools/parity-loop.sh`): all PASS. Not reproduced;
  the nightly now uploads `parity-worlds-<sha>` when the gate fails (#226/#227), which is the next step if
  it recurs. Treated as closed until then.
- **Phase 1 group-by-group patch port onto 26.1:** done. `port/26.1.2`'s `multiforge-patches/README.md`
  says "every group ported", and all 9 groups are populated (01:6, 02:19, 04:3, 05:56, 06:3, 08:6, 09:1
  patches; 03/07 empty on both lines), with the 1.21.1 set kept as `spec-1.21.1/`.

### Open agent work
1. **ATM11 1.0.0 (done 2026-12-28):** NeoForge 26.1.2.130 like 0.17 (no fork rebase), 324 client / 310
   server mods; vs 0.17.0-beta only SpiderOverhaul, FancyMenu, LibTooltips and Starcatcher changed version.
   Server files `https://mediafilez.forgecdn.net/files/10472/847/ServerFiles-1.0.0.zip` (sha256
   `b14dd330…f7e83a`), unpacked at `~/mf-packs/atm11-1.0.0`. Local check on the alpha.10 release
   installer (`PACK=… ~/mf-tools/xregion-svc.sh`, 4 walking bots, spread 1500, 12G): boots, 0 injection
   failures, 4 regions on workers, 20.0 TPS (5.8 ms mean, p99 11.2), 0 violations, 0 overruns, clean stop.
   **Pelican moved to pack 1.0.0** (alpha.10, existing world): volume backup
   `/root/backups/atm11-volume-pre-1.0.0-20261228-1853.tar.gz`, panel DB backup `*-pre-atm11-1.0.0.sqlite`,
   0.17 pack mods replaced by 1.0.0's, Chunky kept, config/kubegroovy/defaultconfigs/local overlaid, panel
   `PACK_URL`/`PACK_SHA256` set to 1.0.0. Boots to `Done`, 0 injection failures, 24 ERROR lines (pack noise,
   as before). **30-bot protocol on 1.0.0** (scratch copy of the upgraded volume in
   `/root/mf-scratch/atm11-100`, alpha.10, 40G): clustered 3.95 TPS (197 ms), spread 7.54 TPS (98 ms, p99
   146) on 6 worker regions, 0 disconnects, 0 violations, 22.5 GB RSS, clean save. The spread ring was
   fresh terrain in this world (the 0.17 run's 8.6 TPS had it pregenerated). Note for bots: 1.0.0 changes
   the channel list, so `benchdist/multiforge-bench-channels.txt` must come from the 1.0.0 server (the 0.17
   file is kept as `.0.17.txt`); a stale one fails NeoForge negotiation ("Incompatible client").
2. **Done 2026-12-28: released mc26.1.2-v2.0.0-alpha.11** (#232 bump, tag on `port/26.1.2` 91f4e818,
   branch nightly 52375512829 and release run 52380616928 green, 12 assets, prerelease, `latest` still
   v1.14.4) with #224 and #226. **Pelican updated alpha.10 → alpha.11** with the release updater
   (checksum OK, `unix_args.txt` repointed, panel `MULTIFORGE_VERSION` = 2.0.0-alpha.11, DB backup
   `*-pre-alpha11.sqlite`): `Done`, 0 injection failures. **Pelican overworld pregenerated** with Chunky
   to radius 2500 around 0,0 (99,225 chunks in 39.5 min; world 836 MB → 1.3 GB), so joins and
   exploration within 2,500 blocks don't wait on worldgen.
2b. **Done 2026-12-28: v1.14.5 and mc26.1.2-v2.0.0-alpha.12.** MFFS `SetBlockEvent` (posted for every
   block set, once per loaded projector; top real serial hand-off in the ATM10 walking soak with 658k, and
   top serial event on ATM11 1.0.0) is **deferred** on both lines: plain LevelEvent, not cancellable,
   poster `ModUtil.onSetBlock` discards the result, only listener is each projector invalidating its own
   Guava projection cache (audited on MFFS 5.4.44 and 5.8.39). 1.21.1 also routes Astral Sorcery's
   `AttributeEvent$PostProcessVanilla/Modded` (~100k; `PerkAttributeLimiter` clamps from a frozen
   registry and config) to the region. v1.14.5: #234 (with bump), #236 develop → main, tag on main
   d84f8caf, branch nightly 52419169760 and release run 52423856787 green, `latest` = v1.14.5.
   alpha.12: #235 (with bump), tag on `port/26.1.2` 8498e58a, branch nightly 52419338953 and release
   run 52423327349 green, prerelease. **Pelican updated alpha.11 → alpha.12** (updater, panel variable,
   DB backup `*-pre-alpha12.sqlite`): `Done`, 0 injection failures. Live ATM10 untouched (still v1.13.1).
   **Audited and left serial on ATM10:** XyCraft `BlockOnRemoveEvent` (389k; removes from a per-level
   Xynergy graph) and `NeighborNotifyEvent` (360k; Modern Industrialization multiblock listener, Logistics
   Networks registry, XyCraft volume lookup, EnderIO fire crafting all touch per-level shared state).
   Also audited and left serial on ATM10: `BlockDropsEvent` (115k; KubeJS hands it to pack scripts, so every
   post hands off anyway) and `LivingShieldBlockEvent` (43k; Ars Elemental casts spells, Apothic
   Enchanting hurts the attacker, Astral reads per-player perk maps).
   **alpha.12 on Pelican** (pack 1.0.0, world pregenerated to r2500, same 30-bot protocol, 40G): clustered
   3.71 TPS, spread 7.41 TPS (99 ms, p99 148, 7 regions), 0 disconnects, 0 violations. The MFFS deferral
   works (187k posts deferred; serial-lane waits 10.6 s total vs 13-15 s before), but TPS did not move:
   **the server thread is now the bottleneck**, not region waits. Per-event audits are exhausted on both
   packs; further TPS needs fewer cycles on the server thread (profile what it runs: deferred posts,
   chunk management, packet handling) or more cores. Next agent step: a JFR profile of the server thread
   during the Pelican 30-bot spread phase (`jcmd 1 JFR.start` inside the container, local file only).
2c. **Server-thread profile and v1.14.6 / alpha.13 (2026-12-28/29).** JFR (`settings=profile`, 180 s,
   inside the Pelican scratch container: `docker exec atm11-scratch jcmd 1 JFR.start ...`, then
   `jfr print --events jdk.ExecutionSample` and the Python aggregation in this session; files stay in
   `/root/mf-scratch/atm11-a12/`) during the 30-bot spread phase on alpha.12: the server thread had
   8.3k samples vs ~4k per worker, so it is the bottleneck. **`handleMovePlayer` 45.6% of it,
   `mfUpdateTrackingNear` 32.8%**, `TrackedEntity.getEffectiveRange` the top frame (9.1% inclusive:
   `getIndirectPassengers()` builds a lambda Iterable over a flatMap stream per call, for every entity
   near the player on every move). **#239 (port) / #240 (develop):** early `return scaledRange(range)`
   when `!entity.isVehicle()` (same `passengers` list, exact; no mod in ATM10 8.7 / ATM11 1.0.0 overrides
   `getIndirectPassengers`). A/B same world: getEffectiveRange 9.1% → 1.6%, mfUpdateTrackingNear 32.8% →
   21.5%, handleMovePlayer 45.6% → 36.9%, **6.06 → 6.99 TPS** (p99 187 → 163 ms). Released as **v1.14.6**
   (#240 with bump, #242 develop → main, tag on main b6211cc1, nightly 52438100614, release run
   52446625087, `latest`) and **alpha.13** (#241, tag 06fcd318, nightly 52438163458 green on rerun: the
   first try failed the strict swarm on 2 region overruns with 0 violations, a CI-runner hiccup; release
   run 52446666700). **Pelican on alpha.13.** What is left inside mfUpdateTrackingNear: `mfEntitiesInChunks`
   46% (entities of (view+2)² chunks per move; `EntitySection.getEntities()` is a stream, ~15% of that is
   stream/Guava iterator overhead: an `EntitySection` accessor doing `into.addAll(storage)` would save
   ~2% of the server thread), Vanilla `updatePlayer` 28% (incl. `seenBy.remove`), dedupe set 13%,
   `entityMap.get` 7%. Rest of the server thread: spawning-chunk collection 4%, `Level.getEntities` 4%,
   waypoints ~7% (`ServerWaypointManager.updateWaypoint/updatePlayer/updateConnection`).
2d. **v1.14.7 / alpha.14 (2026-12-29): reused indexed-tracking buffers.** #244 (port) / #245 (develop):
   `mfUpdateTrackingNear`'s candidate list, dedupe set and near-entity list live in a per-thread
   `ChunkMap.MfTrackingScratch` (named nested class; a re-entrant call, e.g. a StartTracking listener
   moving the player, gets fresh ones; cleared after use), and `EntitySection.mfAddAllTo` (new 05 patch)
   replaces the stream iteration. First try trimmed the set after every use and lost (ReferenceOpenHashSet
   2.9% → 5.4%, TPS flat); without the trim, A/B in the same Pelican world vs alpha.13: server-thread
   samples 8,024 → 7,283 (−9%), handleMovePlayer 36.9% → 32.2%, mfUpdateTrackingNear 21.5% → 19.0%,
   mfEntitiesInChunks 9.9% → 5.8%, **6.99 → 7.16 TPS** (p99 163 → 178 ms, within noise). The A/B protocol
   is now `/root/mf-scratch/ab-spread.sh <scratch dir> <tag>` on Pelican (run it as an aetheris ssh
   background job: a long foreground ssh call times out), results in `/root/mf-scratch/results/`.
   Released: v1.14.7 (#245 with bump, #247 develop → main, tag on main 4ee961f4, nightly 52456026047) and
   alpha.14 (#246, tag d961e3fd, nightly 52456037416); release runs 52461053542 / 52460437636 green.
   **Pelican on alpha.14** via `/root/mf-scratch/update-live.sh <tag> <version>` (checksum-verified updater,
   refuses if anyone is online, panel DB backup, version variable, waits for `Done`).
2e. **Clustered layout profiled, and stock A/B (2026-12-29).** alpha.14 code, same Pelican world, 30 bots
   in 6 clusters on a 350-block ring (`ab-spread.sh <dir> <tag> 350`): **3.95 TPS**; one region of 167
   sections ticking on one worker at ~290 ms p50, the server thread at ~100% (JFR `jdk.ThreadPark`: it
   parked 0.2 s in 180 s; the other workers parked ~165 s each, idle). The big region's worker: natural
   spawning ~50% (spawnCategoryForPosition, biome/structure lookups through the already-cached worker
   `getChunk` path), entity ticks ~42%. The server thread: movement handling 44% (tracking update 26%),
   chunk ticking 13%, waypoints 12%. Serial-lane waits are not the cause (13.6 s over the whole run).
   This is the design limit: one region is one thread's work. **Stock NeoForge 26.1.2.130 on a copy of
   the same world with the same bots** (`ab-stock.sh`, `/root/mf-scratch/atm11-stock`) **crashed**:
   the watchdog killed it ("A single server tick took 60.00 seconds", same `max-tick-time=60000`) with 22
   of 30 bots joined, still at spawn, before placement. So MultiForge carries this load where stock does
   not, but clustered play stays slow. Levers left: fewer chunks per player (Ari's call:
   `view-distance`/`simulation-distance` 10 → 8 on the production server cuts tracked chunks by ~35% and
   spawning work with it), more cores (helps spread play only), or splitting one region's work (design
   change).
3. ATM11 tick rate: the rest of the serial lane needs a cheaper hand-off (batching), which changes the
   barrier tick model and needs Ari's OK (CLAUDE.md), see OWNER-ONLY.
4. Held on purpose, not started: outer Gradle 9 / Spotless 8; the ATM10 serial-lane hot spots above.

### OWNER-ONLY (needs Ari)
- **In-game check on the live ATM10 server** (needs a player): Pollen Sieve into an Advanced Beehive;
  Mekanism multiblocks forming and running. Agents never touch LXC 60622.
- **Moving the live ATM10 server to ATM10 8.7 on v1.14.4** (Ari's call; recipe under Deployments, pack
  files in `~/mf-packs/atm10-8.7`). The live server is still ATM10 8.6 on v1.13.1.
- **More cores for LXC 60627** (Pelican, 8 cores; it is not on `proxmox-host`): 30 spread players reach
  8.6 TPS at best on 8 cores.
- **Approve or reject the batched serial-lane hand-off design** (changes the barrier tick model).
- **ATM11 view/simulation distance** (production `server.properties`, now 10/10): 8/8 would cut per-player
  chunk and tracking work by ~35%; recommended if crowds gather in one area.
- **Opening ATM11 (atm11.nullsect0r.dev) to the community** after a real-player playtest; MOTD and server
  icon.

### Watcher
`~/Projects/multiforge-watch` (systemd user timer `multiforge-watch.timer`, every 2 h): diffs open PRs,
the latest nightly on main and port/26.1.2, and the newest ATM11 file on CurseForge; logs changes to
`~/.local/state/multiforge-watch/watch.log` and sends a desktop notification. Stop with
`systemctl --user disable --now multiforge-watch.timer`.

## Deployments
- **Live ATM10** (production, players): Crafty 4.10.8 server "ATM 10"
  (id `c27b8b65-a9fb-4bd9-b3ce-9df434c9b4bb`) on LXC 60622 `CraftyController`, port 25565,
  `mc.nullsect0r.dev`, ATM10 8.6, MultiForge v1.13.1. Crafty runs as `crafty.service`. Rollback: `multiforge-update.sh --rollback`. **Jarvis must not touch 60622** (Ari's standing rule, enforced in
  Jarvis's guard): updates to the live server go through Ari. The recipe ZCode used with Ari
  present: confirm nobody is online, stop through the Crafty panel, run the release's
  `multiforge-update.sh` as the `crafty` user (checksum it against `SHA256SUMS`), check
  `grep multiforge run.sh`, start through the panel (about 85 s to `Done`; a normal boot logs
  about 129 pre-existing ERROR lines from the pack).
- **ATM11** on the Pelican panel (LXC 60627, panel + wings), server `c6266a6a`, egg
  "MultiForge Modpack (26.1)", MultiForge 2.0.2 stable (since 2026-12-31), pack ServerFiles-1.0.0 (since 2026-12-28). Players
  join `atm11.nullsect0r.dev` through mc-router on the Proxy VM 60604
  (`/root/mc-router/routes-config.json`, not hot-reloaded: `docker restart mc-router`). Still open:
  a real-player playtest, MOTD and server icon.

## Environment notes (Ari's machines)
- `export JAVA_HOME=/usr/lib/jvm/java-21-jetbrains` for the 1.21.1 line (default java is 27).
  The 26.1 line needs JDK 25: `/home/aric/jdks/jdk-25.0.5.1+2`. On AriPC the JDK 21 is
  `/usr/lib/jvm/java-21-temurin` (the default) and the JDK 25 is at the same `~/jdks` path; /home
  has only about 16 GB free, too little for a local fork `setup`, so fork builds rely on CI.
- Fork builds consume api+runtime from mavenLocal: run
  `:multiforge-api:publishToMavenLocal :multiforge-runtime:publishToMavenLocal` first, and never
  publish with uncommitted scheduler work in the tree. `release.yml` must keep
  `--no-configuration-cache`.
- `grep` is ugrep (`/usr/bin/grep -a` for raw output); quote `===` in zsh.
- CI: full fork GameTests about 5–8 min, release run about 12 min. Maven Central flakes
  occasionally (rerun).
- Never route Ari's laptop through a Tailscale exit node (kills his internet).
- Full past context: ZCode notes in `~/.zcode/cli/memories/projects/multiforge-*/memory/` on the
  laptop (`v1-11-1-release-state.md` has the whole release history).
