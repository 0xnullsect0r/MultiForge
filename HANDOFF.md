# Handoff: where MultiForge stands (2026-12-09, updated after v1.13.0 and 2.0.0-alpha.3)

Written for the next agent (Jarvis / Claude Code). Rebuilt from the ZCode "MultiForge" session
(last run 2026-12-08) and ZCode's project notes. ZCode ran on GLM; from here on work happens in
Claude Code. House rules are in CLAUDE.md, CONTRIBUTING.md and RELEASING.md; this file is state.

## The two release lines
| Line | Branch | Tags | Latest |
|---|---|---|---|
| Minecraft 1.21.1 (ATM10) | `develop` → `main` (PRs, required checks on `main`) | `v1.X.Y` | **v1.13.0** (2026-12-09) |
| Minecraft 26.1.2 (ATM11) | `port/26.1.2` (worktree `~/MultiForge-port`) | `mc26.1.2-v2.X.Y-alpha.N` | **mc26.1.2-v2.0.0-alpha.3** (2026-12-09, prerelease) |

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

## Open work (in rough priority)
1. **Live ATM10 update to v1.13.0** (Ari deploys it himself; agents never touch 60622) and the
   **in-game check** that the Pollen Sieve goes into an Advanced Beehive (needs a player).
   `multiforge-update.sh` is byte-identical in v1.12.9 and v1.13.0 (sha256 `6b223ccf…0e353`).
2. ATM11 on Pelican is on alpha.2; moving it to alpha.3 and a real-player playtest are Ari's call.
3. Next candidates noted by ZCode, not started: Phase 1 group-by-group patch port onto the 26.1
   tree; fork drift 21.1.251 → 21.1.268 on the 1.21.1 line; Dependabot PRs #112–#116 and #73
   (outer Gradle 9 was held on purpose); long soaks.

## Deployments
- **Live ATM10** (production, players): Crafty 4.10.8 server "ATM 10"
  (id `c27b8b65-a9fb-4bd9-b3ce-9df434c9b4bb`) on LXC 60622 `CraftyController`, port 25565,
  `mc.nullsect0r.dev`, MultiForge v1.12.8 (v1.12.9 and v1.13.0 released, not deployed). Rollback: `multiforge-update.sh --rollback`
  (1.12.6 kept in `.multiforge-backup/`). **Jarvis must not touch 60622** (Ari's standing rule, enforced in
  Jarvis's guard): updates to the live server go through Ari. The recipe ZCode used with Ari
  present: confirm nobody is online, stop through the Crafty panel, run the release's
  `multiforge-update.sh` as the `crafty` user (checksum it against `SHA256SUMS`), check
  `grep multiforge run.sh`, start through the panel (about 85 s to `Done`; a normal boot logs
  about 129 pre-existing ERROR lines from the pack).
- **ATM11** on the Pelican panel (LXC 60627, panel + wings), server `c6266a6a`, egg
  "MultiForge Modpack (26.1)", MultiForge 2.0.0-alpha.2, pack ServerFiles-0.16.0-beta. Players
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
