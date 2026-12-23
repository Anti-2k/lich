<div align="center">

<picture>
  <source media="(prefers-color-scheme: dark)" srcset="docs/modding/img/lich-white.svg">
  <img src="docs/modding/img/lich.svg" alt="Lich" width="160">
</picture>

# Lich

**Minecraft 1.7.10, 1.8.9 and 1.12.2 on Java 25, with your Forge mods.**

[Download](https://github.com/Anti-2k/lich/releases/latest) ·
[Install](#installing) ·
[Compatibility](#compatibility) ·
[Write a mod](https://anti-2k.github.io/lich/) ·
[Design](DOCS.md)

</div>

Lich is a client-side runtime and mod loader for legacy Minecraft. It starts the game on a modern JVM and patches the
game, Forge and mods as they load, so unmodified Java 8 Forge mods keep working: no rebuilt jars, no per-mod setup.
It also loads mods of its own format, written in Java 25 with deep hooks into the game.

With no Lich mods installed, the game plays as vanilla or Forge does on Java 8. Lich changes only what the game needs
to run on Java 25, and adds its name and logo, a Mods screen and more helpful crash reports.

<p align="center">
  <img src="docs/modding/img/mods-screen.png" alt="Lich's Mods screen, listing Lich mods and Forge mods" width="720">
</p>

## Features

- **Real Forge, unmodified.** Mods load in their own format through Forge itself, coremods and Mixins included.
- **Java 25.** Lich stands in for the JDK APIs these versions rely on and that are gone, and keeps old ASM and
  LaunchWrapper behaviour where mods depend on it.
- **LWJGL 3.** The game runs on LWJGL 3.3.6. Mods that call LWJGL 2's `Display`, `Keyboard`, `Mouse` or `GL11` keep working.
- **Quiet on servers.** Lich itself never touches movement, physics, the tick timer, attack timing or packets.
- **Safer logging.** Log4Shell lookups are filtered, and your access token stays out of the game log.
- **One Mods screen.** Lich and Forge mods in one list, with icons, search, links and config screens.
- **Crash reports that point somewhere.** They name the Lich or Forge mod a crash most likely comes from, and why.

## Installing

Lich installs into [Prism Launcher](https://prismlauncher.org/). Other launchers aren't supported yet.

1. Install Java 25, for example [Temurin](https://adoptium.net/).
2. Download `lich-installer-<version>.jar` from the [latest release](https://github.com/Anti-2k/lich/releases/latest).
3. Close Prism and open the installer (double-click it, or `java -jar lich-installer-<version>.jar`).
4. Pick **New instance**, with or without Forge, or **Existing instance** to add Lich to one you have. Press **Install**.
5. Start Prism and launch the instance. The first launch downloads Minecraft, Forge and Lich's libraries.

<details>
<summary>What the installer changes, and the command line</summary>

- It adds the recommended Forge build (see below) where Forge is missing. An instance's own build stays, unless it's from an
  older line; then the installer asks before switching it.
- It sets the instance to Java 25 and turns off Prism's Java compatibility check.
- It keeps the instance's original `mmc-pack.json` and `instance.cfg` as `*.before-lich`.
- It refuses instances with Fabric, Quilt or Prism's LWJGL 3 component.
- **Uninstall** in the window, or `--uninstall`, takes Lich out again.

```sh
java -jar lich-installer.jar --mc 1.7.10                 # new 1.7.10 Forge instance
java -jar lich-installer.jar --instance "My Pack" --yes  # add Lich to an instance, switching Forge if it's too old
java -jar lich-installer.jar --list                      # instances, and whether Lich can go into them
```

`--help` lists everything. More in [DOCS.md §4.6](DOCS.md#46-launcher-integration).

</details>

## Compatibility

| Minecraft | Forge (optional) | Played on |
|---|---|---|
| 1.7.10 | any 10.13.4 build (1614 recommended) | singleplayer, public servers, modpacks |
| 1.8.9 | any 11.15.1 build (2318 recommended) | singleplayer, public servers, modpacks |
| 1.12.2 | any 14.23.5 build (2859 recommended) | singleplayer, modpacks, a local server; public servers not yet |

Forge changed little between the builds of a line, so any of them should work. If the game crashes on one Lich isn't tested
with, the crash report and the log say which build to switch to.

| | Status |
|---|---|
| Java | 25 required (Temurin 25 tested); newer versions are untested |
| Windows x64 | ✅ tested |
| Linux, macOS | untested |

| Mod or loader | Status | Notes |
|---|---|---|
| Forge mods and coremods | ✅ | Tested with whole modpacks, below |
| Mods that ship Mixin 0.7.x, UniMixins, GTNH's mods | ✅ | Hodgepodge, Angelica and ArchaicFix included |
| Essential, OneConfig | ✅ | |
| OptiFine | ✅ | 1.7.10 E7 and 1.8.9 L5; not tested on 1.12.2 |
| LiteLoader 1.7.10 | ⚠️ | Litemods load; their class path order can differ from Java 8 |
| lwjgl3ify | ➖ | Not needed: Lich brings LWJGL 3 itself |
| Cleanroom | ➖ | An alternative to Lich for 1.12.2, not something that runs on it: use one or the other |
| Fabric, Legacy Fabric | ❌ | Not supported |

**Modpacks that work** (boot, world tour, save and reload; a server join too, except in the packs that can't play on a
vanilla server even on Forge):

- 1.7.10: GT New Horizons, FTB Infinity Evolved, FTB SkyFactory 2.5, Blightfall, Tekxit 2, The Lost Era, Resonant Rise 3
- 1.8.9: SkyBlock Enhanced, the 1.8 PvP Pack, BedWars+, SolitaryCraft VanillaPlus
- 1.12.2: SevTech: Ages, MC Eternal, Divine Journey 2, The 1.12.2 Pack, Roguelike Adventures and Dungeons, Compact
  Claustrophobia

**Known not to work**, both on 1.12.2:

- **RLCraft 2.9.3**: its Recurrent Complex jar has malformed class references, which Java 8 let through and Java 25 rejects.
- **Enigmatica 2: Expert 1.93a**: it's made for Cleanroom, so play it there.

The full list, and what each pack turned up, is in [DOCS.md §7](DOCS.md#7-testing).

## Writing mods for Lich

A Lich mod is a jar with a `lich.mod.json`: entrypoints, events, Mixin 0.8 with MixinExtras, and access wideners. One jar
runs with and without Forge, and can cover all three Minecraft versions. Hooks are only woven into the game when a mod
asks for them.

Start with the **[mod developer guide](https://anti-2k.github.io/lich/)** ([source](docs/modding/README.md)). For now a mod
is built inside a checkout of this repository; publishing the API and the Gradle plugin is still to come.

## Building

You need JDK 25. JDK 8 is only for the plain Forge runs Lich is compared against. Gradle doesn't download either.

```sh
./gradlew build                      # every module, the unit tests and the installer
./gradlew :installer:installerJar    # only the installer, in tools/installer/build/installer/
./gradlew :devlaunch:runGame "-Plich.profile=lich-forge" "-Plich.mc=1.8.9" "-Plich.gameJavaHome=<JDK 25>"
```

`devlaunch` downloads the game, Forge and their libraries into `run/` and starts the game offline. Contributor notes are
in [AGENTS.md](AGENTS.md).

## How it works

```
launcher (Prism) ─ Java 25, mainClass = dev.lich.boot.Main
  └─ LichSystemClassLoader     runs the compat pass on the whole class path
      └─ Lich boot             JVM flag check, safe logging, profile (vanilla / Forge)
          └─ Lich LaunchWrapper (API-compatible with LaunchWrapper 1.12)
              transformers: compat pass → [obf → SRG] → Forge/FML + coremods → Mixin
                            → Lich mods → Java 25 game fixes + LWJGL 2 → 3 calls
```

[DOCS.md](DOCS.md) has the full design: every Java 25 breakage and its fix, the mod format, the tests and the
[roadmap](DOCS.md#8-roadmap). Next up are Linux and macOS testing, other launchers, and publishing the API.

## License

Lich is licensed under the [GNU LGPL v3.0](LICENSE), which builds on the [GNU GPL v3.0](COPYING). You can ship mods for
Lich under any license you like; changes to Lich itself stay under the LGPL. The ASM 5 classes in `compat/asm` are ASM's
own code, under [its BSD license](compat/asm/src/main/resources/META-INF/LICENSE-ASM.txt).

Lich isn't affiliated with Mojang, Microsoft or the Forge project. It doesn't ship Minecraft or Forge: the launcher
downloads them as usual, and Lich patches them in memory.
