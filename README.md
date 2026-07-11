# AzoxUtils

An all-in-one utility / essentials-style plugin for **Paper 26.2** (the latest Minecraft release under
Mojang's new version numbering — *not* "1.21.9"), Java 21. Bundles warps, homes, teleport requests,
virtual crafting stations, admin tools, player tools, kits, direct messages, and game/world controls
into one plugin with a modern UX built on Paper's **Dialog API** and the **Brigadier** command registrar.

- **Modern UI** — every browser/prompt renders as a Paper Dialog popup by default, with
  per-module fallbacks to chest GUIs or clickable chat.
- **Pluggable storage** — YAML by default, SQLite optional, same behaviour either way.
- **No economy, no dependencies** — drop the jar in and go. SQLite driver is shaded in.
- **Fully configurable** — permission tiers, teleport warmups, per-world RTP, in-game kit
  editing, MiniMessage-formatted messages.

---

## Install

1. Build the jar (see below) or grab `AzoxUtils.jar`.
2. Drop it into your server's `plugins/` folder.
3. Start the server. `config.yml`, `messages.yml`, and a `data/` folder are generated on first run.
4. (Optional) Edit `config.yml`, then `/reload` or restart.

Requires **Paper 26.2** and **Java 21**.

## Build

```bash
mvn clean package
```

Produces `target/AzoxUtils.jar` (shaded, with the SQLite driver relocated to
`com.azox.utils.libs.sqlite`).

> **paper-api coordinate:** the `pom.xml` `paper.version` property is set to
> `26.1.2.local-SNAPSHOT` (a locally-installed Paper API). If you build on a machine that only
> has the public PaperMC repo, change it to `26.1.2-R0.1-SNAPSHOT`.

---

## Command reference

Aliases are shown in parentheses. Arguments: `<required>`, `[optional]`.
Every command's permission node is listed in **[docs/CONFIGURATION.md](docs/CONFIGURATION.md)**.

### Warps — admin-set public locations
| Command | Description |
|---|---|
| `/setwarp <name>` | Save your location as a warp |
| `/warp <name>` | Teleport to a warp (with warmup) |
| `/warps` | Browse warps in a dialog/menu |
| `/renamewarp <old> <new>` | Rename a warp |
| `/delwarp <name>` | Delete a warp (confirmation) |

### Homes — player-set locations
| Command | Description |
|---|---|
| `/sethome [name]` | Set a home at your location |
| `/home [name]` | Teleport to one of your homes |
| `/homes` *(homelist)* | Browse your homes (flagship Dialog UI) |
| `/edithome <name>` | Move a home here or toggle its public visibility |
| `/renamehome <old> <new>` | Rename a home |
| `/delhome <name>` *(removehome)* | Delete a home |
| `/phome <player> <name>` *(publichome)* | Teleport to another player's public home |
| `/phomes` *(publichomes)* | Browse other players' public homes |

Home count is capped by **permission tiers** (`azox.homes.<n>`); `azox.homes.unlimited` bypasses.

### Teleport
| Command | Description |
|---|---|
| `/rtp` *(tpr, tprandom, randomtp)* | Random safe teleport within the configured radius |
| `/tpa <player>` | Request to teleport **to** a player |
| `/tpahere <player>` | Request a player to teleport **to you** |
| `/tpaccept [player]` | Accept a pending request |
| `/tpdeny [player]` | Deny a pending request |
| `/tpacceptall` | Accept all pending requests |
| `/tpcancel` | Cancel your outgoing request |
| `/tp <player>` \| `<player> <target>` \| `<x> <y> <z>` | Teleport to a player, move one player to another, or jump to coordinates |
| `/setspawn` | Set the global spawn to your location |
| `/spawn` | Teleport to spawn (with warmup) |

Requests expire after a configurable window; accepts trigger a teleport warmup.

### Workstations — virtual block GUIs (no physical block needed)
| Command | Opens |
|---|---|
| `/craft` *(wb)* | Crafting table |
| `/anvil` | Anvil |
| `/grindstone` | Grindstone |
| `/stonecutter` | Stonecutter |
| `/cartography` *(carttable)* | Cartography table |
| `/loom` | Loom |
| `/smithing` | Smithing table |
| `/enderchest` *(ec)* | Your ender chest |
| `/trash` | Disposable inventory (contents discarded on close) |

### Admin
| Command | Description |
|---|---|
| `/vanish` *(v)* | Full invisibility (hidden from tab list, mobs, join/leave) |
| `/tempban <player> <duration> [reason]` | Temporary ban (e.g. `1d2h30m`) |
| `/ban <player> [reason]` | Permanent ban |
| `/unban <player>` *(pardon)* | Lift a ban |
| `/kick <player> [reason]` | Kick a player |
| `/lightning [player\|coords]` *(smite)* | Strike lightning |
| `/burn <player> [seconds]` | Set a player on fire |
| `/extinguish <player>` *(ext)* | Put out a burning player |
| `/heal [player]` | Fully heal |
| `/feed [player]` | Fully feed |
| `/sethealth <amount> [player]` | Set health (clamped to max health) |
| `/speed <0-10>` | Set movement speed (fly if flying, else walk) |
| `/flyspeed <0-10>` | Set fly speed explicitly |
| `/enchant <enchantment> [level]` | Apply any enchantment to held item (no restrictions) |
| `/enchantclear` | Remove all enchantments from held item |

### Player
| Command | Description |
|---|---|
| `/nv` *(nightvision)* | Toggle infinite night vision (persists across relogs) |
| `/statistics` *(stats)* | Your vanilla stats (playtime, deaths, kills, distance…) |
| `/tps` | Server TPS + MSPT, colour-coded |
| `/compass` | Facing direction + degrees; `/compass spawn` for a bearing |
| `/rules` | Server rules from `config.yml` |
| `/fly [player]` | Toggle flight (targeting `[player]` needs `azox.player.fly.others`) |
| `/clear [player]` *(clean, clearinventory)* | Clear inventory, armor & offhand (clearing another player needs `azox.admin.clear`) |

### Direct messages
| Command | Description |
|---|---|
| `/msg <player> <message>` *(tell, w, dm, pm)* | Send a private message |
| `/r <message>` *(reply)* | Reply to your last conversation partner |

### Settings
| Command | Description |
|---|---|
| `/settings` *(config)* | Open your personal-preferences menu |

### Kits
| Command | Description |
|---|---|
| `/kit [name]` | Claim a kit, or open the browser with no arg |
| `/kits` | Browse available kits |
| `/createkit <name>` | Create a kit from your current inventory |
| `/editkit <name>` | Configure cooldown / one-time / first-join / permission in-game |
| `/delkit <name>` | Delete a kit (confirmation) |

Per-kit: permission, cooldown, one-time use, optional first-join grant. All editable in-game — no YAML editing.

### Game
| Command | Description |
|---|---|
| `/gamemode <mode> [player]` *(gm)* | `survival`/`creative`/`adventure`/`spectator` (or `s`/`c`/`a`/`sp`) |
| `/gms` `/gmc` `/gma` `/gmsp` `[player]` | Shortcuts for survival / creative / adventure / spectator |
| `/sun` / `/rain` / `/storm` *(thunder)* | Weather |
| `/morning` *(sunrise)* `/day` `/noon` `/sunset` *(dusk)* `/night` `/midnight` | Time presets |
| `/time <set\|add\|query> [value]` | Set, add to, or query world time |

### Player Logging — no commands, automatic audit trail

The logging module is an automatic **event-driven logger** with no commands. Every player gets a
per-UUID plain-text log at `plugins/AzoxUtils/playerdata/<uuid>/log.txt` containing:

```
Jul 10 2026
[L] [14:53:00] Login [192.168.0.1] (100.5, 64.0, -200.3)
[C] [14:55:00] /gamemode creative
[G] [14:55:01] survival -> creative
[T] [14:56:00] Took diamond_sword
- Count 1
- Slot 15
[T] [14:56:10] Took enchanted_golden_apple
- Count 4
- Slot 22
- NBT name=§6God Apple, ench=unbreaking:3,protection:4
```

| Prefix | Event | Details |
|---|---|---|
| `[L]` | Login | IP, world, coordinates (`.1` precision) |
| `[C]` | Command | The full command string (e.g. `/gamemode creative`) |
| `[G]` | Gamemode change | `old -> new` (e.g. `survival -> creative`) |
| `[T]` | Creative item take | Item key, count, target slot (or `drop`), and NBT summary when the item has a custom name, lore, or enchantments |

All four event types are independently togglable in `config.yml` under the `logging:` section.
The first line of each file is a one-time date header written on creation (not per day).
+
+### Attributes & Potions
| Command | Description |
|---|---|
| `/attb [target]` | Edit attributes with Paper Dialog sliders (self, player, or `@e[type=…]`) |
| `/potion [target]` | Apply potion effects with amplifier/duration sliders |

`/attb` lists 40 attributes (attack speed, entity interaction range, max health, gravity, scale, etc.). Each opens a slider dialog. UUIDs are deterministic per attribute to prevent modifier conflicts. Targets default to yourself; accepts player names and `@e` selectors.

---

## Configuration

Full key-by-key reference — including every permission node, UI-mode behaviour, and the storage
backends — is in **[docs/CONFIGURATION.md](docs/CONFIGURATION.md)**.

Quick pointers:
- **`storage:`** — `yaml` (default) or `sqlite`.
- **`ui:`** — `dialog` (default), `chest`, or `chat`, set globally and per module.
- **`override-vanilla-commands:`** — reserved to prefer AzoxUtils' `/gamemode`, `/time`, `/ban`, etc.
  over vanilla. **Not yet enforced in code** — AzoxUtils' commands currently shadow vanilla only by
  registering the same names.
- **`messages.yml`** — all text is MiniMessage-formatted with a shared, configurable `prefix` that
  defaults to empty.

---

## Architecture (for contributors)

Package root `com.azox.utils`. Each feature category is a self-contained **module**
(`module/<name>`) implementing `AzoxModule`; shared behaviour is consumed through a `Services`
holder. The main class registers a fixed list of 12 modules and wires the core services:

```
core/
  storage/    Storage → YamlStorage | SqliteStorage (namespaced DataStores)
  ui/         UiService renders dialog | chest | chat from a MenuSpec
  message/    Messages (MiniMessage loader + send helpers)
  cooldown/   CooldownService (per-player, per-key)
  teleport/   TeleportService (warmup, cancel-on-move/damage, safe scan)
  location/   LocationUtil (safe-spot finder, RTP sampling)
  time/       DurationParser ("1d2h30m")
  playerdata/ PlayerSettings (persistent toggles: nightvision, vanish)
  perms/      Perms (node constants)
module/       warps · homes · teleport · workstations · admin · player · kits · game · dm · settings · attributes · logging
```

Commands are registered at runtime via the Paper `COMMANDS` lifecycle event (Brigadier), so
there is no `commands:` block in `paper-plugin.yml`.
