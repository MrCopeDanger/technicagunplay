# Technica

Shooter mods for Minecraft 1.21.1 on NeoForge. Download the jars from [Releases](https://github.com/MrCopeDanger/technicagunplay/releases). Two separate mods: install either one or both, on the client and the server.

| Mod | What it does |
|---|---|
| `technicamove` | Sprint in any direction, slides, slide jumps and chains, dives, corner peeking, tac sprint |
| `technicafps` | HUD goggles: a shooter HUD, and shooter controls while it is on |

They work without a gun mod. With Create: Gunsmithing (NTGL) installed, aiming, ammo and reloads are supported.

## technicafps

**Getting the HUD**

- **Goggles.** Worn in the Curios head slot, or the helmet slot when Curios isn't installed. Made with Create deployers:
  1. Precision Mechanism + 2 Brass Sheets = Nose Bridge
  2. Glass + Electron Tube = HUD Lens
  3. Nose Bridge + 2 HUD Lenses = HUD Goggles
- **Command.** `/hud` in your own singleplayer world, with or without cheats, or as an operator.
- **Everyone on a server.** `/hud everyone`, or `access = "EVERYONE"` in the server config. `/hud goggles` goes back.

Operators can use `/hud on PLAYER` and `/hud off PLAYER`. The `` ` `` key turns an available HUD on and off.

**Controls while the HUD is on.** Normal key bindings stop working. Screens and chat keep their normal keys, and your saved bindings are never changed.

| Action | Key | Action | Key |
|---|---|---|---|
| Move | W A S D | Weapon 1 to 5 | 1 to 5, or the wheel |
| Sprint, tac sprint | Left Shift | Other gun | X |
| Lethal grenade: hold to cook, let go to throw | G | Tactical grenade: hold, let go to throw | H |
| Crouch, slide | C | Interact | F |
| Dive, prone | Left Ctrl | Reload | R |
| Jump | Space | Fire mode | B |
| Shoot, aim | Left, right click | Melee, extra attack | V |
| Peek while aiming | Q, E | Alternate fire | Left Alt |
| Scoreboard | Tab | Ammo type, inspect, attachments | N, I, Z |

Change them in Options > Controls > Key Binds. Change the look in Mods > Technica FPS > Config.

**Melee** (V, or R3) hits with any gun while the HUD is on. Guns with a melee attack of their own, such as one with a bayonet, use that. Damage (10, half a player's health), reach and delay are `meleeDamage`, `meleeRange` and `meleeCooldown` in `config/technicafps-server.toml`.

**Akimbo:** click an empty revolver or flintlock onto another empty one of the same kind to make a pair in one slot. Right click the pair to take one out. With the HUD on, a pistol in the off hand also joins one in your hotbar. The second pistol comes out when you hold the pair and goes away when you switch, so you can aim your other guns. Right trigger or left click fires the right one, left trigger or right click the left one. One reload press loads both. To change the second one's attachments, take it out of the pair first. The off hand must be empty.

**Auto reload:** an empty gun reloads by itself while the HUD is on, if you have ammo for it. With two pistols the emptier one goes first. Turn it off with "Reload when empty" in Mods > Technica FPS > Config.

**Controllers** need [Controlify](https://modrinth.com/mod/controlify). While the HUD is on, the buttons follow a modern shooter's default layout. Your saved Controlify buttons are never changed.

| Xbox | PlayStation | Action |
|---|---|---|
| RT / LT | R2 / L2 | Shoot / aim |
| A | Cross | Jump, stand up |
| B | Circle | Crouch. While sprinting: tap to slide, hold to dive |
| X | Square | Tap to reload, hold to interact or take a gun |
| Y | Triangle | Other gun |
| RB / LB | R1 / L1 | Lethal / tactical grenade from the hotbar. Hold to cook, let go to throw. Another mod can make it throw at once |
| L3 | L3 | Sprint, again for tac sprint |
| R3 | R3 | Melee, with any gun |
| D-pad left / down | D-pad left / down | Fire mode / next item |
| View | Touchpad or Create | Scoreboard |
| Menu | Options | Pause |
| Hold L3 + R3 | Hold L3 + R3 | HUD on or off |

D-pad up and right do nothing yet. Paddles and other buttons the layout doesn't use keep what you put on them in Controlify. To keep your own buttons, turn off "Shooter layout on controllers" in Mods > Technica FPS > Config.

## technicamove

| Move | How |
|---|---|
| Sprint any direction | Sprint + a direction |
| Tac sprint | Press sprint again while sprinting |
| Slide | Crouch while sprinting |
| Slide jump | Jump during a slide |
| Slide chain | Slide, jump, aim in the air, slide on landing |
| Dive | Dive key in the air. Hold it to stay prone |

Operators tune it live: `/movement get`, `/movement set SETTING VALUE`.

## Build

Needs Java 21. Jars end up in `*/build/libs/`.

```
./gradlew build
./gradlew :technicamove:runGameTestServer :technicafps:runGameTestServer
```

All rights reserved.
