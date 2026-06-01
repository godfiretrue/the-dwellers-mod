# The Dwellers

Minecraft Forge 1.20.1 mod that adds three hostile dweller encounters, counterplay items, advancements, custom sounds, and GeckoLib animated entity models.

## Features

- Francisco Dweller, including a Worldroot Colossus boss phase.
- Kauan Dweller stalker encounter.
- Enzo Dweller ambush encounter.
- Counterplay items such as Salt Ward, Echo Bell, Root Charm, Cave Flare, Veil Lantern, Root Totem, and Claw Talisman.
- English and Brazilian Portuguese localization files.
- Forge data assets for recipes, loot tables, advancements, tags, sounds, models, textures, and animations.

## Requirements

- Java 17
- Minecraft Forge 1.20.1, version 47.x
- GeckoLib Forge 1.20.1, version 4.4 or newer
- Gradle wrapper included in this repository

## Build

On Windows:

```powershell
.\gradlew.bat build
```

The built mod jar is written to `build/libs/`.

## Development

Useful Gradle tasks:

```powershell
.\gradlew.bat runClient
.\gradlew.bat runServer
.\gradlew.bat runData
```

The Forge mod id is `the_dwellers`, the archive base name is `the_dwellers`, and the current project version is `2.0.0`.
