<img src="mountloader.png" width="96" alt="Cannon Mount Autoloader">

# Cannon Mount Autoloader

**By McUtter11** · Minecraft Java 1.21.1 · NeoForge

Keep an assembled [Create Big Cannons](https://github.com/Cannoneers-of-Create/CreateBigCannons) cannon supplied while it rotates. The loader attaches to the mount, shows the cannon in profile, and repeats one shot layout using ammunition from its 27-slot inventory.

[Download version 1.0](https://github.com/mcutter11/mountloader_create/releases/download/1.0/mountloader-1.0-mc1.21.1.jar) · [Release notes](https://github.com/mcutter11/mountloader_create/releases/tag/1.0)

## Installation

Use Minecraft Java 1.21.1 with Java 21, NeoForge 21.1.228 or newer in the 21.1 series, Create 6.0.10, Create Big Cannons 5.11.7 and their required dependencies, including Ritchie's Projectile Library 2.1.2. Put the release JAR in the instance's `mods` folder. For multiplayer, install the same version on the server and every client.

## Set up your first shot

1. Assemble a big cannon on a Cannon Mount or Fixed Cannon Mount. Sneak and place the loader against the mount.
2. Right-click the loader with an empty hand. The preview runs from breech to muzzle. Each usable position lines up with a **Shot** slot. Use the arrows for cannons longer than nine positions.
3. Pick up a stack and click a Shot slot to copy its settings. Start at the first position and leave no gaps. For example, place two powder charge samples followed by one shell. Right-click to clear a sample, or use **x** to clear the whole layout.
4. Put matching ammunition in **Stock**. Samples are filters, so the loader only consumes items from Stock. Match the shell, fuse, cartridge power and other item settings. Hoppers can refill Stock.
5. Choose a mode, close the breech and close the menu. Use the cannon's normal firing controls. The loader pauses while a player edits the inventory.

| Mode | When it loads |
| --- | --- |
| OFF | Never. This is the default. |
| ON | Whenever the cannon is ready, regardless of redstone power. |
| REDSTONE | While powered from any side. A held signal permits repeated loads. Pulses during cooldown are ignored. |

## Cooldown

The server controls the delay after a successful load. In `config/mountloader-server.toml`, set a whole number from 1 to 600 seconds. The default is five seconds at 20 ticks per second.

```toml
cooldownSeconds = 5
```

## Crafting

| Left | Center | Right |
| --- | --- | --- |
| Iron ingot | Brass ingot | Iron ingot |
| Hopper | Dispenser | Piston |
| Iron ingot | Brass ingot | Iron ingot |

Find the loader in the Redstone Blocks creative tab or use `/give @s mountloader:autoloader`.

## Compatibility

Supports sliding, screw and quickfiring breeches and fixed cannon ends. Spent big cartridge cases drop above the loader on the next successful load. Other obstructions stop loading. CBC's normal strength and firing rules still apply. Autocannons, drop mortars and multi-block projectiles are unsupported.

## Building from source

Use JDK 21 and Gradle 8.8. Create a local `libs/` directory and add the NeoForge Create and Create Big Cannons JARs listed above. Extract Create's nested dependency JARs from `META-INF/jarjar/` into the same directory. Run `gradle build` from the project root. Gradle writes the mod to `build/libs/`. The dependencies are excluded from this repository.
