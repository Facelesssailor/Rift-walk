# Rift Walk

An addon for [Iron's Spells 'n Spellbooks](https://www.curseforge.com/minecraft/mc-mods/irons-spells-n-spellbooks) on Minecraft 1.21.1 with NeoForge. Two Ender spells rift you to any coordinates in any dimension you've visited, and a set of big rift machines does the heavy lifting: gates for players and Create trains, a tower that tears the sky open, a loom that stops time, a parcel launcher, a ward, and control rooms to run them all.

See [docs/CURSEFORGE.md](docs/CURSEFORGE.md) for the player-facing description, [docs/CURSEFORGE-full.md](docs/CURSEFORGE-full.md) for the long version, and the `docs/CHANGELOG-*.md` files for what changed in each build.

## Reporting bugs

Open an [issue](https://github.com/Facelesssailor/Rift-walk/issues) with your Rift Walk version, your mod list and your `latest.log` (a crash report too, if there is one).

## Building

`build.py` builds the jar with only a Java 21 JDK and Python 3: no Gradle or Maven.

```
python3 build.py --libraries <Minecraft libraries folder> --mods <folder with the mod jars>
```

- `--libraries` is a NeoForge 21.1 install's `libraries` folder (a CurseForge or Prism instance has one).
- `--mods` holds the jars Rift Walk compiles against: Iron's Spells 'n Spellbooks and its dependencies, Create, Create Controlling, Create: Control Extras, Create: Lights and Controls, Patchouli, Cold Sweat and the rest listed in `classpath-mods.txt`. The build picks up a newer jar by name.
- Create's nested libraries (Flywheel, Ponder, Registrate) also go in `libs/`. They aren't in this repository; take them from the Create jar you build against.
- The jar lands in `build/`. The version is `version` in `src/main/resources/META-INF/neoforge.mods.toml`.

## Layout

| Folder | What's in it |
|---|---|
| `src/main` | The Java source, assets, data and lang files |
| `tools` | Python helpers: the start-up test (`startup_test.py`, run on a headless server with `srvtest.py`), the bug screen, the console layout check, asset painters and model tools |
| `factory` | Schematics used by `/riftwalk upgrade` |
| `reference/mixin-originals` | Hand-written source of the two Create link-fix mixins |
| `libs/riftwalk-compat-prebuilt.jar` | The claims integrations (FTB Chunks, FTB Teams, Open Parties and Claims), precompiled, for builds without those mods installed |
| `docs` | Player-facing page text, changelogs, machine and effects references |

## Credits

Iron's Spells 'n Spellbooks is made by Iron431; this addon includes none of its code or assets. Made by Pete Caputo (FacelessSailor) with help from AI (Claude by Anthropic). Released under the MIT licence (see `LICENSE`).
