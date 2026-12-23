<!--
Modrinth page for Charm of Sealing. Paste everything below this comment into the project's Description.

Name: Charm of Sealing
Slug: charm-of-sealing
Summary: Craft a charm that holds your own stats back at limits you choose. A gentle way to even out strong gear, set up a challenge run or play on the same footing as your friends.
Categories: Equipment, Game Mechanics, Utility
Environment: Client and server, required on both
License: LGPL-3.0-only
Source: https://github.com/WBMJunior-Minecraft/charm-of-sealing
Issues: https://github.com/WBMJunior-Minecraft/charm-of-sealing/issues
-->

**I apologize to anyone who downloaded version 3.0.0, where the sealing toggle was broken. It has worked since 3.0.1, so please use the latest version.**

A charm that holds your own stats back at limits you choose. Craft it, right-click it, pick what to seal, and turn it on. The seals live on the charm itself, so you can keep several charms set up differently and hand one to a friend.

I made it for players who would like a harder or more even game: hold back gear that got too strong, set up a challenge run, or keep a group of friends on the same footing.

## At a glance

- **Minecraft:** 1.21.1, and 26.1 to 26.4.1
- **Loaders:** Fabric (with Fabric API) and NeoForge
- **Install on:** the server and every player's game
- **Optional:** Curios and Apothic Attributes, both on NeoForge

## What it does

- **Seals any stat the game or your mods give players:** movement, sneaking and swimming speed, jump strength, step height, gravity, size, reach, attack damage and speed, knockback, armor, health, absorption, mining speed, oxygen, fall damage, luck, and every stat other mods add. Each one gets a ceiling, or a percentage of its normal value so it follows your gear.
- **Blocks on/off abilities** from mods, like creative flight or elytra-style gliding.
- **Seals whole abilities at once** with presets, which also block the potion effects that would get around them:

| Preset | What it seals |
| --- | --- |
| Swimming | Swim efficiency, swim speed and movement speed. Blocks Dolphin's Grace and Conduit Power |
| Flight | Creative and elytra flight from mods that add them, and the flying ability itself |
| Reach | Block and creature reach |
| Mining | Break speed, underwater mining speed and mining bonuses. Blocks Haste |
| Melee | Attack damage, attack speed, crits and life steal. Blocks Strength |

- **Works together:** turn on several charms at once, and the strictest limit counts for each stat.
- **Gives everything back:** turn a charm off and your stats return right away, with the seals still saved for later.

## How to use it

To craft the charm, place a **nether star** in the middle of a crafting table, with a **netherite ingot** above, below, left and right of it. The corners stay empty. It's also in the Tools & Utilities creative tab.

1. Hold the charm and right-click to open it.
2. Click a preset like **Swimming** or **Mining**, or press **+ Add a seal** and pick a stat by group or by search.
3. Type a limit under **Never higher than**, as an exact value or a percentage of normal. The screen shows your current value and what the seal will do.
4. Press **Save**, then **Turn on**. The charm works from anywhere in your inventory, your off hand or a Curios slot.

Hover over the charm in your inventory to see whether it's on and what it seals, like "Movement Speed: at most 0.1" or "Swimming: sealed". Hold Shift for the full list.

## Settings

The game writes `config/charmofsealing.json` the first time it starts. The server's settings apply to everyone on it, and operators can run `/charmofsealing reload` to reread the file without a restart.

| Setting | Default | What it does |
| --- | --- | --- |
| `charmWorksFrom` | `"anywhere"` | Set it to `"charm_slot"` to make the charm work only from the Curios charm slot, or only from the off hand without Curios |
| `allowFloors` | `false` | Lets players also set **Never lower than** limits |
| `unsealableStats` | `[]` | Stats nobody may seal, like `"minecraft:max_health"` |
| `client.showStatIds` | `false` | Shows ids like `minecraft:movement_speed` next to stat names in the screen |

## Good to know

- On NeoForge, 26.4 needs version 26.4.0.16-beta or newer, and 1.21.1 needs 21.1.60 or newer.
- With Curios, players get a charm slot on 1.21.1 and on 26.1 to 26.3. Curios for 26.4 is still in beta and the charm hasn't been tested with it yet, so on 26.4 please keep the charm in your inventory or off hand.
- Apothic Attributes has builds for 1.21.1 and 26.1.2 so far. With it, its stats show up in the picker and the presets use them.
- On Fabric, the Flight preset only has something to seal when another mod adds a flight stat.
- Charms from version 2.0.3 keep their limits when you update.

## Thank you

Thank you for giving Charm of Sealing a try. If something isn't working or you have an idea, please feel free to tell me on [GitHub](https://github.com/WBMJunior-Minecraft/charm-of-sealing/issues).

Made by WBMJunior, with Claude as co-author. Licensed under LGPL-3.0: you're welcome to use it in any modpack or server, and to fork it, as long as changes to the mod itself stay open source under the same license.

---

Nothing in this world is permanent, but truths like math clearly are. I hope you see the order of our universe and realize its creator is intentional. He desires a relationship with you. Jesus loves you, died for you, and lives again that you can live again free from the chains of evil. He has transformed my life, I pray He transforms yours. God bless!
