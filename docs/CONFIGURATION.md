# Shared Configuration

Configuration definitions live in the `common` module. `api/config/Config` is the loader-neutral schema; `config/UwuConfig` declares uwu's settings and defaults.

Each setting is a typed `Config.Entry<T>` grouped into a named section. Entries expose their qualified key, value type, default, translated description, current value, and validation through `set`/`setFrom`. Numeric fields can declare inclusive or exclusive boundaries using `.from(minimum, inclusive).to(maximum, inclusive)`. The interval is appended to the translated description, such as `Wire Probe range [1, 128]`. Sections and entry maps are read-only ordered snapshots, so loader adapters can iterate them without depending on the internal maps.

Current definitions:

| Key | Type | Default | Validation |
|---|---|---:|---|
| `common.enable-item-wire` | Boolean | `true` | Boolean |
| `common.enable-fluid-wire` | Boolean | `true` | Boolean |
| `common.enable-energy-wire` | Boolean | `true` | Boolean |
| `client.wire-probe-range` | Integer | `32` | `[1, 128]` blocks |

`UwuModCommon.config()` provides the shared instance. All three loader entry points invoke common initialization; their platform helpers provide the loader's config directory, and the common config writes `<config directory>/uwu.properties`. Properties are grouped by section, with a readable section heading and each setting's resolved description above its property. Unknown properties are retained under an `Other settings` heading. The common config watches this file and reloads valid external edits; invalid edits are logged and leave the last valid values active. Forge and NeoForge config-reloading events also trigger a shared reload, while the file watcher covers the common properties file on every loader. Shared code reads settings from typed entries, for example `config().wireProbeRange.get()`. Loader integrations can inspect the same schema and update entries through `setFrom` without redefining setting names or defaults.

The common module owns the portable Java properties format and setting definitions. Loader-specific GUI, reload events, and config sync remain loader concerns.
