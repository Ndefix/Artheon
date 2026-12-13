<p align="center">
  <img src="docs/logo.png" alt="Artheon logo" width="200">
</p>

<h1 align="center">Artheon</h1>

<p align="center">
  Powerful artifacts, a dedicated artifact slot and a handful of spectacular abilities for Minecraft 1.21.1.<br>
  Available for <b>Fabric</b> and <b>NeoForge</b>.
</p>

---

## About

Artheon adds a set of rare **artifacts**: relics that do not work from your hotbar, but from a
dedicated **artifact slot** in your inventory. Equip one, press a single key, and unleash its power.

- A new artifact slot in the player inventory, shown next to the hotbar on the HUD.
- Five unique artifacts, each with its own visuals, sounds and cooldown.
- Artifacts are found in structure chests and crafted from a **Relic Core**.
- Artifacts stay in the slot when you have keep inventory enabled, and drop on death otherwise.

## Controls

Put an artifact into the artifact slot and press **G** (default; rebind it under
*Controls > Artheon > Use artifact*). Shift-click moves items to and from the slot.

## Loot

Relic Cores and artifacts can be found in structure chests (mineshafts, dungeons, temples,
shipwrecks, buried treasure, pillager outposts, ruined portals, strongholds). Richer structures
(Ancient City, Bastion treasure, End City, Woodland Mansion, Trial Chambers rewards) have a
much better chance.

## Installation

| Loader | Requirements |
|---|---|
| Fabric | Minecraft 1.21.1, Fabric Loader 0.16.9+, [Fabric API](https://modrinth.com/mod/fabric-api) |
| NeoForge | Minecraft 1.21.1, NeoForge 21.1.80+ |

1. Download the file for your loader from the [Releases](../../releases) page (or Modrinth / CurseForge).
2. Put it into your `mods` folder.
3. Install the mod **on both the client and the server** when playing multiplayer.

## Compatibility

- Java 21.
- Server-safe: artifact logic runs on the server, clients only render effects.
- Datapack friendly: items allowed in the artifact slot and entities immune to each
  artifact are controlled by tags (`artheon:artifacts`, `artheon:singularity_immune`,
  `artheon:blade_seal_immune`, `artheon:aegis_immune`, `artheon:stormcaller_immune`).


Built jars appear in `fabric/build/libs` and `neoforge/build/libs`.

## License

See the [LICENSE](LICENSE) file.

## Author

Made by **Ndefix_**.