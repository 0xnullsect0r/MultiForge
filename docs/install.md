# Installing MultiForge

MultiForge ships three install methods, each suited to a different starting point. To update an existing MultiForge server, or install with one command, see [Updating](#updating).

| Method | Best for | Starts from | Migration effort |
|---|---|---|---|
| **[Fresh installer JAR](#method-1--fresh-installer-jar)** | New MultiForge servers on bare-metal Linux/Windows/macOS, systemd deployments | Empty directory | ~10 min |
| **[Drop-in replacement ZIP](#method-2--drop-in-replacement-zip)** | Existing NeoForge 1.21.1 servers with an already-loved world, mods, configs | Working NeoForge server | ~10 min (converts in place) + your usual restart |
| **[Pelican Panel / Pterodactyl egg](#method-3--pelican-panel--pterodactyl-egg)** | Anyone hosting via a panel — Pelican, Pterodactyl, or any fork | Panel install + egg import | ~2 min (import) + normal panel server-create flow |

All three land the same runtime + patched NeoForge fork. Post-install steps (EULA, `multiforge-server.toml`, mods, world) are the same regardless of how you installed.

> **The 26.1.2 line (`mc26.1.2-v2.X.Y`) is stable from `mc26.1.2-v2.0.0`; its `-alpha.N` tags are prereleases.** It is never GitHub's `latest` (that is the 1.21.1 line). Everything below describes the 1.21.1 line unless it says otherwise. On 26.1.2:
>
> - **JDK 25 exactly.** `run.sh`, `run.bat`, the converter and the updater refuse any other Java.
> - **Name the release.** GitHub's `latest` is always a 1.21.1 release and never moves a server to 26.x; the updater refuses a 26.x server that does not name one:
>   `curl -fsSL https://github.com/0xnullsect0r/MultiForge/releases/download/mc26.1.2-v2.0.0/multiforge-update.sh | MF_VERSION=mc26.1.2-v2.0.0 JAVA_HOME=/path/to/jdk-25 sh`
> - **No crossing versions.** The updater and the converter refuse to move a server between Minecraft versions in either direction, because loading a world in a newer version upgrades it for good and a modpack's mods load on one version only.
> - **`pelican-egg.json` is the 1.21.1 egg (Java 21).** Do not use it for 26.1.2; the modpack egg for 26.1 is separate and needs an exact version.
> - **Give a modpack-egg server a memory limit.** Its heap is 80% of the container's memory. With the panel's memory at 0 (unlimited) the JVM would size it from the whole host, so the egg then caps the heap at 12 GB; set a real limit instead: 48 GB (a ~40 GB heap) for All the Mods 11 with many players; the 30-player soaks peaked at 23 GB resident with a ~4.5 GB live set.
> - **No client debug mod yet.** `multiforge-client` is not ported to 26.1.2.

**Requirements**

- **JDK 21 exactly.** MultiForge (like NeoForge 1.21.1 itself) does *not* run on JDK 22 or newer. Any 1.21.1 modpack that uses SpongeMixin (ATM10, ATM9, AllTheModsX, most kitchen-sink packs) crashes at mod-scan with `Unsupported class file major version 7X` on JDK 22+ because the bundled mixin transformer's class-file reader only understands Java 21 bytecode. Common trap: `java -version` shows JDK 24/25/26 because you installed the "latest" JDK from your distro. Install Temurin 21 (`brew install temurin@21` / `apt install temurin-21-jdk` / `pacman -S jdk21-temurin`) and either set `JAVA_HOME=/path/to/jdk-21` or invoke the launcher with an explicit path (`JAVA_HOME=/usr/lib/jvm/temurin-21-jdk ./run.sh`). From v1.11.1 the `run.sh` / `run.bat` the installer writes refuse to start on anything but Java 21 and name the JDK they found. `java -jar server.jar` runs in whatever JVM starts it, so use `./run.sh` or name the JDK 21 explicitly.
- **8 GB RAM** per typical server (adjust via `-Xmx`).
- **MC 1.21.1 server directory shape**: `world/`, `mods/`, `config/`, `eula.txt`.

**License** — MultiForge is [GPL-3.0-only](../LICENSE). No token, no activation, no phone-home.

---

## Updating

One command installs MultiForge into a server directory or updates it to the latest release. Run it from the server directory (stop the server first):

```
curl -fsSL https://github.com/0xnullsect0r/MultiForge/releases/latest/download/multiforge-update.sh | sh
```

Then start the server with:

```
./run.sh
```

`./run.sh` checks for Java 21 and reads its JVM flags (set `-Xmx` there) from `user_jvm_args.txt`. `java -jar server.jar nogui` also works, but runs in whatever JVM starts it, so give it the JDK 21 path: `/path/to/jdk-21/bin/java -Xmx8G -jar server.jar nogui` (the updater prints the path it checked). Size `-Xmx` to the machine; 8 GB is a starting point for a modpack.

What it does, every run:

- Downloads the release's installer, `server.jar`, `multiforge-scanner.jar` and `SHA256SUMS`, and checks the checksums.
- Runs the installer, which rewrites `run.sh`/`run.bat` to launch the new version.
- **Replaces `server.jar` every time.** It is NeoForged's [server starter](https://github.com/NeoForged/serverstarterjar) (LGPL-2.1, mirrored unchanged): it reads `run.sh` and launches the version named there in the same JVM, so it can never start an old one.
- Installs `multiforge-scanner.jar` next to `server.jar`, where `/multiforge certify` looks for it.
- Leaves exactly one version under `libraries/net/neoforged/neoforge/`. The version it replaced goes to `.multiforge-backup/` with the previous `run.sh`, `run.bat`, `server.jar` and scanner.
- Keeps your `user_jvm_args.txt`.

What it never touches: `config/` (including `config/multiforge-server.toml` — MultiForge only writes that file when it does not exist, and settings a newer version adds take their defaults until you set them), `mods/`, the world, `server.properties`, `eula.txt`, and the ops/whitelist/ban lists.

It refuses to run while a server is running in the directory, and needs JDK 21.

Options:

```
curl -fsSL .../multiforge-update.sh | sh -s -- /path/to/server      # a directory other than the current one
curl -fsSL .../multiforge-update.sh | sh -s -- --rollback           # back to the version in .multiforge-backup/ (run again to return)
curl -fsSL .../multiforge-update.sh | MF_VERSION=v1.8.0 sh          # a specific release instead of the latest
```

`MF_BASE_URL` points it at another asset location (a mirror, or `file:///path/to/assets` for testing), and `JAVA_HOME` selects the JDK. `scripts/test-multiforge-update.sh` checks the whole flow against a real install.

The same command does a fresh install into an empty directory, and converts an existing stock NeoForge 1.21.1 server (the stock version becomes the rollback point). Accept the EULA with `echo eula=true > eula.txt` before the first start.

### Upgrading to v1.11.0

v1.11.0 fixes entities left in limbo by v1.10 (known to the world but never ticked, never despawned, saved and reloaded like normal mobs). A world that ran v1.10 in `hybrid` mode may hold thousands of them, often water mobs around force-loaded bases. On a live server:

1. **Back up the world** (and `config/`) before updating. The updater never touches them, but the first boot re-activates any limbo entities.
2. Update and start the server as above.
3. Run `/multiforge entities audit` in each busy dimension (or with no world, for all). The three gaps (`known-visible`, `accessible-visible`, `ticking-ticklist`) should be 0; anything else is limbo left from v1.10.
4. Run `/multiforge entities audit heal`. The server also heals on its own every minute, but running it once by hand shows what it fixed. Revived mobs tick again, count toward mob caps and despawn normally, so expect a short burst of despawns and some extra load while a large backlog clears.
5. Watch `/multiforge entities` and `/multiforge region list` for a while. The gaps should stay at 0 and `/multiforge probes entity.limbo.healed` should not grow.

**Entity activation range is on by default.** A mob more than 32 blocks from every player (16 for water and ambient mobs, 48 for raiders) runs its full tick only once a second and otherwise just ages. Items, projectiles, minecarts, Create contraptions, bosses, and busy mobs (targeting, leashed, ridden, hurt, in love, falling or in water) always tick. Mob farms that run with nobody nearby (breeders, villager trading halls and iron farms far from any player, and AI-driven farms) will run slower. Add their mobs to `activationExempt` in `config/multiforge-server.toml`, raise the range, or set `activation = false`. See [compatibility.md §3.1](compatibility.md#31-entity-activation-range-and-the-push-cap-behaviour-change). Entity pushing is also capped at 8 entities per tick; cramming damage is unchanged.

**Behind a TCP router or proxy (`mc-router`, HAProxy).** To see real player IPs, have the proxy send PROXY protocol and set this in `config/multiforge-server.toml`:

```toml
[network]
proxyProtocol = true
trustedProxies = ["10.0.0.5/32"]   # the proxy's IP or CIDR block; host names are not accepted
```

Change the server and the proxy together and restart: with this on, every connection must come from a trusted proxy and carry the header, so other direct connections are closed. Keep `prevent-proxy-connections=false` until real IPs show up in the login log. A panel on the same machine, such as Crafty, can still read status and player counts over `127.0.0.1`, but a local connection without a PROXY header cannot log in.

**Kill switches.** Every new behaviour has a switch in `config/multiforge-server.toml`, and a JVM flag for one run: `entities.activation`, `entities.maxEntityCollisions` (`0` = Vanilla), `entities.deferVisibility`, `perf.lockFreeOutsidePhase`, `perf.workerChunkCache`, plus `-Dmultiforge.entities.autoHeal=false` and `-Dmultiforge.hangReport=false`. The table is in [perf-tuning.md § Kill switches](perf-tuning.md#kill-switches). An existing config file gets no new keys written; they take their defaults until you add them.

---

## Method 1 — Fresh installer JAR

The Fabric-installer-shaped path: run a small JAR that lays out a fresh MultiForge server directory. Best for bare-metal deployments, systemd services, or operators who want direct control over the launch command.

### Steps

1. **Download the installer** from the [latest release](https://github.com/0xnullsect0r/MultiForge/releases/latest):

   ```
   curl -LO https://github.com/0xnullsect0r/MultiForge/releases/latest/download/multiforge-installer.jar
   ```

2. **Run the installer** into a fresh directory:

   ```
   mkdir my-mf-server && cd my-mf-server
   java -jar ../multiforge-installer.jar --installServer .
   ```

   The installer is standard NeoForge-format — `--installServer <dir>` writes a complete server layout. This drops (abridged):

   ```
   my-mf-server/
   ├── libraries/                              # Minecraft server + NeoForge + MultiForge libraries
   │   └── net/neoforged/neoforge/<v>/
   │       └── unix_args.txt                    # NeoForge's classpath / modulepath args
   ├── run.sh                                   # NeoForge launcher (calls `java @user_jvm_args.txt @…/unix_args.txt "$@"`)
   ├── run.bat                                  # Windows launcher
   ├── user_jvm_args.txt                        # edit -Xmx here (defaults to 2G)
   └── server.properties                        # created on first boot
   ```

   MultiForge's own `config/multiforge-server.toml` gets written by the runtime on first boot; edit it after the initial run to tune cores/threads/region-size.

3. **Accept the EULA** (the fork installer doesn't seed `eula.txt` — write it fresh):

   ```
   echo "eula=true" > eula.txt
   ```

4. **Configure** (optional — defaults work):

   ```
   $EDITOR config/multiforge-server.toml     # cores, threads-per-core, region size, entity activation, …
   ```

5. **Copy your mods and world** (if migrating from a previous NeoForge install):

   ```
   cp -r /path/to/old-server/mods .
   cp -r /path/to/old-server/world .
   ```

6. **Start the server:**

   ```
   ./run.sh              # Linux/macOS
   run.bat               # Windows
   ```

### Installer CLI reference

MultiForge's installer is the standard NeoForge installer, patched to install the MultiForge fork. Full CLI options:

```
java -jar multiforge-installer.jar --installServer <dir>   # write a fresh server layout into <dir>
java -jar multiforge-installer.jar --installClient <dir>   # write a client layout (rarely used for MultiForge — server-side project)
java -jar multiforge-installer.jar --extract <dir>         # extract raw installer resources
java -jar multiforge-installer.jar --help                  # full CLI help
```

The `--installServer` flow needs internet on first run (downloads the Minecraft server jar + a handful of Java libraries from Mojang/NeoForge/Maven Central). Everything is cached under `libraries/`.

### Systemd unit (optional)

```ini
# /etc/systemd/system/multiforge.service
[Unit]
Description=MultiForge Minecraft server
After=network-online.target

[Service]
Type=simple
User=minecraft
WorkingDirectory=/opt/multiforge
ExecStart=/opt/multiforge/run.sh
Restart=on-failure
RestartSec=10

[Install]
WantedBy=multi-user.target
```

```
sudo systemctl daemon-reload
sudo systemctl enable --now multiforge
journalctl -u multiforge -f
```

---

## Method 2 — Drop-in replacement ZIP

Convert an existing NeoForge 1.21.1 server directory to MultiForge in place, without touching your world, mods, or configs. Best for servers already running stock NeoForge.

> **What this archive is.** It carries the MultiForge installer plus a converter script — not a finished server. A completed install is ~180 MB and includes Mojang's `server-1.21.1.jar` along with the patched derivatives built from it, and none of that may be redistributed. So the archive downloads from Mojang and applies MultiForge's patches on your machine, exactly as the NeoForge installer does. Expect ~10 MB down, ~180 MB in `libraries/` after.
>
> Versions before v1.5.0 shipped a ~320 KB archive containing only `multiforge-runtime.jar` and a launcher for `net.multiforge.runtime.bootstrap.Main` — a class that never existed. It failed at startup with `Could not find or load main class`. If you have one of those, discard it.

### Steps

1. **Stop your NeoForge server** cleanly and wait for it to finish saving:

   ```
   # In your server console (or via RCON):
   /save-all flush
   /stop
   ```

2. **Back up your world:**

   ```
   cd /path/to/your/server
   tar czf backup-$(date +%F).tgz world/ mods/ config/ server.properties eula.txt
   ```

3. **Download and unzip into the server directory:**

   ```
   curl -LO https://github.com/0xnullsect0r/MultiForge/releases/latest/download/multiforge-replacement.zip
   unzip multiforge-replacement.zip
   ```

   Adds:

   ```
   multiforge/multiforge-installer.jar     # the MultiForge installer
   install-multiforge.sh                   # Linux/macOS converter
   install-multiforge.bat                  # Windows converter
   config/multiforge-server.toml.example
   README-MULTIFORGE.txt
   ```

4. **Run the converter:**

   ```
   chmod +x install-multiforge.sh
   ./install-multiforge.sh
   ```

   (Windows: `install-multiforge.bat`.)

   It refuses to run on anything but JDK 21, naming the version it found. If your default JDK is wrong, point it at the right one:

   ```
   JAVA_HOME=/usr/lib/jvm/temurin-21-jdk ./install-multiforge.sh
   ```

   What it does, in order: preflights the JDK, backs up `run.sh` / `run.bat` / `user_jvm_args.txt` to `*.pre-multiforge-<timestamp>.bak` (only on the first run, so the backups are always the originals), runs the installer against the current directory (its `run.sh` checks for Java 21 itself), and writes `config/multiforge-server.toml` and `eula.txt` if they are absent.

   Needs internet the first time — it downloads the Minecraft server jar and the NeoForge libraries.

5. **Configure MultiForge** (the default is one worker per available processor; adjust to your box):

   ```
   $EDITOR config/multiforge-server.toml
   ```

6. **Start the server:**

   ```
   ./run.sh
   ```

### What changed on disk

| Path | Change |
|---|---|
| `libraries/` | NeoForge + MultiForge + Minecraft artifacts added |
| `run.sh`, `run.bat` | regenerated (with a Java 21 check); originals kept as `*.pre-multiforge-<timestamp>.bak` |
| `user_jvm_args.txt` | kept if present; a copy is backed up too |
| `config/multiforge-server.toml` | written if absent |
| `eula.txt` | written if absent, as `eula=false` |

Nothing under `world/`, `mods/`, or the rest of `config/` is touched.

### Rolling back

Beyond the launcher and `libraries/`, MultiForge writes only its own config files:
- `config/multiforge-server.toml` (workers, mode, region size, violation policy)
- `config/multiforge-mods.toml` (per-mod thread-safety classification)
- `config/multiforge-region-pins.toml` (only if you pin regions)

It adds nothing to `world/`: chunks, entities and player data are saved by Vanilla's own code, so the world stays readable by upstream NeoForge. To roll back:

```
# /stop the server first
mv run.sh.pre-multiforge-*.bak run.sh              # restore the stock launcher
mv user_jvm_args.txt.pre-multiforge-*.bak user_jvm_args.txt
rm -f config/multiforge-*.toml
./run.sh                                           # back on stock NeoForge
```

The MultiForge artifacts left under `libraries/net/neoforged/neoforge/21.1.251-multiforge-*/` are inert once the launcher no longer points at them; delete that directory too if you want the space back.

That the world stays compatible is checked, not assumed: the vanilla-parity gate ticks one world on stock NeoForge and on MultiForge and compares the terrain chunk by chunk ([docs/verification/README.md](verification/README.md)).

---

## Method 3 — Pelican Panel / Pterodactyl egg

If you host Minecraft servers through a panel (Pelican Panel, Pterodactyl, or any compatible fork), MultiForge ships a ready-to-import egg at [`pelican-egg.json`](https://github.com/0xnullsect0r/MultiForge/blob/main/pelican-egg.json). It's also attached to every GitHub Release as an asset.

### Import steps

1. **Download the egg** — grab `pelican-egg.json` from the [latest release](https://github.com/0xnullsect0r/MultiForge/releases/latest) or the repo root.
2. **Import into your panel:**
   - Pelican Panel: **Admin → Nests → select or create a nest → Import Egg** and upload the JSON.
   - Pterodactyl: same flow (**Nests → Import Egg**).
3. **Create a server** using the newly-imported MultiForge egg. On first boot the panel runs the egg's install script — which downloads the MultiForge fork installer from GitHub Releases and lays out a fresh NeoForge-with-MultiForge server directory.

### Egg variables

| Variable | Default | Meaning |
|---|---|---|
| `MULTIFORGE_VERSION` | `latest` | Which release to install: `latest`, or a version such as `1.11.1` (a leading `v` is accepted). |
| `DOWNLOAD_URL` | GitHub Releases template | Where to fetch the installer from. Only override for a mirror or a custom build. Not user-editable by default. |
| `MC_VERSION` | `1.21.1` | Display-only; used by the panel UI to show which MC version the server targets. |
| `SERVER_JARFILE` | `multiforge.jar` | Fallback jar name, used only if the install left no `unix_args.txt`. The normal flow doesn't use it. |

The startup command mirrors NeoForge's own `run.sh`:

```
java @user_jvm_args.txt -Xms128M -Xmx{{SERVER_MEMORY}}M -Dterminal.jline=false -Dterminal.ansi=true @unix_args.txt nogui
```

`SERVER_MEMORY` is a Pelican-provided variable derived from the container's memory allocation.

### What the install script does

It runs in an `eclipse-temurin:21-jdk` container (the installer is a Java program and MultiForge needs Java 21):

1. Downloads the installer from the release (`multiforge-installer.jar` for `latest`, `multiforge-<v>-installer.jar` for a pinned version) and checks it against the release's `SHA256SUMS`.
2. Runs `java -jar <installer> --installServer /mnt/server`.
3. Symlinks `libraries/net/neoforged/neoforge/<v>/unix_args.txt` to `/mnt/server/unix_args.txt` (the startup command's `@unix_args.txt` expects it at top level).
4. Creates `mods/` and `config/` if not present.

It does not accept the Minecraft EULA for you: the egg's EULA feature asks on first start. The resulting layout is identical to Method 1's fresh-installer flow. `config/multiforge-server.toml` is written by the server on its first start, and mod installation, world backups, etc. work per your panel's normal UX. To update, reinstall the server from the panel (worlds, `mods/` and `config/` stay), or run the updater in the server's directory.

### Requirements

- A panel supporting the Pelican-format egg schema (`PLCN_v1`) — Pelican Panel or Pterodactyl current versions.
- The container running the server needs Java 21: the egg offers only `ghcr.io/parkervcp/yolks:java_21`. Newer Java versions cannot load 1.21.1 mods.
- Sufficient memory allocation on the panel (default startup uses `-Xms128M -Xmx{{SERVER_MEMORY}}M` — allocate 4-8 GB for a normal MultiForge server).

### Troubleshooting

- **Install fails at "ERROR: DOWNLOAD_URL is not set":** the panel didn't pass the variable. Check the server's variable overrides in the panel UI.
- **Install downloads but "downloaded file is not a jar":** likely a 404 (the release doesn't have the expected asset for the specified version). Set `MULTIFORGE_VERSION=latest` to bypass; check the release page for the actual asset name.
- **Server boots but crashes at mod-loading:** same as any modded server — check the log for the offending mod's stack trace, remove it from `mods/`.

---

## Verify your install worked

Once the server is up, the boot log identifies the fork and shows the runtime starting:

```
NeoForge mod loading, version 21.1.251-multiforge-<ver>, for MC 1.21.1
multiforge:debug/v1 emitters installed (heartbeat + region-map + pin-list + violations)
MultiForge: /multiforge Brigadier tree registered with tab-completion
```

Then, from the console or RCON (op level):

```
/multiforge region list          # regions per world, with their sections
/multiforge tickstats            # mean/p50/p95/p99/max MSPT and ten-minute TPS
/multiforge config show          # the active configuration
```

For deep observability (region borders, MSPT heatmap, live pin selection) download the [MultiForge client debug mod](https://github.com/0xnullsect0r/MultiForge/releases/latest/download/multiforge-client.jar) and drop it into your Minecraft client's `mods/` folder. It loads on any NeoForge 1.21.1 client and stays inert until you connect to a MultiForge server (which advertises the `multiforge:debug/v1` channel).

---

## Troubleshooting

**"Unsupported class file major version 7X" at mod scan.** Your `java` is a JDK newer than 21 (`70` = JDK 26, `69` = JDK 25, `68` = JDK 24, `67` = JDK 23, `66` = JDK 22). SpongeMixin — bundled by nearly every 1.21.1 mod, including everything in ATM10 / AllTheModsX / most kitchen-sink packs — ships a class-file reader that only understands Java 21 bytecode and rejects anything newer, which crashes mod-loading before MultiForge or NeoForge ever gets a chance to run. Fix: install Temurin 21 (`sudo pacman -S jdk21-temurin` / `apt install temurin-21-jdk` / `brew install temurin@21`), then re-invoke the launcher with an explicit JDK path — for example `JAVA_HOME=/usr/lib/jvm/temurin-21-jdk ./run.sh`. From v1.11.1 the installer-generated `run.sh` and `run.bat` refuse to start on anything but Java 21, with this message. See Requirements above.

**Mods refuse to load: "Mod X requires neoforge 21.1.NNN or above / Currently, neoforge is 21.1.251-multiforge-…".** MultiForge is based on NeoForge 21.1.251, the latest 1.21.1 release; a mod needing something newer is refused by stock NeoForge 21.1.251 too. See [`compatibility.md`](compatibility.md). If instead the line reads `Currently, neoforge is 1.21.1-v…-beta`, you are on v1.5.0 or older, where the reported version was not a NeoForge version at all and *every* mod was refused; upgrade to v1.5.1+.

**Server won't boot: `error: cannot find symbol` / `NoClassDefFoundError`.** The runtime jar didn't land on the classpath. Verify the MultiForge artifacts exist under `libraries/net/neoforged/neoforge/<version>/` and that `run.sh` points at that version's `unix_args.txt`.

**"EULA not accepted" on first boot.** Edit `eula.txt` to `eula=true`.

**Is MultiForge actually running?** The fork identifies itself in three places at boot:

```
ModLauncher running: args [..., --fml.neoForgeVersion, 21.1.251-multiforge-<ver>, ...]
NeoForge mod loading, version 21.1.251-multiforge-<ver>, for MC 1.21.1
multiforge:debug/v1 emitters installed (heartbeat + region-map + pin-list + violations)
MultiForge: /multiforge Brigadier tree registered with tab-completion
```

The `emitters installed` line is the meaningful one — it is only reached when the regionized scheduler host exists, so seeing it proves the runtime is live rather than merely present on the classpath. If instead you see `no scheduler host on ServerAboutToStart; channel disabled this boot`, the runtime did not initialise.

Once running, `/multiforge region list` and `/multiforge config` report live region and worker state from the server console.

**Warnings like `[region-tick.no-regionizer-skip::minecraft:the_nether] … has no materialised regionizer yet — skipping this tick`** are normal at startup: a dimension gets a regionizer when chunks first load there, so dimensions nobody has entered skip their tick until then.

**`[region-tick.overrun] region … tick body took …ms`.** A region spent longer than the watchdog threshold (500 ms) on its own work in one tick; waits for chunk generation are not counted. Occasional ones during heavy exploration are lag spikes, as on any server; constant ones mean one region carries too much — see [docs/perf-tuning.md](perf-tuning.md). In `mode = "strict"` an overrun stops the server: strict mode is for testing, not production.

**A mod misbehaves only on MultiForge.** Mark it `legacy` in `config/multiforge-mods.toml` (`[mods]` table, `modid = "legacy"`) so its event listeners run one at a time on the server thread, and report it. See [docs/legacy-compat.md](legacy-compat.md).

---

## What's next

- **Configure for your workload** — [docs/perf-tuning.md](perf-tuning.md) covers worker count, region size and pins.
- **Understand the model** — [docs/design/barrier-tick-model.md](design/barrier-tick-model.md) is the design; [docs/regions.md](regions.md) explains how regions form, merge and split.
- **Port a mod** — [docs/mod-porting.md](mod-porting.md) covers common patterns for mods that assume single-threaded access.
- **Debug violations** — [docs/debugging-violations.md](debugging-violations.md) explains the `ProbeRegistry`/`ViolationLogger` output when the ownership enforcer fires.
