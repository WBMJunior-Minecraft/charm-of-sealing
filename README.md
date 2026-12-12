# Charm of Sealing

A configurable charm that seals your own attributes at limits you choose. Right-click the charm to open it, pick a stat, set a ceiling (or a floor), and activate. Seals live on the charm itself, so you can keep several presets and hand one to a friend. Composite seals cover whole capabilities (Swimming, Flight, Reach, Mining, Melee), including effects and abilities that a single attribute cap can't reach.

Works on Fabric and NeoForge. On NeoForge it also works from a Curios charm slot, and with Apothic Attributes, when they're installed.

## About this source

Version 3.0.0 is a port of 2.0.3 (NeoForge 1.21.1) to Minecraft 26.x, built for Fabric and NeoForge from one codebase. The shared code lives in `common`, and each loader adds only its own registration, saved player data, networking and events in `fabric` and `neoforge`. A few small classes differ between 26.1 to 26.3 and 26.4, where the game changed how screens draw and register; they sit in `src/compat`.

The first commit in this repository is 2.0.3 as recovered by decompiling the released jar, kept for history.

Every build starts a test server on both loaders that runs an in-game self-test: it caps attributes with a charm, turns the charm on and off, checks composite seals, saves and loads the charm data, moves 2.0.3 player data onto the charm, and checks the Curios charm slot where Curios exists. The build fails if any check fails.

## Supported versions

Minecraft 26.1.x, 26.2, 26.3 and 26.4, each on Fabric (with Fabric API) and NeoForge. Curios is optional on NeoForge for 26.1.x to 26.3; there is no Curios build for 26.4 yet, so there the charm works from your inventory and off hand. Apothic Attributes is optional on NeoForge; its attributes show up when it's installed (it has a build for 26.1.x so far).

## Building

Java 25 is required. Pick the Minecraft version with `-Pmc`:

```
./gradlew build -Pmc=26.3
```

Jars land in `fabric/build/libs` and `neoforge/build/libs`. The per-version dependency numbers live in `versions/<mc>.properties`. To run the self-test yourself, set `CHARM_SELFTEST=1` and run `./gradlew :fabric:runServer -Pmc=26.3` (or `:neoforge:runServer`).

The build setup is based on [jaredlll08/MultiLoader-Template](https://github.com/jaredlll08/MultiLoader-Template) (CC0).

## License

LGPL-3.0-only. See [LICENSE](LICENSE) for the LGPL-3.0 terms and [COPYING](COPYING) for the GPL-3.0 text they build on. You can use the mod in any modpack or server, and if you change its code and share the result, those changes stay under the same license.

---

Nothing in this world is permanent, but truths like math clearly are. I hope you see the order of our universe and realize its creator is intentional. He desires a relationship with you. Jesus loves you, died for you, and lives again that you can live again free from the chains of evil. He has transformed my life, I pray He transforms yours. God bless!
