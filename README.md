<div align="center">

![Ancestral Archetypes](non-mod-resources/Banner.png)

# Pick one of 30+ Mobs and gain unique abilities!

**Server-Side Origins-inspired mod for Fabric.**

[![Modrinth Downloads](https://img.shields.io/modrinth/dt/xHHbHfVj?style=for-the-badge&logo=modrinth&logoColor=white&label=Modrinth&color=00AF5C)](https://modrinth.com/mod/ancestral-archetypes)
[![CurseForge Downloads](https://img.shields.io/curseforge/dt/1331020?style=for-the-badge&logo=curseforge&logoColor=white&label=CurseForge&color=F16436)](https://www.curseforge.com/minecraft/mc-mods/ancestral-archetypes)
[![Minecraft Version](https://img.shields.io/modrinth/game-versions/xHHbHfVj?style=for-the-badge&label=Minecraft&color=00B7EB)](https://modrinth.com/mod/ancestral-archetypes/versions)
[![Latest Release](https://img.shields.io/github/v/release/borisshoes/AncestralArchetypes?style=for-the-badge&label=Release&color=00B7EB)](https://github.com/borisshoes/AncestralArchetypes/releases/latest)

[![Discord](https://img.shields.io/discord/1403978074550439966?style=for-the-badge&logo=discord&logoColor=white&label=Discord&color=5865F2)](https://discord.gg/dTKPeNEg6r)
[![Donate](https://img.shields.io/badge/Support-Donate-EA4AAA?style=for-the-badge)](https://borisshoes.net/donate)
[![Requires Fabric API](https://img.shields.io/badge/Requires-Fabric_API-DBD0B4?style=for-the-badge)](https://modrinth.com/mod/fabric-api)
[![Server-side](https://img.shields.io/badge/Environment-Server--side-C65135?style=for-the-badge)](#installation)

</div>

Ancestral Archetypes is an Origins-style Fabric mod that only needs to be installed on the server. Each player picks an Archetype based on a Minecraft mob and plays with that mob's abilities and drawbacks. The mod is highly configurable and balanced around a competitive environment.

## Contents
- [Features](#features)
- [Getting Started](#getting-started)
- [Archetypes](#archetypes)
- [Videos](#videos)
- [Installation](#installation)
- [Need a Server?](#need-a-server)
- [Customizing Archetypes](#customizing-archetypes)
- [Commands](#commands)
- [Admin Configuration Commands](#admin-configuration-commands)
- [Permission Nodes](#permission-nodes)
- [Building from Source](#building-from-source)
- [Support and Contributing](#support-and-contributing)
- [Support My Work](#support-my-work)
- [Try My Other Mods!](#try-my-other-mods)
- [License](#license)

The Admin Configuration Commands section is long. Use the outline button at the top right of this file on GitHub, or your browser's search, to jump to a specific setting.

## Features
- **30 playable mobs in 11 Archetypes**, from Axolotl and Fox to Warden and Ender Dragon, each with its own strengths and drawbacks.
- **Over 130 abilities.** Fire volleys of fireballs, teleport like an Enderman, glide on wings, ride a soulbound Spirit Mount, burrow through the ground or brew free potions.
- **Meaningful weaknesses.** Aquarians dry out on land, Infernals freeze in the cold, Golems cannot regenerate naturally. Every pick is a trade-off.
- **Balanced for multiplayer.** Designed around a competitive environment, with team-aware abilities and a spyglass mechanic for scouting what other players are.
- **In-game GUIs.** Players browse and pick Archetypes from a menu, and can read every ability with its exact numbers.
- **Built for servers.** No client mods, a resource pack served by the server, 200+ config options that can be changed without a restart, and a permission node for every command.
- **Make it your own.** Admins can add or remove abilities on any Archetype with a command, including [variant abilities](#customizing-archetypes) that no Archetype uses by default.
- **Full translation support** through language files.

## Getting Started
1. **Pick an Archetype.** Run `/archetypes changeArchetype` to open the selection menu and choose your mob. New players can do this once by default, so read before you pick!
2. **Learn your abilities.** `/archetypes abilities` lists what your mob can do, with the exact values your server uses.
3. **Get your Ability Items.** Active abilities are used through items. `/archetypes items` gives them to you, and gives them back if you lose them.
4. **Scout other players.** Look at a player through a spyglass for a few seconds to reveal their Archetype.

Not sure what to pick? `/archetypes list` lets you browse every Archetype and its abilities without choosing one.

**Changing Archetypes.** Each change uses up one of your allowed changes. Server admins can give more with `/archetypes addChanges`, hand out the **Archetype Changer** item (`ancestralarchetypes:change_item`), or turn on `canAlwaysChangeArchetype` to remove the limit. `archetypeChangeCooldown` adds a waiting period between changes.

The Archetype Changer has no recipe on purpose. Server owners decide how players get it, for example by adding a crafting recipe, loot table entry or trade for `ancestralarchetypes:change_item` with a datapack.

**Customizing your look.** Centaurs can rename their mount with `/archetypes setMountName` and Horses can pick a coat with `/archetypes setHorseVariant`. Parrots and Ender Dragons can recolor their wings with `/archetypes setGliderColor`, and Ghastlings their helmet with `/archetypes setHelmetColor`.

## Archetypes
There are 30 mobs to play as, grouped into 11 Archetypes. Mobs in the same Archetype share a theme and usually a weakness.

| Archetype | Mobs | Theme |
|---|---|---|
| **Aquarians** | Axolotl, Guardian, Salmon | Masters of water that struggle on dry land. |
| **Canids** | Fox, Wolf | Two sides of the social coin: Wolves grow stronger in a pack, Foxes do better alone. |
| **Centaurs** | Horse, Donkey, Camel | Riders bonded to a soulbound Spirit Mount. |
| **Enderians** | Enderman, Shulker, Ender Dragon | Teleporting beings of the End that fear water. |
| **Felids** | Cat, Ocelot | Quick, quiet and always landing on their feet. |
| **Gelatians** | Slime, Magma Cube, Sulfur Cube | Bouncy cubes that shrink instead of dying. |
| **Golems** | Copper Golem, Tuff Golem, Iron Golem | Constructs that eat metal and stone instead of food. |
| **Infernals** | Blaze, Wither Skeleton, Strider | Fireproof natives of the Nether that hate the cold. |
| **Sentinels** | Creaking, Warden | Guardians of the dark with powerful, risky abilities. |
| **Swampers** | Witch, Cave Spider, Frog | Swamp dwellers empowered by the moon. |
| **Windswepts** | Breeze, Parrot, Ghastling | Light, airborne creatures that never fall hard. |

Expand an Archetype below for the full list of what each mob gets. ➕ is a benefit, ➖ is a drawback and 🔹 is neutral. The exact numbers behind every ability are shown in game by `/archetypes abilities <archetype>`, and are all [configurable](#admin-configuration-commands).

<details>
<summary><b>Aquarians</b>: Axolotl, Guardian, Salmon. Masters of water that struggle on dry land.</summary>

<a href="non-mod-resources/Aquarian%20Infographic.png"><img src="non-mod-resources/Aquarian%20Infographic.png" alt="Aquarian infographic" width="420"></a>

**Axolotl**
- ➕ Regenerates below half health
- ➕ Gains slight resistance in water and rain
- ➕ Has Conduit Power, Aqua Affinity and Depth Strider
- ➖ Takes bonus damage from Impaling
- ➖ Takes damage in dry biomes without Fire Resistance or a Turtle Shell

**Guardian**
- ➕ Has a powerful piercing Ray attack
- ➕ Reflects a portion of damage taken
- ➕ Gains slight resistance in water and rain
- ➕ Has Conduit Power, Aqua Affinity and Depth Strider
- ➖ Takes bonus damage from Impaling
- ➖ Takes damage in dry biomes without Fire Resistance or a Turtle Shell

**Salmon**
- ➕ Gains heavy resistance in water and rain
- ➕ Has enhanced Conduit Power, Aqua Affinity and Depth Strider
- ➖ Takes bonus damage from Impaling
- ➖ Takes damage in dry biomes without Fire Resistance or a Turtle Shell

</details>

<details>
<summary><b>Canids</b>: Fox, Wolf. Two sides of the social coin: Wolves grow stronger in a pack, Foxes do better alone.</summary>

<a href="non-mod-resources/Canid%20Infographic.png"><img src="non-mod-resources/Canid%20Infographic.png" alt="Canid infographic" width="420"></a>

**Fox**
- ➕ Permanent speed increase
- ➕ Eating sweet berries grants regeneration and strength
- ➕ Eating glow berries grants speed and absorption
- 🔹 Nearby enemy players increase speed but reduce damage dealt
- 🔹 1.5 blocks tall
- ➖ 25% less max health
- ➖ Can only eat meat or berries

**Wolf**
- ➕ Nearby allies grant stacking strength and speed
- ➕ Scares skeletons
- ➖ Can only eat meat

</details>

<details>
<summary><b>Centaurs</b>: Horse, Donkey, Camel. Riders bonded to a soulbound Spirit Mount.</summary>

<a href="non-mod-resources/Centaur%20Infographic.png"><img src="non-mod-resources/Centaur%20Infographic.png" alt="Centaur infographic" width="420"></a>

**Horse**
- ➕ Gains a soulbound, heavily armored, agile horse mount
- ➕ When Mounted: extra reach, every hit crits, can mine normally
- ➖ Briefly stunned by damage

**Donkey**
- ➕ Gains a soulbound donkey mount with 54 slots of soulbound storage
- ➕ When Mounted: extra reach, every hit crits, can mine normally
- ➖ Briefly stunned by damage

**Camel**
- ➕ Gains a soulbound camel mount with an extra seat and powerful lunge
- ➕ When Mounted: extra reach, every hit crits, can mine normally
- ➖ Briefly stunned by damage

</details>

<details>
<summary><b>Enderians</b>: Enderman, Shulker, Ender Dragon. Teleporting beings of the End that fear water.</summary>

<a href="non-mod-resources/Enderian%20Infographic.png"><img src="non-mod-resources/Enderian%20Infographic.png" alt="Enderian infographic" width="420"></a>

**Enderman**
- ➕ Can teleport to a targeted location or through walls
- ➕ Hand-mined blocks are Silk Touched
- ➕ Resistant to projectiles
- ➕ Extra reach
- 🔹 2.5 blocks tall
- ➖ Frozen by direct eye contact
- ➖ Damaged by water and rain without Water Breathing

**Shulker**
- ➕ Can fire a volley of tracking levitation bullets
- ➕ Can teleport to a random nearby spot
- ➕ Gains a small soulbound backpack
- ➕ Can immobilize self for heavy resistance
- ➖ Damaged by water and rain without Water Breathing

**Ender Dragon**
- ➕ Wings allow brief gliding
- ➕ Can breathe Enderflame in an area or shoot a fireball
- ➕ Can be ridden by other players
- ➕ Extra reach
- 🔹 3.5 blocks tall
- 🔹 Reduced knockback taken
- ➖ Damaged by water and rain without Water Breathing

</details>

<details>
<summary><b>Felids</b>: Cat, Ocelot. Quick, quiet and always landing on their feet.</summary>

<a href="non-mod-resources/Felid%20Infographic.png"><img src="non-mod-resources/Felid%20Infographic.png" alt="Felid infographic" width="420"></a>

**Cat**
- ➕ Immune to fall damage
- ➕ Faster while sneaking
- ➕ Permanent speed increase
- ➕ Scares creepers and phantoms
- ➕ Eating fish grants brief regeneration
- ➖ Can only eat meat

**Ocelot**
- ➕ First hit on a mob deals bonus damage
- ➕ Attacking a player from behind deals bonus damage
- ➕ Permanent speed increase
- ➕ Reduced fall damage taken
- ➕ Eating fish grants brief regeneration
- ➖ Can only eat meat

</details>

<details>
<summary><b>Gelatians</b>: Slime, Magma Cube, Sulfur Cube. Bouncy cubes that shrink instead of dying.</summary>

<a href="non-mod-resources/Gelatian%20Infographic.png"><img src="non-mod-resources/Gelatian%20Infographic.png" alt="Gelatian infographic" width="420"></a>

**Slime**
- ➕ Fatal damage reduces size and max health instead of killing, twice per life
- ➕ Can eat slime balls to regrow
- ➕ Increased jump strength
- ➕ Bounces on terrain
- ➖ Drastically increased hunger rate

**Magma Cube**
- ➕ Immune to fire
- ➕ Melee attacks ignite enemies
- ➕ Fatal damage reduces size and max health instead of killing, twice per life
- ➕ Can eat magma cream to regrow
- ➕ Increased jump strength
- ➕ Bounces on terrain
- ➖ Damaged by snowballs, ice balls and cold biomes without Water Breathing
- ➖ Drastically increased hunger rate

**Sulfur Cube**
- ➕ Can absorb blocks to gain their properties
- ➕ Fatal damage reduces size and max health instead of killing, once per life
- ➕ Can eat sulfur spikes to regrow
- ➕ Increased jump strength
- ➕ Bounces on terrain
- ➖ Reduced melee damage
- ➖ Drastically increased hunger rate
- ➖ Cannot absorb blocks when small
- ➖ Cannot activate sulfur totem when metamorphed

</details>

<details>
<summary><b>Golems</b>: Copper Golem, Tuff Golem, Iron Golem. Constructs that eat metal and stone instead of food.</summary>

<a href="non-mod-resources/Golem%20Infographic.png"><img src="non-mod-resources/Golem%20Infographic.png" alt="Golem infographic" width="420"></a>

**Copper Golem**
- ➕ Can apply Honeycomb for absorption
- ➕ Can deposit items into nearby chests, barrels, shulker boxes, and Arcana Novum Ender Crates, and search them for the item in your off-hand. Hotbar items are never deposited
- ➕ Faster while standing on copper
- ➕ Immune to lightning, which is drawn to them and grants a combat buff
- ➕ Resistant to projectiles
- ➕ Can fall safely from higher
- ➕ Can walk over crops, magma blocks and sculk safely
- 🔹 Slowly oxidizes, regaining max health but shrinking deposit and search range and copper speed and weakening Wax Shield
- 🔹 1 block tall
- 🔹 Eats Copper items to heal directly
- 🔹 Honeycomb pauses oxidation, an iron axe scrapes it off and oxidized copper speeds it up
- 🔹 Sprint is based on health percentage
- 🔹 Takes increased knockback
- ➖ Halved max health
- ➖ Reduced melee damage
- ➖ No natural regeneration

**Tuff Golem**
- ➕ Faster attack and mining speed
- ➕ Resistant to projectiles
- 🔹 Eats Tuff items to heal directly
- 🔹 Sprint is based on health percentage
- ➖ No natural regeneration

**Iron Golem**
- ➕ Deals extra melee damage and knockback
- ➕ Doubled max health
- ➕ Resistant to projectiles
- ➕ Extra reach
- 🔹 Eats Iron items to heal directly
- 🔹 Sprint is based on health percentage
- 🔹 Takes reduced knockback
- 🔹 3 blocks tall
- ➖ No natural regeneration

</details>

<details>
<summary><b>Infernals</b>: Blaze, Wither Skeleton, Strider. Fireproof natives of the Nether that hate the cold.</summary>

<a href="non-mod-resources/Infernal%20Infographic.png"><img src="non-mod-resources/Infernal%20Infographic.png" alt="Infernal infographic" width="420"></a>

**Blaze**
- ➕ Can fire a volley of fireballs
- ➕ Immune to fire
- ➕ Melee attacks ignite enemies
- ➕ Gains slow falling when falling quickly
- ➖ Damaged by snowballs, ice balls and cold biomes without Water Breathing

**Wither Skeleton**
- ➕ Melee attacks wither enemies
- ➕ Immune to withering
- ➕ Immune to fire
- 🔹 2.5 blocks tall
- ➖ Damaged by snowballs, ice balls and cold biomes without Water Breathing
- ➖ Takes bonus damage from Smite

**Strider**
- ➕ Can be ridden by other players
- ➕ Can eat Warped Fungus for a speed boost
- ➕ Can stride through lava
- ➕ Immune to fire
- 🔹 2.5 blocks tall
- ➖ Damaged by snowballs, ice balls and cold biomes without Water Breathing

</details>

<details>
<summary><b>Sentinels</b>: Creaking, Warden. Guardians of the dark with powerful, risky abilities.</summary>

<a href="non-mod-resources/Sentinel%20Infographic.png"><img src="non-mod-resources/Sentinel%20Infographic.png" alt="Sentinel infographic" width="420"></a>

**Creaking**
- ➕ Can place a destructible Creaking Heart: grants heavy resistance and strength
- ➕ Can respawn at the Creaking Heart
- ➖ Cannot leave the area of the Creaking Heart without removing it
- ➖ Creaking Heart gives brief slowness and weakness upon destruction
- ➖ Sunlight applies slight weakness
- ➖ Frozen by direct eye contact

**Warden**
- ➕ Can unleash a massive Sonic Boom
- ➕ Can burrow through the ground
- ➕ Melee attacks deal increased damage and knockback
- ➕ Nearby sounds become visual cues
- ➕ Doubled max health
- 🔹 3 blocks tall
- 🔹 Takes reduced knockback
- ➖ Nearsighted

</details>

<details>
<summary><b>Swampers</b>: Witch, Cave Spider, Frog. Swamp dwellers empowered by the moon.</summary>

<a href="non-mod-resources/Swamper%20Infographic.png"><img src="non-mod-resources/Swamper%20Infographic.png" alt="Swamper infographic" width="420"></a>

**Witch**
- ➕ Can periodically brew a free potion
- ➕ Better potions during fuller moons
- ➕ Immune to poison

**Cave Spider**
- ➕ Melee attacks poison enemies
- ➕ Fuller moons apply stronger poison and grant a potion buff
- ➕ Can throw a web periodically
- ➕ Can climb like a spider
- ➕ Can fall safely from higher
- ➕ Can walk over crops, magma blocks and sculk safely
- ➕ Less affected by cobwebs
- 🔹 1 block tall
- 🔹 Takes increased knockback
- ➖ Halved max health
- ➖ Deals reduced melee damage
- ➖ Takes bonus damage from Bane of Arthropods

**Frog**
- ➕ Sticky tongue attack applies a biome-specific debuff
- ➕ Sneaking charges a big leap
- ➕ Can fall safely from higher
- ➕ Can walk over crops, magma blocks and sculk safely
- ➕ Fuller moons increase max health
- ➕ Immune to poison
- 🔹 1 block tall
- 🔹 Takes increased knockback
- ➖ Halved max health
- ➖ Deals reduced melee damage

</details>

<details>
<summary><b>Windswepts</b>: Breeze, Parrot, Ghastling. Light, airborne creatures that never fall hard.</summary>

<a href="non-mod-resources/Windswept%20Infographic.png"><img src="non-mod-resources/Windswept%20Infographic.png" alt="Windswept infographic" width="420"></a>

**Breeze**
- ➕ Can unleash a blast of Wind Charges
- ➕ Resistant to projectiles
- ➕ Sneaking charges a big leap
- ➕ Gains slow falling when falling quickly
- ➕ Much faster while in the air
- ➖ Deals reduced melee damage

**Parrot**
- ➕ Wings allow brief gliding and grant a speed boost
- ➕ Can walk over crops, magma blocks and sculk safely
- ➕ Gains slow falling when falling quickly
- ➕ Much faster while in the air
- 🔹 Takes increased knockback
- ➖ Allergic to chocolate

**Ghastling**
- ➕ Can hover slowly for a prolonged period
- ➕ Can launch a freezing blast
- ➕ Gains slow falling when falling quickly
- ➕ Much faster while in the air
- ➕ Can be ridden by other players
- ➖ Takes damage in dry biomes without Fire Resistance or a Turtle Shell

</details>

All of the infographics are also available as [one image](non-mod-resources/Full%20Infographic.png).

## Videos
| Mod Spotlight / Tutorial | 1.2.0 Changes Showcase | 1.3.0 Changes Showcase |
|:---:|:---:|:---:|
| [![Mod Tutorial](https://img.youtube.com/vi/QApJcu1rpD0/mqdefault.jpg)](https://www.youtube.com/watch?v=QApJcu1rpD0) | [![1.2.0 Changes Showcase](https://img.youtube.com/vi/ZWrzjhnXP8E/mqdefault.jpg)](https://www.youtube.com/watch?v=ZWrzjhnXP8E) | [![1.3.0 Changes Showcase](https://img.youtube.com/vi/8HL_ekXbSds/mqdefault.jpg)](https://www.youtube.com/watch?v=8HL_ekXbSds) |

## Installation
1. Install [Fabric Loader](https://fabricmc.net/use/server/) and [Fabric API](https://modrinth.com/mod/fabric-api) on your server.
2. Download Ancestral Archetypes from [Modrinth](https://modrinth.com/mod/ancestral-archetypes), [CurseForge](https://www.curseforge.com/minecraft/mc-mods/ancestral-archetypes) or [GitHub Releases](https://github.com/borisshoes/AncestralArchetypes/releases) and put the jar in the server's `mods` folder. Every other library the mod uses is bundled in the jar.
3. Set up the resource pack as described below.

Players do not need to install anything.

### Resource Pack
The server has the ability to automatically generate and serve the mod's resource pack to your players when they connect. To do this, you must enable auto-host:
1. Launch the server with the mod installed at least once to generate the configs.
2. Open `config/polymer/auto-host.json` in the server folder.
3. In the first few lines there will be a line that says `"enabled": false`. Change this to `true`.
4. (Optional) You can also set the value to make the resource pack required by players, or set the `"message"` line to inform players why the resource pack is important to download when they are prompted to have it be auto downloaded.

If everything is done correctly, then players will automatically load into the server with the resource pack installed. Without the resource pack the mod still works, but Ability Items show as vanilla items instead of their own textures.

## Need a Server?
[![RealisticNode Server Hosting](https://raw.githubusercontent.com/borisshoes/ArcanaNovum/main/non-mod-resources/realistic_node.png)](https://realisticnode.com/boris)

I've partnered with **[RealisticNode](https://realisticnode.com/boris)** for Minecraft server hosting. As someone with 15 years of Server Hosting experience, I can say they do everything right: You know exactly what hardware you are paying for, their dashboard is modern and their prices are fair. I put their Ryzen 9 9950X plan through hell with a group of friends and it held up. Use code **`BORIS`** at checkout for **10% off**.

*Disclaimer: I do earn a commission anytime someone uses my link and code, so if you are looking to host a server for you and your friends and you want to support my work, this is one way to do so.*

## Customizing Archetypes
Every Archetype's ability list can be edited in game, without a restart:
* `/archetypes addArchetypeAbility <subarchetype> <ability>` adds an ability to a mob.
* `/archetypes removeArchetypeAbility <subarchetype> <ability>` removes one.
* `/archetypes resetArchetypeAbilities <subarchetype>` restores the defaults.

Archetypes can also be turned off entirely with `/archetypes disableArchetype <subarchetype>`. A disabled Archetype can't be picked, and anyone who has it is reverted to human, given back one Archetype change, and told to pick a new one (offline players are told when they next log in). `/archetypes enableArchetype <subarchetype>` turns it back on. Players with the `enableArchetype` permission still see disabled Archetypes in the selection GUI, greyed out.

Ability configs can also be set for a single Archetype, leaving every other Archetype on the global value. For example, `/archetypes config blaze fireballCooldown 200` gives only Blazes a 10 second fireball cooldown.
* `/archetypes config <subarchetype>` lists the Archetype's overrides.
* `/archetypes config <subarchetype> <config>` shows the value the Archetype uses and where it comes from.
* `/archetypes config <subarchetype> <config> <value|reset>` sets or removes an override.
* `/archetypes resetArchetypeConfigs <subarchetype|all>` removes all overrides from one or every Archetype.

Only configs that belong to an ability can be overridden; server-wide settings such as `archetypeChangeCooldown` can't.

### Custom Classes and Archetypes
Admins can add their own classes and Archetypes, and edit the built-in ones:
* `/archetypes customClass create <id> <name> <color> <item|hand>` creates a class.
* `/archetypes customArchetype create <id> <name> <class> <color> <item|hand> [entity_type]` creates an Archetype with no abilities. Add them with `/archetypes addArchetypeAbility`.
* `/archetypes customClass modify <class> name|description|color|item <value>` and `/archetypes customArchetype modify <subarchetype> name|description|color|item|class|entityType <value>` edit any class or Archetype, built-in ones included.
* `/archetypes customClass delete <class>` and `/archetypes customArchetype delete <subarchetype>` remove custom entries. A class can only be deleted once it has no Archetypes, and deleting an Archetype reverts its players to human with a refunded change, like disabling it.
* `/archetypes customClass reset <class>` and `/archetypes customArchetype reset <subarchetype>` undo every edit to a built-in entry (an Archetype keeps its enabled state).

Run `create` or `modify` without arguments to use the in-game editor instead (`modify <id>` jumps straight to that entry):
* `create` walks through each field in order: id, name, description, color, icon, then (for an Archetype) class, entity type and abilities. It ends on a summary page where any field can be changed again before you confirm.
* Names and descriptions are typed into an anvil. A toggle switches between literal text and a translation key. Descriptions entered this way are limited to one line of 50 characters; use the commands for longer ones.
* Colors come from 16 dye presets or a typed hex code. The icon is whichever item you click in your inventory (it stays in your inventory).
* The ability picker lists every ability with its description, its config values, and which abilities it replaces. Click to select or deselect, then confirm.
* Nothing is saved until you confirm on the summary page. Closing it discards your changes.

Ids use 1 to 32 lowercase letters, numbers and underscores. Names and descriptions are text components, so `"Fire Toad"` gives a plain name and `{translate:"myserver.archetype.fire_toad"}` uses a translation key from your own resource pack. Colors can be a hex code (`"#ff8800"` or `ff8800`) or a chat color name like `gold`. Items use the same format as `/give`, or `hand` for the item you're holding. The entity type is optional: while `ignoredByMobType` is on, mobs of that type mostly ignore the Archetype. Use `none` to clear it.

### Sharing Archetypes
Classes, Archetypes and whole setups can be exported to JSON files and imported on another server:
* `/archetypes customClass export <class>` and `/archetypes customArchetype export <subarchetype>` save one entry to `config/ancestralarchetypes/exports/` as `class-<id>.json` or `archetype-<id>.json`. An Archetype export includes its config overrides, and its class too when that class is custom. Exporting a built-in entry saves only your edits to it.
* `/archetypes customClass import <file|string> [overwrite]` and `/archetypes customArchetype import <file|string> [overwrite]` load one back. An id that already exists (or a built-in entry that already has edits) is only replaced when `overwrite` is added. A bundled custom class is created if the server doesn't have it yet; an existing class with that id is left as it is.
* `/archetypes exportAll` saves every custom class and Archetype, every edit to a built-in one, which Archetypes are disabled, and all config overrides to `setup-<date>.json`. The global config file is not included.
* `/archetypes importAll <file|string>` replaces the whole setup with an exported one. The current setup is saved to `setup-backup-<date>.json` first, and online players whose Archetype no longer exists or is disabled are reverted to human with a refunded change.

Every export also prints a **[Copy share string]** button, which copies the export as one compressed line you can paste anywhere and import in place of a file name. Chat only fits 256 characters, so longer strings have to be imported from the server console or a command block (exports run from the console print the string directly). Import files must be in the exports folder and have names made of letters, numbers, `_`, `-`, `.` and `+`. Abilities or configs the server doesn't know, for example from a different mod version, are skipped and listed in chat and in the server log.

### Variant Abilities
There are a few variants of abilities that are not used by any Archetype by default, but can be added with the commands above. These are:
* `Short-Legged` Reduces player step height by 0.5 blocks.
* `Long-Legged` Increases player step height by 1 block.
* `Vulnerable in Water` You take 50% extra damage when in water and rain.
* `Vulnerable when Dry` You take 50% extra damage when in hot biomes without a Turtle Shell or Fire Resistance.
* `Vulnerable when Cold` You take 50% extra damage when in cold biomes without Water Breathing.
* `Night Vision` You can see in the dark.
* `Invisibility` You are invisible, though your armor and held items are not.
* `Burns in Daylight` You catch fire in direct sunlight like a zombie, unless you wear a helmet, which slowly wears down instead.
* `Fast Miner`, `Slow Miner`, `Fast Hitter`, `Slow Hitter`, `Resistant`, `Vulnerable`, `Sluggish`, `Rejuvenating`, `Decaying`, `Light Faller`, `Heavy Faller`, `Far Placing`, `Short Placing`, `Far Hitting`, `Short Hitting`, `Naturally Armored`, `Naturally Un-Armored`, `Tough Armored`, `Weak Armored`, `Knockback Resistant`, `Knockback Vulnerable`, `Blast Dampened`, `Blast Ruptured`, `Efficient Healer`, `Blighted`, `Obscured` and `Exposed` each give one BorisLib condition at all times, with the strength set by its own config.

## Commands
### Player Commands
* `/archetypes changeArchetype` Opens a GUI for a user to change their Archetype. Archetypes can be sorted alphabetically or by class and filtered by class or by built-in/custom.
* `/archetypes list` Opens the same GUI to view all Archetypes without choosing one.
* `/archetypes abilities` Shows the abilities and descriptions for your Archetype, as well as any relevant config values.
* `/archetypes abilities <archetype>` Shows the above command for the specified Archetype.
* `/archetypes items` Gives a user the Ability Items for their Archetype, has a 1 minute cooldown.
* `/archetypes toggleOxidationBar` Toggles the Copper Oxidation boss bar shown to Copper Golems.
* `/archetypes toggleReminders` Toggles the periodic reminders for players that are missing an Archetype or an Ability Item.
* `/archetypes setHorseVariant <color> <markings>` Sets the color of your Spirit Horse as a Horse Archetype.
* `/archetypes setMountName <name>` Sets the name of your Spirit Mount as a Centaur Archetype.
* `/archetypes setGliderColor <hex color> [<trim color>]` Sets the color of your Glider Wings as a Parrot or Ender Dragon Archetype.
* `/archetypes setHelmetColor <hex color> [<trim color>]` Sets the color of your Aviator Helmet as a Ghastling Archetype.

### Admin Commands
* `/archetypes setArchetype <targets> <archetype>` Sets the Archetypes of the selected players.
* `/archetypes addChanges <targets> <changes>` Gives a number of allowed Archetype changes to the selected players.
* `/archetypes resetCooldowns <targets>` Resets the ability cooldowns of the selected players.
* `/archetypes getArchetype <player>` Gets a player's Archetype.
* `/archetypes getPlayersOfArchetype <archetype>` Lists all players of a given Archetype.
* `/archetypes getAllPlayerArchetypes` Lists all players and their Archetype.
* `/archetypes distribution` Gets the distribution of all players' selected Archetypes.
* `/archetypes addArchetypeAbility <subarchetype> <ability>` Adds an ability to an Archetype.
* `/archetypes removeArchetypeAbility <subarchetype> <ability>` Removes an ability from an Archetype.
* `/archetypes resetArchetypeAbilities <subarchetype>` Resets an Archetype's ability list to their defaults.
* `/archetypes disableArchetype <subarchetype>` Disables an Archetype so it can't be picked, reverting its players to human with a refunded change.
* `/archetypes enableArchetype <subarchetype>` Re-enables a disabled Archetype.
* `/archetypes config <subarchetype> [config] [value|reset]` Lists, gets, sets or removes an Archetype's ability config overrides.
* `/archetypes resetArchetypeConfigs <subarchetype|all>` Removes every config override from an Archetype, or from all of them.
* `/archetypes customClass create|modify|delete|reset ...` Creates, edits, deletes or resets a class. `create` and `modify` with no arguments open the editor GUI. See [Custom Classes and Archetypes](#custom-classes-and-archetypes).
* `/archetypes customArchetype create|modify|delete|reset ...` Creates, edits, deletes or resets an Archetype. `create` and `modify` with no arguments open the editor GUI. See [Custom Classes and Archetypes](#custom-classes-and-archetypes).
* `/archetypes customClass export|import ...` and `/archetypes customArchetype export|import ...` Export or import a single class or Archetype. See [Sharing Archetypes](#sharing-archetypes).
* `/archetypes exportAll` Exports the whole Archetype setup to a file.
* `/archetypes importAll <file|string>` Replaces the whole Archetype setup with an exported one, after backing up the current one.

## Admin Configuration Commands
The following commands can be used to adjust configurable settings in the AncestralArchetypes.properties file without a server reboot. These commands can be suffixed with "get" or "set" followed by a value to get or set the current setting. Durations and cooldowns are in ticks (20 ticks = 1 second) unless stated otherwise.

* `/archetypes config addedStarveDamage` The amount of added starvation damage dealt to those with Insatiable. (default: 3.0)
* `/archetypes config archetypeChangeCooldown` The cooldown period, in ticks, after changing Archetypes before another change can be made. (default: 0)
* `/archetypes config baneVulnerableModifier` The damage added per level of Bane of Arthropods to attacks against those with Bane of Arthropods Vulnerable. (default: 2.5)
* `/archetypes config berryEaterEatDuration` The duration to eat berries with Berry Eater, in ticks. (default: 30)
* `/archetypes config berryEaterGlowAbsorption` The absorption HP granted by glow berries to Berry Eater. (default: 2.0)
* `/archetypes config berryEaterGlowAbsorptionDuration` The duration of glow berry absorption from Berry Eater, in ticks. (default: 600)
* `/archetypes config berryEaterGlowSpeed` The speed modifier granted by glow berries to Berry Eater. (default: 0.25)
* `/archetypes config berryEaterGlowSpeedDuration` The duration of glow berry speed from Berry Eater, in ticks. (default: 300)
* `/archetypes config berryEaterSweetRegenDuration` The duration of sweet berry regeneration from Berry Eater, in ticks. (default: 200)
* `/archetypes config berryEaterSweetRegenRate` The regeneration rate granted by sweet berries to Berry Eater. (default: 0.035)
* `/archetypes config berryEaterSweetStrength` The strength modifier granted by sweet berries to Berry Eater. (default: 0.25)
* `/archetypes config berryEaterSweetStrengthDuration` The duration of sweet berry strength from Berry Eater, in ticks. (default: 400)
* `/archetypes config biomeAdaptiveColdSlownessAmplifier` The movement speed reduction applied by Biome Adaptive in cold biomes. (default: 0.4)
* `/archetypes config biomeAdaptiveColdSlownessDuration` The duration of the cold-biome slowness effect from Biome Adaptive, in ticks. (default: 100)
* `/archetypes config biomeAdaptiveHotVulnerability` The damage modifier applied by Biome Adaptive in hot biomes. (default: 0.25)
* `/archetypes config biomeAdaptiveHotVulnerabilityDuration` The duration of the hot-biome vulnerability effect from Biome Adaptive, in ticks. (default: 100)
* `/archetypes config biomeAdaptiveTemperateFeeble` The damage reduction modifier applied by Biome Adaptive in temperate biomes. (default: 0.25)
* `/archetypes config biomeAdaptiveTemperateFeebleDuration` The duration of the temperate-biome feeble effect from Biome Adaptive, in ticks. (default: 100)
* `/archetypes config biomeDamage` The amount of damage dealt to Aquarians or Infernals for being in an incompatible biome. (default: 2.5)
* `/archetypes config blastDampenedReduction` The fraction of explosion knockback taken removed by Blast Dampened, from 0 to 1, so 0.25 is -25%. (default: 0.5)
* `/archetypes config blastRupturedBonus` The fraction added to explosion knockback taken by Blast Ruptured, so 0.25 is +25%. (default: 0.5)
* `/archetypes config blazingStrikeDuration` The duration, in ticks, that Blazing Strikes ignites enemies for. (default: 100)
* `/archetypes config blightedReduction` The fraction of healing received removed by Blighted, from 0 to 1, so 0.25 is -25%. (default: 0.3)
* `/archetypes config bouncyBounciness` The bounciness modifier for those with Bouncy. (default: 0.95)
* `/archetypes config burnsInDaylightDamagesHelmet` Whether sunlight wears down the helmet of those with Burns in Daylight, like it does for zombies. (default: true)
* `/archetypes config burnsInDaylightFireDuration` How many seconds sunlight sets those with Burns in Daylight on fire for. (default: 8.0)
* `/archetypes config burrowCooldown` The cooldown of Burrow, in ticks. (default: 600)
* `/archetypes config burrowRange` The range of Burrow, in blocks. (default: 32.0)
* `/archetypes config canAlwaysChangeArchetype` Whether players can change their Archetype at will, or use the limited change system. (default: false)
* `/archetypes config cauldronDrinkableCooldownModifier` The time modifier multiplied against the cumulative effect duration of drinkable potions to determine the cooldown of the Witch's active ability. (default: 0.9)
* `/archetypes config cauldronInstantEffectCooldown` The effective duration of instant potion effects for determining the cooldown of the Witch's active ability. (default: 900)
* `/archetypes config cauldronThrowableCooldownModifier` The time modifier multiplied against the cumulative effect duration of throwable potions to determine the cooldown of the Witch's active ability. (default: 1.5)
* `/archetypes config changesPerChangeItem` The number of allowed Archetype changes given for consuming a Change Item. (default: 1)
* `/archetypes config chocolateAllergyAmplifier` The amplifier of the poison effect applied by Chocolate Allergy. (default: 2)
* `/archetypes config chocolateAllergyDuration` The duration, in ticks, of the poison effect applied by Chocolate Allergy. (default: 100)
* `/archetypes config coldDamageModifier` The modifier multiplied to cold damage dealt to Infernals. (default: 2.0)
* `/archetypes config copperFoodDurationModifier` The modifier applied to the consume duration of foods for Copper Eater. (default: 1.0)
* `/archetypes config copperFoodHealthModifier` The modifier applied to the health regained by Copper Eater. (default: 1.0)
* `/archetypes config creakingHeartArmor` The armor value of the Creaking Heart. (default: 6.0)
* `/archetypes config creakingHeartCooldown` The cooldown of Creaking Heart, in ticks. (default: 1200)
* `/archetypes config creakingHeartHealth` The health of the Creaking Heart. (default: 40.0)
* `/archetypes config creakingHeartRange` The range of Creaking Heart effects, in blocks. (default: 32.0)
* `/archetypes config creakingHeartResistance` The damage resistance modifier granted by Creaking Heart. (default: 0.45)
* `/archetypes config creakingHeartRespawnTimer` The respawn timer for Creaking Heart, in ticks. (default: 200)
* `/archetypes config creakingHeartScale` The size modifier of the Creaking Heart. (default: 0.95)
* `/archetypes config creakingHeartSlowness` The slowness modifier applied by Creaking Heart. (default: 0.3)
* `/archetypes config creakingHeartSlownessDuration` The duration of Creaking Heart slowness, in ticks. (default: 200)
* `/archetypes config creakingHeartStrength` The strength modifier granted by Creaking Heart. (default: 0.5)
* `/archetypes config creakingHeartToughness` The toughness value of the Creaking Heart. (default: 10.0)
* `/archetypes config creakingHeartWeakness` The weakness modifier applied by Creaking Heart. (default: 0.1)
* `/archetypes config creakingHeartWeaknessDuration` The duration of Creaking Heart weakness, in ticks. (default: 600)
* `/archetypes config damageStunDuration` The duration of the movement stun applied to Centaurs. (default: 15)
* `/archetypes config daylightWeakWeakness` The weakness modifier applied by Daylight Weak in sunlight. (default: 0.25)
* `/archetypes config decayingAmount` The damage per second dealt by Decaying. (default: 0.1)
* `/archetypes config depositCooldown` The cooldown of Search & Deposit's deposit, in ticks. (default: 100)
* `/archetypes config depositIntoEmptyContainers` Whether Search & Deposit can put items into empty containers when no matching container has room for them. (default: false)
* `/archetypes config depositMaxItems` The maximum number of items that can be moved by a single use of Search & Deposit's deposit. (default: 512)
* `/archetypes config depositRange` The range of Search & Deposit's deposit, in blocks. (default: 16.0)
* `/archetypes config depositRangeOxidized` The range of Search & Deposit's deposit when fully oxidized, in blocks. Scales linearly for lower oxidation. (default: 4.0)
* `/archetypes config echolocationRange` The detection range of Echolocation, in blocks. (default: 24.0)
* `/archetypes config efficientHealerBonus` The fraction added to healing received by Efficient Healer, so 0.25 is +25%. (default: 0.25)
* `/archetypes config enderflameBuffetCooldown` The cooldown of Enderflame's Buffet ability, in ticks. (default: 800)
* `/archetypes config enderflameBuffetDamage` The damage dealt by Enderflame's Buffet attack. (default: 1.5)
* `/archetypes config enderflameBuffetDuration` The duration of Enderflame's Buffet ability, in ticks. (default: 100)
* `/archetypes config enderflameFireballCooldown` The cooldown of Enderflame's Fireball ability, in ticks. (default: 600)
* `/archetypes config exposedBonus` The fraction added to mob detection range by Exposed, so 0.25 is +25%. (default: 0.5)
* `/archetypes config exposedFoodRateDuration` How long each exposed copper food speeds up oxidation, in ticks. Eating more of the same extends it. (default: 400)
* `/archetypes config exposedFoodRateMultiplier` How many times faster oxidation runs after eating exposed copper. (default: 2.0)
* `/archetypes config fallDamageReduction` The modifier multiplied to fall damage dealt to those with Reduced Fall Damage. (default: 0.5)
* `/archetypes config farHittingBonus` The fraction added to entity reach by Far Hitting, so 0.25 is +25%. (default: 0.25)
* `/archetypes config farPlacingBonus` The fraction added to block reach by Far Placing, so 0.25 is +25%. (default: 0.25)
* `/archetypes config fastHitterBonus` The fraction added to attack speed by Fast Hitter, so 0.25 is +25%. (default: 0.25)
* `/archetypes config fastMinerBonus` The fraction added to mining speed by Fast Miner, so 0.25 is +25%. (default: 0.5)
* `/archetypes config fireballCooldown` The cooldown duration of the Blaze's volley ability. (default: 600)
* `/archetypes config fishLoverDuration` The duration of the regeneration granted by Fish Lover, in ticks. (default: 60)
* `/archetypes config fishLoverRegeneration` The health regenerated per tick after eating fish with Fish Lover. (default: 0.08333333333333333, which is 1/12, so 2.5 hearts over the default 3 seconds)
* `/archetypes config fortifyCooldown` The cooldown after Fortify ends, in ticks. (default: 100)
* `/archetypes config fortifyDamageModifier` The modifier multiplied against damage while Fortify is active. (default: 0.15)
* `/archetypes config fortifyDuration` How long Fortify can last, in ticks. (default: 200)
* `/archetypes config fortifyRecoveryTime` The recovery time between Fortify activations, in seconds per second. (default: 0.1)
* `/archetypes config fungusSpeedBoostConsumeDuration` The duration, in ticks, it takes to consume a Warped Fungus. (default: 15)
* `/archetypes config fungusSpeedBoostDuration` The duration, in ticks, of the Warped Fungus Speed Boost. (default: 200)
* `/archetypes config fungusSpeedBoostMultiplier` The speed multiplier applied after eating a Warped Fungus. (default: 0.5)
* `/archetypes config gelatianGrowItemEatDuration` The amount of time in ticks to consume a regrow item for those with Slime and Magma Totem. (default: 500)
* `/archetypes config gliderCooldown` The cooldown of the Parrot's and Ender Dragon's glider ability between being able to start gliding again. (default: 100)
* `/archetypes config gliderDuration` The duration of the Parrot's and Ender Dragon's glider ability. (default: 600)
* `/archetypes config gliderRecoveryTime` The rate at which the flight duration of the glider ability recovers. (default: 0.1)
* `/archetypes config greatSwimmerMoveSpeedModifier` The speed modifier added to those with Great Swimmer in rain or water. (default: 0.25)
* `/archetypes config greatSwimmerSlipperyDamageModifier` The modifier multiplied against damage to those in water with Slippery and Great Swimmer (default: 0.8)
* `/archetypes config guardianRayCooldown` The duration of the cooldown of the Guardian's ray ability in ticks. (default: 600)
* `/archetypes config guardianRayDamage` The damage dealt by each tick of the Guardian's ray ability. (default: 5.0)
* `/archetypes config guardianRayDuration` The duration of the Guardian's ray ability in ticks. (default: 85)
* `/archetypes config guardianRayWindup` The duration of the windup of the Guardian's ray ability in ticks. (default: 30)
* `/archetypes config hardhitterDamageModifier` The damage modifier applied to damage dealt by those with Hard Hitter (default: 1.15)
* `/archetypes config hardhitterKnockbackIncrease` The extra attack knockback given to those with Hard Hitter (default: 0.5)
* `/archetypes config hastyAttackSpeedIncrease` The attack speed increase given to those with Hasty (default: 0.2)
* `/archetypes config hastyMiningModifier` The modifier multiplied against mining speed to those with Hasty (default: 1.9)
* `/archetypes config healthSprintCutoff` The fraction of a Golem's max health that allows them to sprint. (default: 0.33)
* `/archetypes config heavyFallerBonus` The fraction added to gravity by Heavy Faller, so 0.25 is +25%. (default: 0.5)
* `/archetypes config hurtByWaterRainDamage` The damage dealt by rain to those with Hurt By Water. (default: 1.0)
* `/archetypes config hurtByWaterSwimDamage` The damage dealt while touching water to those with Hurt By Water. (default: 4.0)
* `/archetypes config ignoredByMobType` Mobs will not attack those of their Archetype. (default: true)
* `/archetypes config impaleVulnerableModifier` The modifier multiplied per level of impaling to the damage dealt to an Aquarian. (default: 2.5)
* `/archetypes config insatiableHungerRate` The exhaustion passively given to those with Insatiable every half-second. (default: 0.25)
* `/archetypes config ironFoodDurationModifier` The modifier applied to the consume duration of foods for Iron Eater. (default: 1.0)
* `/archetypes config ironFoodHealthModifier` The modifier applied to the health regained by Iron Eater. (default: 1.0)
* `/archetypes config jumpyJumpBoost` The extra jump power given to those with Jumpy (default: 0.35)
* `/archetypes config knockbackIncrease` The modifier multiplied against the knockback dealt to those with Increased Knockback. (default: 2.0)
* `/archetypes config knockbackReduction` The modifier multiplied against the knockback dealt to those with Decreased Knockback (default: 0.5)
* `/archetypes config knockbackResistantReduction` The fraction of knockback taken removed by Knockback Resistant, from 0 to 1, so 0.25 is -25%. (default: 0.5)
* `/archetypes config knockbackVulnerableBonus` The fraction added to knockback taken by Knockback Vulnerable, so 0.25 is +25%. (default: 0.5)
* `/archetypes config lavaWalkerSpeedMultiplier` The movement speed multiplier applied to lava walkers while walking across lava. (default: 1.5)
* `/archetypes config leapCooldown` The cooldown of Leap, in ticks. (default: 100)
* `/archetypes config leapJumpPowerModifier` The jump power modifier applied by Leap. (default: 1.0)
* `/archetypes config leapMaxChargeTime` The maximum charge duration of Leap, in ticks. (default: 50)
* `/archetypes config levitationBulletCooldown` The cooldown of the Levitation Bullet ability, in ticks. (default: 300)
* `/archetypes config levitationBulletCount` The number of projectiles created by the Seeker Bullet Barrage. (default: 3)
* `/archetypes config levitationBulletDamage` The damage done by Levitation Bullet. (default: 4.0)
* `/archetypes config levitationBulletDuration` The duration of levitation applied by a Levitation Bullet, in ticks. (default: 200)
* `/archetypes config levitationBulletLevel` The level of levitation applied by a Levitation Bullet. (default: 1)
* `/archetypes config lightFallerAmount` The fraction of gravity removed by Light Faller. 1 is weightless and above 1 pulls upward. (default: 0.25)
* `/archetypes config lightweightDragReduction` The amount of air drag reduction for those with Lightweight. (default: 0.35)
* `/archetypes config lightweightIncreasedKnockback` The modifier multiplied against the attack knockback dealt by those with Lightweight. (default: 2.0)
* `/archetypes config logCommandUsage` Whether to log admin command usage to the server console. (default: false)
* `/archetypes config longArmsRange` The additional reach granted by Long Arms. (default: 0.5)
* `/archetypes config longLeggedStepIncrease` The additional step height granted by Long-Legged. (default: 1.0)
* `/archetypes config longTeleportCooldown` The cooldown of Long Teleport, in ticks. (default: 600)
* `/archetypes config longTeleportDistance` The distance teleported by Long Teleport, in blocks. (default: 16.0)
* `/archetypes config metamorphAbilityDuration` The duration of Metamorph, in ticks. (default: 6000)
* `/archetypes config metamorphEatDuration` The time it takes to consume the Metamorph trigger item, in ticks. (default: 100)
* `/archetypes config metamorphGoldRegenRate` The regeneration rate per moon phase when metamorphed into Gold. (default: 0.25)
* `/archetypes config metamorphIceDragReduction` The air drag reduction when metamorphed into Ice. (default: 0.75)
* `/archetypes config metamorphIceFreezeRange` The range at which entities are frozen when metamorphed into Ice. (default: 4.0)
* `/archetypes config metamorphIceFrictionReduction` The movement friction reduction applied when metamorphed into Ice. (default: 0.9)
* `/archetypes config metamorphIronBlastModifier` The blast damage modifier when metamorphed into Iron. (default: 0.75)
* `/archetypes config metamorphIronKnockbackModifier` The knockback modifier when metamorphed into Iron. (default: 0.5)
* `/archetypes config metamorphIronProjectileModifier` The projectile damage modifier when metamorphed into Iron. (default: 0.5)
* `/archetypes config metamorphMagmaFireDuration` The duration of fire applied to nearby entities metamorphed as Magma. (default: 20)
* `/archetypes config metamorphMagmaRange` The range of the fire area when metamorphed into Magma. (default: 2.5)
* `/archetypes config metamorphNetheriteBlastModifier` The blast damage modifier when metamorphed into Netherite. (default: 0.25)
* `/archetypes config metamorphNetheriteKnockbackModifier` The knockback modifier when metamorphed into Netherite. (default: 0.0)
* `/archetypes config metamorphTntDamagesBlocks` Whether the TNT explosion damages blocks. (default: true)
* `/archetypes config metamorphTntDeathAbsorptionHp` How much absorption a TNT metamorph gets on death to give time to explode. (default: 40.0)
* `/archetypes config metamorphTntDeathFuseTime` The fuse time on death metamorphed as TNT. (default: 60)
* `/archetypes config metamorphTntExplosionFuseTime` The fuse time when triggered by an explosion metamorphed as TNT. (default: 80)
* `/archetypes config metamorphTntExplosionPower` The power of the explosion when metamorphed into TNT. (default: 7.5)
* `/archetypes config metamorphTntFireFuseTime` The fuse time when ignited by fire metamorphed as TNT. (default: 120)
* `/archetypes config metamorphWoolFallModifier` The fall damage modifier when metamorphed into Wool. (default: 0.5)
* `/archetypes config mobSneakAttackModifier` The damage modifier applied to damage dealt to mobs the first time by those with Sneak Attack (default: 2.0)
* `/archetypes config moonlitCaveSpiderRegenRate` The amount of health restored per tick to Moonlit Cave Spiders during a full moon. (default: 0.02)
* `/archetypes config moonlitCaveSpiderSpeed` The speed modifier granted to Moonlit Cave Spiders during a half moon. (default: 0.2)
* `/archetypes config moonlitCaveSpiderStrength` The strength modifier granted to Moonlit Cave Spiders during a gibbous moon. (default: 0.25)
* `/archetypes config moonlitCaveSpiderVenomDurationPerPhase` The additional poison duration per moon phase for Moonlit Cave Spiders, in ticks. (default: 50)
* `/archetypes config moonlitCaveSpiderVenomStrengthPerPhase` The additional venom strength added per moon phase to Moonlit Cave Spiders. (default: 0.5)
* `/archetypes config moonlitFrogHealthPerMoonPhase` The health fraction granted to Frogs with Moonlit per moon phase. (default: 0.125)
* `/archetypes config moonlitSlimeHealthPerPhase` The health fraction granted to Slimes with Moonlit per moon-phase. (default: 0.25)
* `/archetypes config moonlitSlimeSizePerPhase` The extra health fraction given per moon phase to Slimes (default: 0.125)
* `/archetypes config mountedRange` The additional reach granted to Centaurs by being on their mount. (default: 1.5)
* `/archetypes config naturallyArmoredBonus` The fraction added to armor by Naturally Armored, so 0.25 is +25%. (default: 0.25)
* `/archetypes config naturallyUnarmoredReduction` The fraction of armor removed by Naturally Un-Armored, from 0 to 1, so 0.25 is -25%. (default: 0.25)
* `/archetypes config nearsightRange` The maximum clear-sight range of Nearsighted, in blocks. (default: 5.0)
* `/archetypes config obscuredReduction` The fraction of mob detection range removed by Obscured, from 0 to 1, so 0.25 is -25%. (default: 0.5)
* `/archetypes config oxidationHealthBonus` The extra max health granted by being fully oxidized, as a fraction of the Copper Golem's reduced max health (1.0 doubles it). Scales linearly for lower oxidation. (default: 1.0)
* `/archetypes config oxidationPeriod` The time it takes to fully oxidize, in ticks. (default: 72000)
* `/archetypes config oxidationResetOnDeath` Whether a player's oxidation is reset when they die. (default: true)
* `/archetypes config oxidizedFoodRateDuration` How long each oxidized copper food speeds up oxidation, in ticks. Eating more of the same extends it. (default: 1200)
* `/archetypes config oxidizedFoodRateMultiplier` How many times faster oxidation runs after eating oxidized copper. (default: 4.0)
* `/archetypes config packHunterAllyTeamedWithRogue` Whether Pack Hunter counts someone without a team as an ally when you are on a team. (default: true)
* `/archetypes config packHunterAllyUnteamedWithRogue` Whether Pack Hunter counts someone without a team as an ally when you don't have a team. (default: false)
* `/archetypes config packHunterAllyUnteamedWithTeamed` Whether Pack Hunter counts someone on a team as an ally when you don't have a team. (default: false)
* `/archetypes config packHunterRange` The range to count nearby allies for Pack Hunter, in blocks. (default: 16.0)
* `/archetypes config packHunterSpeedMax` The maximum speed modifier from Pack Hunter. (default: 1.0)
* `/archetypes config packHunterSpeedPerAlly` The speed modifier gained per nearby ally from Pack Hunter. (default: 0.05)
* `/archetypes config packHunterSpeedPerPackHunter` The speed modifier gained per nearby Pack Hunter from Pack Hunter. (default: 0.1)
* `/archetypes config packHunterStrengthMax` The maximum strength modifier from Pack Hunter. (default: 1.5)
* `/archetypes config packHunterStrengthPerAlly` The strength modifier gained per nearby ally from Pack Hunter. (default: 0.1)
* `/archetypes config packHunterStrengthPerPackHunter` The strength modifier gained per nearby Pack Hunter from Pack Hunter. (default: 0.2)
* `/archetypes config playerSneakAttackModifier` The damage modifier applied to damage dealt to players when behind them by those with Sneak Attack (default: 1.15)
* `/archetypes config projectileResistantReduction` The modifier multiplied against the projectile damage dealt to those with Projectile Resistant. (default: 0.5)
* `/archetypes config randomTeleportCooldown` The cooldown of Random Teleport, in ticks. (default: 400)
* `/archetypes config randomTeleportRange` The range for Random Teleport, in blocks. (default: 12.0)
* `/archetypes config reducedParticles` Effects will use less particles to help players with worse connections. (default: false)
* `/archetypes config regenerationRate` The amount of health restored to those with Regenerate When Low per tick when below half health. (default: 0.05)
* `/archetypes config rejuvenatingAmount` The health per second healed by Rejuvenating. (default: 0.1)
* `/archetypes config remindersOnByDefault` Whether new players receive reminders about missing an Archetype or Ability Item. (default: true)
* `/archetypes config resilientJointsExtraFallBlocks` The additional blocks that can be fallen before taking fall damage for those with Resilient Joints. (default: 4.0)
* `/archetypes config resistantReduction` The fraction of damage taken removed by Resistant, from 0 to 1, so 0.25 is -25%. (default: 0.2)
* `/archetypes config rideableTeamOnly` Whether the Rideable ability only allows teammates to ride the player. (default: true)
* `/archetypes config scrapeDurabilityCost` The durability lost by the item used to scrape oxidation, the default is a quarter of an iron axe's durability. (default: 62)
* `/archetypes config scrapeOxidationAmount` The fraction of full oxidation removed by scraping with an iron axe. (default: 0.25)
* `/archetypes config scrapeOxidationDuration` How long scraping oxidation takes, in ticks. (default: 10)
* `/archetypes config searchCooldown` The cooldown of Search & Deposit's search, in ticks. (default: 100)
* `/archetypes config searchRange` The range of Search & Deposit's search, in blocks. (default: 16.0)
* `/archetypes config searchRangeOxidized` The range of Search & Deposit's search when fully oxidized, in blocks. Scales linearly for lower oxidation. (default: 4.0)
* `/archetypes config shortHittingReduction` The fraction of entity reach removed by Short Hitting, from 0 to 1, so 0.25 is -25%. (default: 0.25)
* `/archetypes config shortLeggedStepReduction` The step height reduction applied by Short-Legged. (default: 0.5)
* `/archetypes config shortPlacingReduction` The fraction of block reach removed by Short Placing, from 0 to 1, so 0.25 is -25%. (default: 0.25)
* `/archetypes config shyNoticingAngle` The cone angle for Shy where presence is detected, in degrees. (default: 100.0)
* `/archetypes config shyViewingAngle` The viewing cone angle for Shy where direct looking is detected, in degrees. (default: 12.5)
* `/archetypes config skiddishAllyTeamedWithRogue` Whether Skiddish counts someone without a team as an ally when you are on a team. (default: false)
* `/archetypes config skiddishAllyUnteamedWithRogue` Whether Skiddish counts someone without a team as an ally when you don't have a team. (default: false)
* `/archetypes config skiddishAllyUnteamedWithTeamed` Whether Skiddish counts someone on a team as an ally when you don't have a team. (default: false)
* `/archetypes config skiddishRange` The radius where nearby threats trigger Skiddish, in blocks. (default: 16.0)
* `/archetypes config skiddishSpeed` The speed modifier granted by Skiddish. (default: 0.15)
* `/archetypes config skiddishWeakness` The weakness modifier applied by Skiddish. (default: 0.15)
* `/archetypes config slipperyDamageModifier` The modifier multiplied against damage to those in water with Slippery (default: 0.9)
* `/archetypes config slowFallerTriggerSpeed` The minimum downwards speed to trigger the Slow Faller ability in blocks per tick. (default: 0.3)
* `/archetypes config slowHitterReduction` The fraction of attack speed removed by Slow Hitter, from 0 to 1, so 0.25 is -25%. (default: 0.2)
* `/archetypes config slowHoverFlightCooldown` The cooldown between uses of Slow Hover Flight, in ticks. (default: 100)
* `/archetypes config slowHoverFlightDuration` The max duration of Slow Hover Flight, in ticks. (default: 12000)
* `/archetypes config slowHoverFlightRecoveryTime` The recovery time before Slow Hover Flight can be regained, in seconds per second. (default: 0.15)
* `/archetypes config slowHoverFlightSpeed` The movement speed modifier while in Slow Hover Flight. (default: 0.015)
* `/archetypes config slowMinerReduction` The fraction of mining speed removed by Slow Miner, from 0 to 1, so 0.25 is -25%. (default: 0.3)
* `/archetypes config sluggishReduction` The fraction of movement speed removed by Sluggish, from 0 to 1, so 0.25 is -25%. (default: 0.2)
* `/archetypes config smiteVulnerableModifier` The damage added per level of Smite to attacks against those with Smite Vulnerable. (default: 2.5)
* `/archetypes config sneakySpeedBoost` The additional speed modifier added when sneaking to those with Sneaky. (default: 0.5)
* `/archetypes config snowballDamage` The extra damage snowballs and ice balls do to those with Damaged by Cold. (default: 3.0)
* `/archetypes config snowBlastCooldown` The cooldown of Snow Blast, in ticks. (default: 500)
* `/archetypes config snowBlastDamage` The damage dealt by Snow Blast. (default: 4.0)
* `/archetypes config snowBlastRange` The effective range of Snow Blast, in blocks. (default: 5.0)
* `/archetypes config snowBlastSlownessDuration` The duration of the Slowness effect applied by Snow Blast, in ticks. (default: 100)
* `/archetypes config snowBlastSlownessStrength` The level of the slow applied by Snow Blast. Each level removes 15% movement speed. (default: 3)
* `/archetypes config softhitterDamageReduction` The modifier applied against the melee damage dealt by those with Soft Hitter. (default: 0.85)
* `/archetypes config sonicBlastChargeDuration` The charge duration of Sonic Blast, in ticks. (default: 100)
* `/archetypes config sonicBlastCooldown` The cooldown of Sonic Blast, in ticks. (default: 500)
* `/archetypes config sonicBlastDamage` The damage dealt by Sonic Blast. (default: 16.0)
* `/archetypes config sonicBlastKnockback` The knockback strength of Sonic Blast. (default: 1.0)
* `/archetypes config sonicBlastRange` The range of Sonic Blast, in blocks. (default: 24.0)
* `/archetypes config sonicBlastWidth` The width of Sonic Blast, in blocks. (default: 5.0)
* `/archetypes config speedySpeedBoost` The additional speed modifier added to those with Speedy. (default: 0.25)
* `/archetypes config spiritMountKillCooldown` The cooldown duration of a Centaur's Spirit Mount when it is killed. (default: 8000)
* `/archetypes config spiritMountRegenerationRate` The amount of health a Centaur's Spirit Mount heals every 5 seconds. (default: 1.0)
* `/archetypes config spyglassInvestigateDuration` How long a Player must use a spyglass to reveal a Player's Archetype (in ticks). (default: 150)
* `/archetypes config spyglassRevealAlertsPlayer` Whether Players are alerted when their Archetype is being revealed. (default: false)
* `/archetypes config spyglassRevealsArchetype` Enables using spyglasses to reveal Players' Archetypes. (default: true)
* `/archetypes config startingArchetypeChanges` The number of allowed Archetype changes given to new players. (default: 1)
* `/archetypes config startleMinDamage` The minimum damage needed to be dealt to activate the slowness from Startled. (default: 1.1)
* `/archetypes config stormChargedAttractionRange` The range in blocks within which Storm Charged players draw lightning strikes. (default: 64.0)
* `/archetypes config stormChargedBoltsIgnite` Whether lightning that strikes Storm Charged players can set fires. (default: false)
* `/archetypes config stormChargedShieldDuration` The duration of the absorption granted by Storm Charged for the hearts that lightning would have removed, in ticks. (default: 2400)
* `/archetypes config stormChargedSpeedDuration` The duration of the speed buff granted by Storm Charged, in ticks. (default: 2400)
* `/archetypes config stormChargedSpeedModifier` The extra speed modifier granted by Storm Charged after being struck by lightning. (default: 0.5)
* `/archetypes config stormChargedStrengthDuration` The duration of the strength buff granted by Storm Charged, in ticks. (default: 2400)
* `/archetypes config stormChargedStrengthModifier` The extra damage modifier granted by Storm Charged after being struck by lightning. (default: 0.5)
* `/archetypes config thirdRailSpeedBoost` The extra speed granted by Third Rail while standing on copper. (default: 0.5)
* `/archetypes config thirdRailSpeedBoostOxidation` The extra speed granted by Third Rail while standing on copper when fully oxidized. Scales linearly for lower oxidation. (default: 0.2)
* `/archetypes config thornyReflectionCap` The maximum damage reflected by those with Thorny. (default: 20.0)
* `/archetypes config thornyReflectionModifier` The fraction of health reflected by those with Thorny. (default: 0.33)
* `/archetypes config tongueCooldown` The cooldown of Tongue, in ticks. (default: 100)
* `/archetypes config tongueDamage` The damage dealt by Tongue. (default: 3.0)
* `/archetypes config tongueRange` The maximum range of Tongue, in blocks. (default: 10.0)
* `/archetypes config toughArmoredBonus` The fraction added to armor toughness by Tough Armored, so 0.25 is +25%. (default: 0.5)
* `/archetypes config tuffFoodDurationModifier` The modifier applied to the consume duration of foods for Tuff Eater. (default: 1.0)
* `/archetypes config tuffFoodHealthModifier` The modifier applied to the health regained by Tuff Eater. (default: 1.0)
* `/archetypes config venomousPoisonDuration` The duration of poison applied by Venomous, in ticks. (default: 100)
* `/archetypes config venomousPoisonStrength` The effect level of poison applied by Venomous. (default: 1)
* `/archetypes config vulnerableBonus` The fraction added to damage taken by Vulnerable, so 0.25 is +25%. (default: 0.25)
* `/archetypes config vulnerableInColdVulnerability` The extra damage modifier for those with Vulnerable in Cold in cold biomes. (default: 0.5)
* `/archetypes config vulnerableInWaterVulnerability` The extra damage modifier for those with Vulnerable in Water in water or rain. (default: 0.5)
* `/archetypes config vulnerableWhenDryVulnerability` The extra damage modifier for those with Vulnerable when Dry in hot biomes. (default: 0.5)
* `/archetypes config waxOxidationPauseDuration` The duration that a Wax Shield pauses oxidation, in ticks. (default: 24000)
* `/archetypes config waxShieldConsumeDuration` The duration of consumption for a Wax Shield Honeycomb in ticks. (default: 20)
* `/archetypes config waxShieldDuration` The duration of each Wax Shield in ticks. (default: 300)
* `/archetypes config waxShieldHealth` The amount of absorption HP granted from eating a Honeycomb with Wax Shield. (default: 2.0)
* `/archetypes config waxShieldMaxHealth` The maximum amount of absorption HP granted from eating a Honeycomb with Wax Shield. (default: 20.0)
* `/archetypes config waxShieldOxidationDurationReduction` The multiplier applied to the duration of Wax Shield when fully oxidized. Scales linearly for lower oxidation. (default: 0.5)
* `/archetypes config waxShieldOxidationHealthReduction` The multiplier applied to the absorption granted by Wax Shield when fully oxidized. Scales linearly for lower oxidation. (default: 0.5)
* `/archetypes config weakArmoredReduction` The fraction of armor toughness removed by Weak Armored, from 0 to 1, so 0.25 is -25%. (default: 0.5)
* `/archetypes config weatheredFoodRateDuration` How long each weathered copper food speeds up oxidation, in ticks. Eating more of the same extends it. (default: 800)
* `/archetypes config weatheredFoodRateMultiplier` How many times faster oxidation runs after eating weathered copper. (default: 3.0)
* `/archetypes config weavingWebCooldown` The cooldown between uses of Weaving's Webbing, in ticks. (default: 100)
* `/archetypes config windChargeCooldown` The cooldown duration of the Breeze's volley ability. (default: 200)
* `/archetypes config windriderActivationTime` How long Windrider players must fall or use an aerial ability before the effect begins, in ticks. (default: 10)
* `/archetypes config windriderLevity` The gravity reduction applied to Windrider players once the effect begins, 1.0 is weightless. (default: 0.25)
* `/archetypes config windriderModifier` The extra top speed for those with Windrider once they have been falling or using an aerial ability for a while, applied by reducing air drag. (default: 1.5)
* `/archetypes config witheringEffectDuration` The duration of the wither effect applied by those with Withering in ticks. (default: 150)

## Permission Nodes
This mod uses Fabric API's permission API, so it works with permission mods like LuckPerms. The node names are the same as before Minecraft 26.4, so existing grants keep working. Below are all available permission nodes.

### Player Command Permissions
These permissions default to being available to all players.

| Permission Node | Description |
|----------------|-------------|
| `ancestralarchetypes.abilities` | View abilities of archetypes |
| `ancestralarchetypes.changearchetype` | Open the archetype selection GUI |
| `ancestralarchetypes.items` | Receive ability items for your archetype |
| `ancestralarchetypes.list` | View the list of all archetypes |
| `ancestralarchetypes.setglidercolor` | Set the color of your glider |
| `ancestralarchetypes.sethelmetcolor` | Set the color of your helmet |
| `ancestralarchetypes.sethorsevariant` | Set the variant of your spirit horse |
| `ancestralarchetypes.setmountname` | Set the name of your spirit mount |
| `ancestralarchetypes.toggleoxidationbar` | Toggle the Copper Oxidation boss bar |
| `ancestralarchetypes.togglereminders` | Toggle ability reminder messages |

### Admin Command Permissions
These permissions default to requiring operator level 2 (gamemaster).

| Permission Node | Description |
|----------------|-------------|
| `ancestralarchetypes.addarchetypeability` | Add an ability to an archetype |
| `ancestralarchetypes.addchanges` | Grant archetype change tokens to players |
| `ancestralarchetypes.config.archetype` | View and set per-archetype config overrides (also needs `ancestralarchetypes.config`) |
| `ancestralarchetypes.customarchetype` | Create, edit, delete, reset, export and import archetypes |
| `ancestralarchetypes.customclass` | Create, edit, delete, reset, export and import classes |
| `ancestralarchetypes.disablearchetype` | Disable an archetype |
| `ancestralarchetypes.distribution` | View the distribution of archetypes on the server |
| `ancestralarchetypes.enablearchetype` | Enable an archetype, and see disabled archetypes in the selection GUI |
| `ancestralarchetypes.exportall` | Export the whole archetype setup |
| `ancestralarchetypes.getallplayerarchetypes` | View all players and their archetypes |
| `ancestralarchetypes.getarchetype` | View a specific player's archetype |
| `ancestralarchetypes.getplayersofarchetype` | View all players with a specific archetype |
| `ancestralarchetypes.importall` | Replace the whole archetype setup with an export |
| `ancestralarchetypes.removearchetypeability` | Remove an ability from an archetype |
| `ancestralarchetypes.resetarchetypeabilities` | Reset an archetype's abilities to default |
| `ancestralarchetypes.resetarchetypeconfigs` | Remove per-archetype config overrides |
| `ancestralarchetypes.resetcooldowns` | Reset ability cooldowns for players |
| `ancestralarchetypes.setarchetype` | Set a player's archetype |

### Config Command Permissions
Config command permissions are generated dynamically for each config value. These permissions default to requiring operator level 2 (gamemaster).

| Permission Node | Description |
|----------------|-------------|
| `ancestralarchetypes.config` | List all config values |
| `ancestralarchetypes.config.<name>.get` | Read a specific config value |
| `ancestralarchetypes.config.<name>.set` | Change a specific config value |

For example, the permission nodes for the `biomeDamage` config would be `ancestralarchetypes.config.biomedamage.get` and `ancestralarchetypes.config.biomedamage.set`.

Per-archetype overrides (`/archetypes config <archetype> ...`) sit under the same `config` command, so they need both `ancestralarchetypes.config` and `ancestralarchetypes.config.archetype`.

## Building from Source
Building requires JDK 25.

```bash
./gradlew build
```

The mod jar is written to `build/libs/`.

## Support and Contributing
- Questions and discussion: [Discord](https://discord.gg/dTKPeNEg6r)
- Bug reports and suggestions: [GitHub Issues](https://github.com/borisshoes/AncestralArchetypes/issues)
- Translations are welcome. The language files are in `src/main/resources/data/ancestralarchetypes/lang` and `src/main/resources/assets/ancestralarchetypes/lang`, and both need the same entries.

## Support My Work
Ancestral Archetypes and all of my other mods are free and will stay that way. I make them in my spare time, so if they have been useful to you or your server and you would like to help keep development going, you can chip in at [borisshoes.net/donate](https://borisshoes.net/donate). Supporters get access to special skins in [Arcana Novum](https://modrinth.com/mod/arcana-novum), along with a special role and channel on the [Discord](https://discord.gg/dTKPeNEg6r). Every bit is always appreciated.

## Try My Other Mods!
All server-side Fabric mods — no client installation required.

| | Mod | Description | Links |
|:---:|---|---|---|
| <img src="https://cdn.modrinth.com/data/9J7sCd3t/e6ce366187de25be0efc7ecc736fc27f05452888_96.webp" alt="Arcana Novum" width="64"> | **Arcana Novum** | Minecraft's biggest server-side magic mod: powerful items, multiblock structures, custom bosses and deep lore. | [![GitHub](https://img.shields.io/badge/GitHub-181717?logo=github&logoColor=white)](https://github.com/borisshoes/ArcanaNovum) [![Modrinth](https://img.shields.io/badge/Modrinth-00AF5C?logo=modrinth&logoColor=white)](https://modrinth.com/mod/arcana-novum) [![CurseForge](https://img.shields.io/badge/CurseForge-F16436?logo=curseforge&logoColor=white)](https://www.curseforge.com/minecraft/mc-mods/arcana-novum) |
| <img src="https://cdn.modrinth.com/data/QfXOzeIK/b35cbf33da842f170d0aa562033aaddc2a9ab653_96.webp" alt="Ender Nexus" width="64"> | **Ender Nexus** | Highly configurable /home, /spawn, /warp, /tpa and /rtp commands all in one, and individually disablable. | [![GitHub](https://img.shields.io/badge/GitHub-181717?logo=github&logoColor=white)](https://github.com/borisshoes/EnderNexus/) [![Modrinth](https://img.shields.io/badge/Modrinth-00AF5C?logo=modrinth&logoColor=white)](https://modrinth.com/mod/ender-nexus) [![CurseForge](https://img.shields.io/badge/CurseForge-F16436?logo=curseforge&logoColor=white)](https://www.curseforge.com/minecraft/mc-mods/ender-nexus-fabric-teleports) |
| <img src="https://cdn.modrinth.com/data/Z63eULDV/dae01789d609498b8f1637ab31d8fe20b6108020_96.webp" alt="Fabric Mail" width="64"> | **Fabric Mail** | An in-game virtual mailbox system for sending packages and messages between online and offline players. | [![GitHub](https://img.shields.io/badge/GitHub-181717?logo=github&logoColor=white)](https://github.com/borisshoes/fabric-mail/) [![Modrinth](https://img.shields.io/badge/Modrinth-00AF5C?logo=modrinth&logoColor=white)](https://modrinth.com/mod/fabric-mail) [![CurseForge](https://img.shields.io/badge/CurseForge-F16436?logo=curseforge&logoColor=white)](https://www.curseforge.com/minecraft/mc-mods/fabric-mail) |
| <img src="https://cdn.modrinth.com/data/u40ARaBc/028062616fc2fb729afdbdc697d60f93ff61a918_96.webp" alt="Fabric Trade" width="64"> | **Fabric Trade** | Adds /trade, a secure player-to-player trading interface. | [![GitHub](https://img.shields.io/badge/GitHub-181717?logo=github&logoColor=white)](https://github.com/borisshoes/fabric-trade/) [![Modrinth](https://img.shields.io/badge/Modrinth-00AF5C?logo=modrinth&logoColor=white)](https://modrinth.com/mod/fabric-trade) [![CurseForge](https://img.shields.io/badge/CurseForge-F16436?logo=curseforge&logoColor=white)](https://www.curseforge.com/minecraft/mc-mods/fabric-trade) |
| <img src="https://cdn.modrinth.com/data/WdlqG9Gd/a401b9bf08c33d85c907025d6689c657b5168508_96.webp" alt="Limited AFK" width="64"> | **Limited AFK** | AFK detection and management with configurable kick thresholds for servers. | [![GitHub](https://img.shields.io/badge/GitHub-181717?logo=github&logoColor=white)](https://github.com/borisshoes/LimitedAFK/) [![Modrinth](https://img.shields.io/badge/Modrinth-00AF5C?logo=modrinth&logoColor=white)](https://modrinth.com/mod/limited-afk) [![CurseForge](https://img.shields.io/badge/CurseForge-F16436?logo=curseforge&logoColor=white)](https://www.curseforge.com/minecraft/mc-mods/limited-afk) |
| <img src="https://cdn.modrinth.com/data/klpvLefw/97afbda2e56c3f14e04d0f9e0e1fe99db6bd2f27_96.webp" alt="Links in Chat" width="64"> | **Links in Chat** | Makes URLs posted in chat clickable. | [![GitHub](https://img.shields.io/badge/GitHub-181717?logo=github&logoColor=white)](https://github.com/borisshoes/fabric-linksinchat/) [![Modrinth](https://img.shields.io/badge/Modrinth-00AF5C?logo=modrinth&logoColor=white)](https://modrinth.com/mod/links-in-chat) [![CurseForge](https://img.shields.io/badge/CurseForge-F16436?logo=curseforge&logoColor=white)](https://www.curseforge.com/minecraft/mc-mods/links-in-chat) |

## License
Ancestral Archetypes is licensed under the [Open Software License 3.0](LICENSE).

By using this project in any form, you hereby give your "express assent" for the terms of the license of this project, and acknowledge that I, BorisShoes, have fulfilled my obligation under the license to "make a reasonable effort under the circumstances to obtain the express assent of recipients to the terms of this License."
