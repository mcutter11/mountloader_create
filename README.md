<img src="mountloader.png" width="96" alt="Cannon Mount Autoloader">

# Create Cannon Autoloader

**By McUtter11**

Keeps an assembled cannon loaded automatically. The loader attaches to the mount and loads what you configure.

## Dependencies

Create 6.0.10, Create Big Cannons 5.11.7 and their required dependencies.

1. Assemble a big cannon on a Cannon Mount or Fixed Cannon Mount. Sneak and place the loader against the mount anywhere.
2. Right-click the loader with an empty hand. The preview runs from breech to muzzle. Each usable position lines up with a slot. Use the arrows for cannons longer than nine positions.
3. Pick up ammunition and click a slot to apply it. Start at the first position and leave no gaps like if you were actually loading it manually. For example, place two powder charge samples followed by one shell. Right-click to clear a sample, or use x to clear the whole layout.
4. Put matching ammunition in the Stock. Hoppers can refill Stock.
5. Choose a mode, close the breech and close the menu.

| Mode | When it loads |
| --- | --- |
| OFF | Never. This is the default. |
| ON | Whenever the cannon is ready, regardless of redstone power. |
| REDSTONE | While powered from any side. A held signal permits repeated loads. Pulses during cooldown are ignored. |

## Cooldown

The server controls the delay after a successful load. In `config/mountloader-server.toml`, set a whole number from 1 to 600 seconds. The default is five seconds at 20 ticks per second.

## Crafting

| Left | Center | Right |
| --- | --- | --- |
| Iron ingot | Brass ingot | Iron ingot |
| Hopper | Dispenser | Piston |
| Iron ingot | Brass ingot | Iron ingot |

Find the loader in the Redstone Blocks creative tab.

## Compatibility

Supports sliding, screw and quickfiring breeches and fixed cannon ends. Spent big cartridge cases drop above the loader on the next successful load. Other obstructions stop loading. CBC's normal strength and firing rules still apply. Autocannons, drop mortars and multi-block projectiles are unsupported.

## Building from source

Use JDK 21 and Gradle 8.8. Create a local `libs/` directory and add the NeoForge Create and Create Big Cannons JARs listed above. Extract Create's nested dependency JARs from `META-INF/jarjar/` into the same directory. Run `gradle build` from the project root. Gradle writes the mod to `build/libs/`. The dependencies are excluded from this repository.
