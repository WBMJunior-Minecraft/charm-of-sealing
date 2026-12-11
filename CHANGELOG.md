# Changelog

## 3.0.0

Ported to Minecraft 26.x, with Fabric and NeoForge builds from one codebase (26.1.x, 26.2, 26.3 and 26.4).

### Changed
- The charm now works on Fabric too, with no accessory mod needed. Keep it anywhere in your inventory or in your off hand.
- On NeoForge, Curios is still optional. With Curios installed, players get a charm slot and the charm works from it. There is no Curios build for 26.4 yet, so on 26.4 the charm works from the inventory and off hand.
- The charm is in the Tools & Utilities creative tab.
- Stats renamed by Minecraft 26.x (like `generic.movement_speed`, now `movement_speed`) are carried over on existing charms.

### Kept from 2.0.3
- The charm, its recipe, per-stat ceilings, floors and percentage limits, the five composite seals (Swimming, Flight, Reach, Mining, Melee), presets stored on the charm, the on and off switch, and the settings screen with search, sorting and keyboard shortcuts.
- Limits saved on players by versions before 2.0 are moved onto the player's charm the next time they join, as 2.0.3 did.

### Notes
- On Fabric there is no creative flight attribute, so the Flight seal has nothing to cap unless another mod adds a flight attribute.
- Apothic Attributes stays optional on NeoForge. It has a build for 26.1.x so far; on other versions the presets simply skip its stats.
