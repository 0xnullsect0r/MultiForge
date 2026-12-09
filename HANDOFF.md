# Handoff: where MultiForge stands (2026-12-09)

Written for the next agent (Jarvis / Claude Code). Rebuilt from the ZCode "MultiForge" session
(last run 2026-12-08) and ZCode's project notes. ZCode ran on GLM; from here on work happens in
Claude Code. House rules are in CLAUDE.md, CONTRIBUTING.md and RELEASING.md; this file is state.

## The two release lines
| Line | Branch | Tags | Latest |
|---|---|---|---|
| Minecraft 1.21.1 (ATM10) | `develop` → `main` (PRs, required checks on `main`) | `v1.X.Y` | **v1.12.8** (2026-12-08) |
| Minecraft 26.1.2 (ATM11) | `port/26.1.2` (worktree `~/MultiForge-port`) | `mc26.1.2-v2.X.Y-alpha.N` | **mc26.1.2-v2.0.0-alpha.2** (2026-12-04, prerelease) |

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

## Open work (in rough priority)
1. **In-game check** that the Pollen Sieve now goes into an Advanced Beehive on live ATM10
   (needs a player; Ari).
2. **Port #120 to `port/26.1.2`**: the 26.1 line has the identical barrier check.
3. **Release v1.12.9** when ready (#120 is the only change since v1.12.8). Live ATM10 update
   afterwards is Ari's call.
4. **ATM11 egg fix, PR #111** (`feat/atm11-egg`, worktree `~/MultiForge-egg`): it targets
   `develop` but is built on the 26.1 port (47 commits), so merging it as-is would pull the port
   into `develop`. Retarget it at `port/26.1.2` (or cherry-pick its 3 egg commits onto develop).
   The fix itself is already live on the Pelican panel.
5. **`fix/backport-cross-region`** (8 commits: cross-region crash/ordering fixes backported to
   1.21.1, plus a `v1.13.0` version bump; worktree on Drive 2 at
   `multiforge-lines/backport-1.21`). It was never pushed until 2026-12-09 and is 26 commits behind
   `develop`: rebase, drop or redo the version bump through RELEASING.md, open a PR.
6. Next candidates noted by ZCode, not started: Phase 1 group-by-group patch port onto the 26.1
   tree; fork drift 21.1.251 → 21.1.268 on the 1.21.1 line; Dependabot PRs #112–#116 and #73
   (outer Gradle 9 was held on purpose); long soaks.

## Deployments
- **Live ATM10** (production, players): Crafty 4.10.8 server "ATM 10"
  (id `c27b8b65-a9fb-4bd9-b3ce-9df434c9b4bb`) on LXC 60622 `CraftyController`, port 25565,
  `mc.nullsect0r.dev`, MultiForge v1.12.8. Rollback: `multiforge-update.sh --rollback` (1.12.6 kept
  in `.multiforge-backup/`). **Jarvis must not touch 60622** (Ari's standing rule, enforced in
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
  The 26.1 line needs JDK 25: `/home/aric/jdks/jdk-25.0.5.1+2`.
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
