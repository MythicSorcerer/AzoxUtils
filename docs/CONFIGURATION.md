# AzoxUtils — Configuration & Permissions Reference

This document explains **what controls what**: every `config.yml` key, every permission node,
the UI modes, and the storage backends. Companion to the command list in
[../README.md](../README.md).

---

## 1. `config.yml`

### Storage

```yaml
storage: yaml
```

| Value | Effect |
|---|---|
| `yaml` *(default)* | One human-editable `.yml` file per data namespace under `plugins/AzoxUtils/data/` (e.g. `warps.yml`, `homes.yml`, `kits.yml`). |
| `sqlite` | A single `data.db` SQLite file. One table per namespace (`az_<namespace>`), storing serialized YAML per entity. Driver is bundled — no setup. |

Both backends use the identical `Storage` API, so **data shape and plugin behaviour are the
same** either way. MySQL is planned for a future version behind the same abstraction.
Switching backends does **not** migrate existing data — export/re-import manually if you switch
on a live world.

### Vanilla command override

```yaml
override-vanilla-commands: true
```

This flag is **reserved / planned** — it is present in the config but **not yet enforced in
code**. Today, AzoxUtils commands shadow their vanilla counterparts (`/gamemode`, `/time`,
`/ban`, `/enchant`, `/kick`) simply by registering the same command names, so AzoxUtils
resolves first regardless of this flag's value. The vanilla commands remain reachable via the
`minecraft:` namespace (e.g. `/minecraft:time`). The intent, once wired up, is for `false` to
leave vanilla commands as the default resolution; until then, changing this value has no effect.

### UI mode

```yaml
ui:
  default: dialog
  homes: dialog
  warps: dialog
  kits: dialog
  player: dialog
  teleport: dialog
  settings: dialog
  dm: chat
```

Controls how **browsers, prompts, and confirmations** render. Set `default` for a global mode
and override per module. Any module not listed falls back to `default`.

| Mode | Behaviour |
|---|---|
| `dialog` *(default)* | Modern Paper Dialog popups (lists, confirmations, notices, text/number inputs). |
| `chest` | An `InventoryHolder`-backed chest GUI rendering the same menu spec. |
| `chat` | Clickable MiniMessage chat components (maximum compatibility fallback). |

The `settings` key controls the `/settings` menu surface. The `dm` key is **accepted but
unused** — direct messages (`/msg`, `/tell`, `/r`, …) are always rendered as plain chat
regardless of its value.

> **Note:** simple state-change feedback (e.g. "Set gamemode to Creative", "Home set") is
> **always** sent as a plain chat message regardless of UI mode. Only interactive
> selection/input surfaces obey these settings.

### Teleport

```yaml
teleport:
  cancel-on-move: true
  cancel-on-damage: true
  warmup-seconds: 3
  request-expiry-seconds: 60
  strict-tpahere: false
```

Applies to warps, homes, `/rtp`, and accepted `/tpa` requests.

| Key | Controls |
|---|---|
| `cancel-on-move` | Abort the warmup if the player moves. |
| `cancel-on-damage` | Abort the warmup if the player takes damage. |
| `warmup-seconds` | Delay before a teleport completes. The `azox.tp.instant` permission **bypasses** this. |
| `request-expiry-seconds` | How long a `/tpa` / `/tpahere` request stays pending before auto-expiring. |
| `strict-tpahere` *(default `false`)* | For `/tpahere`: when `true`, the target is sent to where the requester **was** when they ran the command; when `false`, to the requester's live location at accept time. Players may override this for themselves via `/settings`. |

### Random teleport (`/rtp`)

```yaml
rtp:
  default:
    min-radius: 500
    max-radius: 5000
    cooldown-seconds: 120
    max-attempts: 32
  blacklisted-worlds:
    - world_the_end
  blacklisted-biomes:
    - minecraft:ocean
    - minecraft:deep_ocean
  worlds:
    world_nether:
      min-radius: 200
      max-radius: 2000
      cooldown-seconds: 120
      max-attempts: 48
```

| Key | Controls |
|---|---|
| `default.min-radius` / `max-radius` | Ring (in blocks from world spawn) where a random point is sampled. |
| `default.cooldown-seconds` | Per-player cooldown between `/rtp` uses. |
| `default.max-attempts` | How many candidate points to test for a safe landing before giving up. |
| `blacklisted-worlds` | `/rtp` is refused in these worlds. |
| `blacklisted-biomes` | Candidate points in these biomes are rejected during the safe scan. |
| `worlds.<name>` | Per-world overrides of the four `default` keys (any subset). |

### Homes

```yaml
homes:
  default-limit: 1
  cooldown-seconds: 5
  coordinate-rounding: none
```

| Key | Controls |
|---|---|
| `default-limit` | Home count for players with no `azox.homes.<n>` tier permission. |
| `cooldown-seconds` | Cooldown between `/home` teleports. |
| `coordinate-rounding` | Rounding applied when a home is set/relocated. `none` *(default)* stores full precision; an integer `N` rounds X/Y/Z to `N` decimal places (e.g. `2` → `-18.98`); `half` snaps X/Y/Z to the nearest `0.5` ("center homes"). |

Effective limit = the **highest** `azox.homes.<n>` tier the player has, or `default-limit` if
none. `azox.homes.unlimited` removes the cap. See permissions below.

### Warps

```yaml
warps:
  cooldown-seconds: 5
```

Cooldown between `/warp` teleports.

### Flight (`/fly`)

```yaml
fly:
  persist: true
```

| Key | Controls |
|---|---|
| `persist` *(default `true`)* | Restore each player's flight state on join and re-apply it after gamemode changes, so `/fly` isn't silently disabled. Set `false` to reset flight on join / gamemode change. |

### Attributes

No configuration keys. All 40 attributes are listed in `/attb` with sliders for min/max/step/defaults matching vanilla. Modifiers use deterministic UUIDs (`azox:attr:<key>`) so reapplying replaces the previous modifier without conflicts.

### Potion effects

No configuration keys. `/potion` uses `Registry.EFFECT` for the effect list.

### Direct messages (`dm`)

```yaml
dm:
  to-format: "<gray>[<white>You</white> <dark_gray>-></dark_gray> <aqua><target></aqua>]</gray> <white><message></white>"
  from-format: "<gray>[<aqua><target></aqua> <dark_gray>-></dark_gray> <white>You</white>]</gray> <white><message></white>"
  default-reply-target: received
```

Formats for `/msg`, `/tell`, `/w`, `/r`. All formats are MiniMessage; `<target>` is the other
player and `<message>` is the body. Direct messages are always plain chat (see the `ui.dm`
note above).

| Key | Controls |
|---|---|
| `to-format` | How an outgoing message is shown to the sender. |
| `from-format` | How an incoming message is shown to the recipient. |
| `default-reply-target` | Who `/r` replies to: `received` *(default)* = the last player who messaged you, or `sent` = the last player you messaged. Overridable per-player via `/settings`. |

### Kits

```yaml
kits:
  default-cooldown-seconds: 3600
```

Default cooldown applied to newly created kits. Per-kit cooldown, one-time, first-join, and
permission are set **in-game** via `/editkit` and stored through the storage backend — no YAML
editing required.

### Player logging

```yaml
logging:
  log-logins: true
  log-commands: true
  log-creative-items: true
  log-gamemodes: true
```

Every toggle controls whether the corresponding event type is written to
`playerdata/<uuid>/log.txt` (plain text). When `log-creative-items` is on, the module filters
out survival-inventory rearrangements and only logs actual creative-tab acquisitions.

| Key | Event logged |
|---|---|
| `log-logins` | Login time, IP, world, and block coordinates (`[L]` prefix) |
| `log-commands` | Issued commands (`[C]` prefix) |
| `log-gamemodes` | Gamemode transitions: `old -> new` (`[G]` prefix) |
| `log-creative-items` | Items taken from creative tabs, with count, slot, and NBT summary (`[T]` prefix) |

### Rules

```yaml
rules:
  - "<gold>Server Rules</gold>"
  - "<white>1. Be respectful.</white>"
  # ...
```

MiniMessage-formatted lines shown by `/rules` (as a Dialog notice, or chat when the `player`
module's UI mode isn't `dialog`).

---

## 2. `messages.yml`

All text is [MiniMessage](https://docs.advntr.dev/minimessage/format.html)-formatted.
Placeholders use `<tag>` syntax (e.g. `<time>`, `<player>`).

```yaml
prefix: ""
no-permission: "<red>You don't have permission to do that.</red>"
players-only: "<red>Only players can use this command.</red>"
player-not-found: "<red>Player not found.</red>"
on-cooldown: "<red>Please wait <white><time></white> before doing that again.</red>"
```

`prefix` is prepended to standard messages. It **defaults to empty** (no prefix); set it to a
MiniMessage string (e.g. `"<gray>[<aqua>Azox</aqua>]</gray> "`) if you want one. Individual
modules also emit inline MiniMessage feedback (e.g. "Set gamemode to …").

---

## 3. Permissions

Convention: `azox.<module>.<action>`. Admin nodes default to op-only. Grant with your
permissions plugin (LuckPerms, etc.).

### Warps
| Node | Grants |
|---|---|
| `azox.warp.use` | `/warp`, `/warps` |
| `azox.warp.set` | `/setwarp`, `/renamewarp` |
| `azox.warp.del` | `/delwarp` |

### Homes
| Node | Grants |
|---|---|
| `azox.home.use` | `/sethome`, `/home`, `/homes`, `/delhome`, `/renamehome`, `/edithome` |
| `azox.home.public` | Mark a home public (`/edithome`) and use `/phome` |
| `azox.home.others` | Access other players' homes |
| `azox.homes.<n>` | **Home-count tier** — highest `<n>` held wins (e.g. `azox.homes.5` = 5 homes) |
| `azox.homes.unlimited` | Bypass the home limit entirely |

### Teleport
| Node | Grants |
|---|---|
| `azox.tp.rtp` | `/rtp` and its aliases |
| `azox.tp.ask` | `/tpa`, `/tpahere`, `/tpcancel` |
| `azox.tp.accept` | `/tpaccept`, `/tpdeny`, `/tpacceptall` |
| `azox.tp.instant` | Bypass teleport warmup (applies to all teleports) |
| `azox.tp.tp` | `/tp` — teleport to a player or coordinates |
| `azox.tp.setspawn` | `/setspawn` |
| `azox.tp.spawn` | `/spawn` |

### Workstations
| Node | Grants |
|---|---|
| `azox.workstation.<name>` | The matching command. `<name>` is the base command: `craft`, `anvil`, `grindstone`, `stonecutter`, `cartography`, `loom`, `smithing`, `enderchest`, `trash`. |

### Admin
| Node | Grants |
|---|---|
| `azox.admin.vanish` | `/vanish` |
| `azox.admin.ban` | `/ban`, `/tempban`, `/unban` |
| `azox.admin.kick` | `/kick` |
| `azox.admin.smite` | `/lightning` |
| `azox.admin.burn` | `/burn`, `/extinguish` |
| `azox.admin.heal` | `/heal` |
| `azox.admin.feed` | `/feed` |
| `azox.admin.speed` | `/speed`, `/flyspeed` |
| `azox.admin.sethealth` | `/sethealth` |
| `azox.admin.clear` | Clear another player's inventory (`/clear <player>`) |
| `azox.admin.enchant` | `/enchant` (apply any enchantment, no restrictions) |
| `azox.admin.enchantclear` | `/enchantclear` (remove all enchantments) |

### Player
| Node | Grants |
|---|---|
| `azox.player.nightvision` | `/nv` |
| `azox.player.stats` | `/statistics` |
| `azox.player.tps` | `/tps` |
| `azox.player.compass` | `/compass` |
| `azox.player.rules` | `/rules` |
| `azox.player.fly` | `/fly` on yourself |
| `azox.player.fly.others` | Toggle another player's flight |
| `azox.player.clear` | `/clear` your own inventory |

### Kits
| Node | Grants |
|---|---|
| `azox.kit.use` | `/kit`, `/kits` |
| `azox.kit.admin` | `/createkit`, `/editkit`, `/delkit` |
| `azox.kit.<name>` | Access to a specific kit (the per-kit permission `/editkit` defaults to) |

### Game
| Node | Grants |
|---|---|
| `azox.game.gamemode` | `/gamemode` on yourself |
| `azox.game.gamemode.others` | Change another player's gamemode |
| `azox.game.weather` | `/sun`, `/rain`, `/storm` |
| `azox.game.time` | `/time` and the time presets |

### Direct messages
| Node | Grants |
|---|---|
| `azox.dm.use` | `/msg`, `/tell`, `/w`, `/r` |

### Settings
| Node | Grants |
|---|---|
| `azox.settings.use` | `/settings` (per-player toggles) |

---

## 4. Data files

Under `plugins/AzoxUtils/`:

| Path (YAML backend) | Contents |
|---|---|
| `config.yml` | This configuration. |
| `messages.yml` | Message strings. |
| `data/warps.yml` | Warp locations. |
| `data/homes.yml` | Player homes (per-UUID, incl. public flag). |
| `data/kits.yml` | Kit definitions (items, cooldown, one-time, first-join, permission). |
| `data/redeemed.yml` | One-time / first-join redemption tracking (per-UUID). |
| `data/playersettings.yml` | Persistent toggles (nightvision, vanish state). |
| `data/spawn.yml` | Global spawn location (set via `/setspawn`, used by `/spawn`). |
| `data/punishments.yml` | Ban / tempban log (per-UUID entries incl. expiry and reason). |
| `playerdata/<uuid>/log.txt` | Per-player plain-text log: logins, commands, gamemode changes, creative item takes. Created on first logged event for that player. |

With `storage: sqlite`, all of the above `data/*.yml` namespaces live in `data.db` instead, one
table per namespace. The `playerdata/` directory is **always written as plain-text files**
regardless of the storage backend.
