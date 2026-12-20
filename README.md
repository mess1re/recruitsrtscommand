<p align="center">
  <img src="src/main/resources/logo.png" width="160" alt="Recruits RTS Command icon">
</p>

# Recruits RTS Command

Recruits RTS Command adds group selection and map orders to the tactical map in [Villager Recruits](https://modrinth.com/mod/villager-recruits).

## Features

- Select individual recruits, whole squads or saved control groups.
- Issue move, queued move, halt, facing and attack orders from the map.
- Set formations, spacing, combat behaviour, shield state and fire zones.
- Display squad positions, routes, health and compatible map objects.
- Show oriented tactical unit symbols when zoomed out: crossed lines for infantry,
  a bow for ranged troops, a diagonal for cavalry and a cross for mixed units.
  Own troops are green, allies blue, neutral troops ochre and enemies red. Unit
  dots use the same relation colors. Individual picking temporarily restores dots.

## Installation

- Minecraft 1.20.1 with Forge 47.4.10+ and [Architectury API](https://modrinth.com/mod/architectury-api) 9.2.14+
- Minecraft 1.21.1 with NeoForge 21.1 and [Architectury API](https://modrinth.com/mod/architectury-api) 13.0.11+

Both builds require [Villager Recruits](https://modrinth.com/mod/villager-recruits) 1.15.2 or newer.
Install RTS Command on both sides to issue orders. On servers without RTS Command, you can still open the Recruits map.

## Compatibility

With Small Ships, select a ship piloted by your captain to set a course, queue waypoints or stop.

On Forge 1.20.1, [Immersive Aircrafts x Recruits Compat](https://www.curseforge.com/minecraft/mc-mods/immersive-aircrafts-x-recruits-compat)
lets selected pilots fly a five-minute mission over a fire zone. Pilots use the largest circle that fits
inside the zone. Press K to call them off.

For faction claims on the world map and minimap, use [Xaero’s Maps Recruits](https://www.curseforge.com/minecraft/mc-mods/xaero-maps-recruits).

[Siegeworks](https://github.com/mess1re/siegeworks) 0.1.0-beta.12 adds map orders for siege crews and firearm volleys on both loaders.

See the [wiki](https://github.com/mess1re/recruitsrtscommand/wiki) for controls, orders and server configuration.

## Orders

Right-click to start a route. Shift-right-click to append each waypoint, up to 128 per route. A group
advances once 80% of its troops arrive. The default arrival radius is 5 blocks.
After 45 seconds without progress the group stops and its route stays red for 20 seconds.
Pursuit ends when the target leaves scouting range.

The server accepts one map update per player every five ticks. Fire zones have a maximum radius of 48 blocks.

## Building

Use JDK 21. Run `./gradlew build` for both loaders or `./gradlew :1.21.1:build` for NeoForge alone.
The JARs are in `versions/<minecraft-version>/build/libs/`.

Launch a development client with `./gradlew :1.20.1:runClient` or `./gradlew :1.21.1:runClient`.

## API

Use `RecruitsRTSCommandApi.registerOrderListener` to extend area fire. Return
`AreaFire.RECRUIT` from `areaFireFor` for weapons that use the recruit’s strategic fire AI.
Return `AreaFire.CUSTOM` if your listener executes the order itself, as it does for pilots.

Run `./gradlew publishToMavenLocal` to test against a local build. The Maven coordinates are
`com.github.mess1re.recruitsrtscommand:1.20.1-forge:<version>` and
`com.github.mess1re.recruitsrtscommand:1.21.1-neoforge:<version>`.

## License

Recruits RTS Command is licensed under [LGPL-3.0-only](LICENSE).
