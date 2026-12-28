# Changelog

## 3.0.3

### Fixed
- When the server's settings are reloaded while the charm's screen is open, the screen follows along: it stops offering stats that can't be sealed any more, and after Save it shows the seals that are really on the charm. Before, it listed a refused seal as saved.
- Updating from version 1.0.0 with several charms in your inventory puts your old limits on the charm that was on. Before, they went onto the first charm, so your seals could stop working.

## 3.0.2

### Fixed
- The mod starts on current NeoForge for Minecraft 26.4 and 26.4.1 again. NeoForge renamed something it used, so the game stopped at an error screen. It needs NeoForge 26.4.0.16-beta or newer.
- On Minecraft 26.3 you can click a stat to add it and click a seal to change it. Before, clicks on both lists did nothing.
- On Minecraft 26.3 and 26.4 the charm screen works from the keyboard again: Escape, Enter, the arrow keys, Page Up and Down, Home, End, Delete, Ctrl+F and Ctrl+S.
- A steady seal no longer sends the stat to every nearby player over and over. Those updates also overwrote what your own game had just done, like starting to sprint.
- A stat pushed past the game's own maximum by gear or other mods is capped at the limit you set. Before, 40 points of armor sealed at 25 came out at 27.8, and 150% knockback resistance sealed at 90% wasn't capped at all.
- The screen shows your real attack damage (and the few other stats Minecraft keeps to the server). Before, it showed your bare-hand damage, and a new seal started from that.
- A floor on a stat that is zero gives the floor you set, also when something else multiplies the stat.
- A floor above the ceiling, on one charm or across two, no longer lifts a stat past the ceiling.
- A charm edited by hand or made by a command can no longer raise a stat with a negative percentage, or stop its owner from joining by holding more than 512 seals.
- The search box in "Add a seal" is empty each time you open it. Before, it kept your last search, so typing a new one found nothing.
- `/charmofsealing reload` and starting the game no longer delete a mistyped setting from the config file. It's named and left there for you to fix, and the rest of the file still counts. Before, one wrong kind of value, like `"unsealableStats": "minecraft:luck"`, threw out every setting.
- `unsealableStats` in a config from Minecraft 1.21.1 still works when it names stats the old way, like `minecraft:generic.max_health`.

## 3.0.1

### Fixed
- Turning the charm on or off, and saving seals, now shows right away in the charm screen. Before, the screen kept showing the old state until you closed and reopened it, so the on/off button seemed to do nothing.
- A seal on max health lowers your health to the new max right away.
- A preset only counts as on once every one of its stats is sealed. Before, sealing one stat that belongs to a preset, like movement speed, lit up the whole preset (Swimming), listed it as sealed in the tooltip and blocked its effects (Dolphin's Grace and Conduit Power). Clicking a half-set preset now fills in only the missing stats and keeps the seals you already set.

### Changed
- The on/off button now says what it does, "Turn on" or "Turn off", and the charm's state ("On" or "Off") is shown beside it.
- Turning the charm on saves any changes you haven't saved yet, so the seals you just set start working.
- Every charm you carry that's switched on now counts. Before, only the first one did. When two charms seal the same stat, the lower limit wins.

## 3.0.0

Ported to Minecraft 26.x, with Fabric and NeoForge builds from one codebase (26.1.x, 26.2, 26.3 and 26.4), with a simpler charm screen, a tooltip that lists the seals, and a config file.

### New
- A friendlier charm screen. Presets and the on/off switch are up front, the list shows only the seals on this charm, and **+ Add a seal** opens a stat picker with search and groups (Movement, Combat, Health, Mining, Abilities, Magic, Other). Stats show their names instead of ids, with a short line on what each one does.
- Editing a seal reads "Never higher than" (an exact value or a percentage of normal), shows your current value and says what the seal does to you right now. Saving, undoing and adding seals show a short message, and seals that are holding you back are highlighted.
- The screen fits small windows and GUI scales, and works from the keyboard: arrow keys and Enter in the lists, Ctrl+F to add a seal, Ctrl+S to save, Delete to remove a seal, Esc to step back.
- The charm's tooltip says whether it's on and lists its seals in plain words, like "Movement Speed: at most 0.1" or "Swimming: sealed". Hold Shift for the full list when it's long.
- Config file `config/charmofsealing.json`: where the charm works (`anywhere` or only the `charm_slot`), whether players may set floors, stats that can't be sealed, and a client option to show stat ids in the screen. The server enforces its settings. `/charmofsealing reload` (permission level 3) rereads it.

### Changed
- The charm now works on Fabric too, with no accessory mod needed. Keep it anywhere in your inventory or in your off hand.
- On NeoForge, Curios is still optional. With Curios installed, players get a charm slot and the charm works from it. There is no Curios build for 26.4 yet, so on 26.4 the charm works from the inventory and off hand.
- The charm is in the Tools & Utilities creative tab.
- Stats renamed by Minecraft 26.x (like `generic.movement_speed`, now `movement_speed`) are carried over on existing charms.

### Kept from 2.0.3
- The charm, its recipe, per-stat ceilings and percentage limits, the five composite seals (Swimming, Flight, Reach, Mining, Melee), seals stored on the charm, and the on and off switch.
- Floors ("never lower than") saved by older versions keep working. Setting new floors is off unless the server turns on `allowFloors`.
- Limits saved on players by versions before 2.0 are moved onto the player's charm the next time they join, as 2.0.3 did.

### Removed
- The screen's sort button and combining several stat groups with Ctrl or Shift. The picker groups stats instead, and search still accepts `@mod` and `!` (only sealed stats).

### Notes
- On Fabric there is no creative flight attribute, so the Flight seal has nothing to cap unless another mod adds a flight attribute.
- Apothic Attributes stays optional on NeoForge. It has a build for 26.1.x so far; on other versions the presets simply skip its stats.
