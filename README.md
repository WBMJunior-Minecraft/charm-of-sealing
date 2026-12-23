# Charm of Sealing

A charm that holds your own stats back at limits you choose. Craft it, right-click it, pick what to seal, and turn it on. The seals live on the charm itself, so you can keep several charms set up differently and hand one to a friend.

I made it for players who would like a harder or more even game: hold back gear that got too strong, set up a challenge run, or keep a group of friends on the same footing.

## At a glance

- **Minecraft:** 26.1 to 26.4.1. 1.21.1 comes from the [`1.21.1` branch](https://github.com/WBMJunior-Minecraft/charm-of-sealing/tree/1.21.1)
- **Loaders:** Fabric (with Fabric API) and NeoForge
- **Install on:** the server and every player's game
- **Optional:** Curios and Apothic Attributes, both on NeoForge
- **Download:** [Modrinth](https://modrinth.com/mod/charm-of-sealing)

## What it does

- **Any number stat the game or a mod gives players**: movement, sneaking and swimming speed, jump strength, step height, gravity, size, reach, attack damage and speed, knockback, armor, health, absorption, mining speed, oxygen, fall damage, luck, and stats from other mods (Apothic Attributes, NeoForge and others). Each can get a ceiling, or a percentage of its normal value, so it follows your gear.
- **On/off abilities** such as creative flight or elytra-style gliding from mods. These can be blocked.
- **Five presets** that cover whole abilities, including potion effects a single stat can't reach:
  - **Swimming**: swim efficiency, swim speed and movement speed, and blocks Dolphin's Grace and Conduit Power.
  - **Flight**: creative and elytra flight from NeoForge, Apothic Attributes or Caelus, and turns off the flying ability itself.
  - **Reach**: block and creature reach.
  - **Mining**: break speed, underwater mining speed and mining bonuses, and blocks Haste.
  - **Melee**: attack damage and speed, crit chance and damage and life steal, and blocks Strength.
- **Several charms at once:** if more than one charm is on, all of their seals count, and for each stat the lowest limit wins.
- **Everything comes back:** turn a charm off and your stats return right away. The seals stay saved on it for later.

## How to use it

### Getting the charm

Craft it on a crafting table: a nether star in the middle, with a netherite ingot above, below, left and right of it (the corners stay empty). It's also in the Tools & Utilities creative tab.

### The charm's screen

Right-click the charm to open it. From top to bottom the screen shows:

- the charm's name, whether it's **On** or **Off**, and a **Turn on / Turn off** button (turning it on saves any unsaved changes first),
- one line saying what the charm is doing right now,
- **Presets**, which seal a whole ability in one click (click again to remove them),
- **Seals on this charm**, the list of what it seals, with **+ Add a seal** to pick another stat by group or by search,
- the selected seal: what the stat does, **Never higher than** (as an exact value or a percentage of normal), **Never lower than** if the server allows it, and a sentence saying what the seal does to you right now,
- **Save**, **Undo** and **Done**.

Hovering the charm in your inventory shows whether it's on and what it seals, like `Movement Speed: at most 0.1` or `Swimming: sealed`. Hold Shift to see the whole list when it's long.

## Settings

The first time the game starts it writes `config/charmofsealing.json` with every setting and its default:

```json
{
  "charmWorksFrom": "anywhere",
  "allowFloors": false,
  "unsealableStats": [],
  "client": {
    "showStatIds": false
  }
}
```

- `charmWorksFrom`: where a switched-on charm works. `"anywhere"` (the default) means anywhere in the inventory, the off hand or a Curios slot. `"charm_slot"` means only the Curios charm slot, or only the off hand when Curios isn't installed.
- `allowFloors`: whether players may also set **Never lower than** limits. Off by default. Floors already saved on a charm keep working until the seal is removed.
- `unsealableStats`: stat ids nobody may seal, like `["minecraft:max_health", "minecraft:scale"]`. A missing namespace means `minecraft:`. They're hidden from the charm's screen, dropped when a charm is saved, and existing seals on them stop applying.
- `client.showStatIds`: show ids like `minecraft:movement_speed` next to stat names in the charm's screen. This one only changes the screen on the machine that reads it.

The server enforces its settings and sends them to players, so the screen shows the same rules. Operators (permission level 3) can run `/charmofsealing reload` to reread the file without a restart. A setting it doesn't understand is named and its default is used, and the file is left as it is so you can fix it. If the file isn't valid JSON, the previous settings stay in use.

## Good to know

- On NeoForge, 26.4 needs 26.4.0.16-beta or newer.
- With Curios on NeoForge, players get a charm slot on 26.1 to 26.3. Curios for 26.4 is still in beta and hasn't been tested with the charm, so there please keep the charm in your inventory or off hand.
- Apothic Attributes is optional on NeoForge, and its stats show up when it's installed. It has a build for 26.1.2 so far.
- Charms from version 2.0.3 keep their limits when you update.

## Building

Java 25 is required. Pick the Minecraft version with `-Pmc`:

```
./gradlew build -Pmc=26.3
```

Jars land in `fabric/build/libs` and `neoforge/build/libs`. The per-version dependency numbers live in `versions/<mc>.properties`. To run the self-test yourself, set `CHARM_SELFTEST=1` and run `./gradlew :fabric:runServer -Pmc=26.3` (or `:neoforge:runServer`).

### About this source

Version 3.0.0 is a port of 2.0.3 (NeoForge 1.21.1) to Minecraft 26.x, built for Fabric and NeoForge from one codebase. The shared code lives in `common`, and each loader adds only its own registration, saved player data, networking and events in `fabric` and `neoforge`. A few small classes differ between 26.1 to 26.3 and 26.4, where the game changed how screens draw and register; they sit in `src/compat`.

The first commit in this repository is 2.0.3 as recovered by decompiling the released jar, kept for history.

Every build starts a test server on both loaders that runs an in-game self-test: it caps attributes with a charm, turns the charm on and off, checks composite seals, saves and loads the charm data, moves 2.0.3 player data onto the charm, checks the charm's tooltip and the config settings, and checks the Curios charm slot where Curios exists. The build fails if any check fails.

What changed in each version is in [CHANGELOG.md](CHANGELOG.md), and releasing is described in [RELEASING.md](RELEASING.md).

## Credits

Made by WBMJunior, with Claude as co-author.

The build setup is based on [jaredlll08/MultiLoader-Template](https://github.com/jaredlll08/MultiLoader-Template) (CC0).

## License

Copyright (C) 2026 Wesley Myers

Charm of Sealing is licensed under the GNU Lesser General Public License, version 3 only (LGPL-3.0-only). You're welcome to use it in any modpack or server, and to fork it, as long as changes to the mod itself stay open source under the same license. The terms are in [LICENSE.md](LICENSE.md), and the GPL-3.0 text they build on is in [COPYING](COPYING).

---

Nothing in this world is permanent, but truths like math clearly are. I hope you see the order of our universe and realize its creator is intentional. He desires a relationship with you. Jesus loves you, died for you, and lives again that you can live again free from the chains of evil. He has transformed my life, I pray He transforms yours. God bless!
