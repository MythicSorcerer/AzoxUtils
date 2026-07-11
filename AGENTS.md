# CLAUDE.md — AzoxUtils

All-in-one essentials-style utility plugin (warps, homes, teleport, workstations, admin, player
tools, kits, game/world controls, attributes & potions, player logging) with a modern Paper Dialog UI.

## Target platform
- **Minecraft 26.2** — the latest release, using Mojang's new version-numbering scheme (this is *not*
  "1.21.9"; that older-style number is obsolete for this project). Build against Paper 26.2.
- **Java 21.**
- The `pom.xml` `paper.version` and the in-repo reference sources are `26.1.2.local-SNAPSHOT` (a
  locally-installed Paper API used so the build resolves offline). Leave that coordinate as-is unless a
  matching 26.2 artifact is installed locally — bumping it without the jar breaks the offline build.
  `paper-plugin.yml` `api-version: '1.21'` remains valid.

## Build
```bash
mvn -o clean package      # offline; produces target/AzoxUtils.jar (SQLite driver shaded/relocated)
```

## Architecture
- Package root `com.azox.utils`. Each feature category is a self-contained **module** under
  `module/<id>` implementing `core.AzoxModule` (`id()`, `onEnable(Services)`, `registerCommands(Commands,
  Services)`, optional `onDisable()`).
- Modules are wired in a fixed list in `AzoxPlugin.onEnable`; commands register at runtime via the Paper
  `COMMANDS` lifecycle event (Brigadier `BasicCommand`), so there is no `commands:` block in
  `paper-plugin.yml`.
- **Anti-collision:** a module only edits files under its own `module/<id>` package. Shared surfaces
  (`core/perms/Perms.java`, `resources/config.yml`, `resources/messages.yml`, `AzoxPlugin.java`,
  `core/*`) are edited deliberately and one owner at a time.
- The attributes module (`module/attributes`) uses Paper's Dialog API directly (not just via
  `UiService`) for entity-target editing with `DialogInput.numberRange` sliders.
- Shared services are accessed through the `Services` holder: `config()`, `storage()`, `messages()`,
  `ui()`, `cooldowns()`, `teleport()`, `locations()`, `playerSettings()`.
- The logging module (`module/logging`) is an event-driven logger with no commands. It writes
  plain-text logs to `playerdata/<uuid>/log.txt` for logins, commands, gamemode changes, and
  creative item acquisitions. All event types are config-togglable. Logged events are filtered to
  skip survival inventory rearrangement (tab acquisitions only).

## Conventions
- **UI** goes through `core.ui.UiService` (`openMenu` / `confirm` / `notice` / `promptText`), rendering
  `dialog` | `chest` | `chat` per the module's `ui.<id>` config. Simple state-change feedback is plain
  chat via `Messages`.
- **Messages** are MiniMessage. Use `msg.sendRaw` / `msg.error` and `Messages.ph(key, value)` for
  placeholders. The chat **prefix is configurable and defaults to empty** (`messages.yml` `prefix`).
- **Storage** via `Storage.namespace(<name>)` → `DataStore`; entities keyed by id (UUID string, etc.),
  data is a `ConfigurationSection` so `Location`/`ItemStack` persist natively on YAML and SQLite.
- **Persistent per-player toggles** go in `core.playerdata.PlayerSettings` (namespace `playersettings`).
- **Durations** parse/format via `core.time.DurationParser` (`"1d2h30m"`).
