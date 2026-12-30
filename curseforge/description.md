# Create: Brass Anchor

> **AI disclosure:** This mod was created with the help of AI (Claude by Anthropic). The code, textures, 3D model, logo and this description were generated with AI assistance.

**A lightweight chunk loader for Create that keeps your factories, farms and animals running, even on moving trains and Sable ships.**

![Brass Anchor](https://raw.githubusercontent.com/Blaublue1303/brass_anchor_create/main/curseforge/logo.png)

![Model](https://raw.githubusercontent.com/Blaublue1303/brass_anchor_create/main/curseforge/model-preview.png)

## Features

- **One block, fully ticking chunks.** Loaded chunks stay in the simulation: Create machines, furnaces, crops (random ticks) and **animals and other entities keep ticking**, even with no player nearby.
- **Adjustable radius.** Right-click to cycle from 1×1 up to 5×5 chunks (configurable up to 17×17). Sneak + right-click shows the status.
- **Redstone off switch.** A redstone signal releases the chunks, so farms only run when you want them to.
- **Create contraptions and trains.** Put an anchor on a bearing, piston, minecart contraption or train and the loaded area follows it. The next chunk is loaded before the contraption arrives.
- **Sable ships (optional).** An anchor on a Sable ship (e.g. Create: Aeronautics) keeps the ship loaded and loads the surroundings in the chosen radius. With Sable 2.0+ it uses Sable's own ticket system, so the ship also stays loaded across server restarts. Older Sable versions work too.
- **Engineer's Goggles** show status and loading area. With Goggles or a Wrench, a frame shows the loaded chunks in the world.
- **Named anchors:** rename one in an anvil to tell them apart in goggles and lists.
- **More server options:** grace time for offline owners and dimensions where anchors are disabled.
- **Comparator output** and `/brassanchor mine` for every player.
- **Server options:** load only while the owner is online; only the owner may change an anchor (both off by default).
- **Wrench support:** rotate it, or sneak-wrench to pick it up.
- **Admin tools.** `/brassanchor list` shows every anchor (standing, on ships, on contraptions) with its owner; click the coordinates to teleport. Server config for maximum radius, a per-dimension limit that counts all anchors, and an optional per-player limit.
- **Ponder scene.** Hold W over the anchor to see how it works, like any Create block.

## Chart Anchor

A second block for areas that are not a rectangle. Right-click opens a map around the anchor: click or drag to pick single chunks, closing the map saves. Shapeless recipe: Brass Anchor, Empty Map, Compass. Server configs `chartMaxRadius` (4) and `chartMaxChunks` (25).

## Why it is light on performance

- A placed anchor **never ticks**. It registers NeoForge chunk tickets once when placed or changed and removes them when broken.
- Ticket changes are applied **as a diff**: only chunks that actually enter or leave the area are touched.
- Moving anchors only update when they **cross a chunk border**.
- No natural mob spawning in anchored chunks (vanilla only spawns near players), so no mob pile-ups.
- Orphaned tickets (e.g. after a crash) are cleaned up on world load.

## Looks

The anchor is a small **brass anchor windlass**: a brass-casing housing with a chain drum, ratchet wheels on a Create shaft, a pawl and a brake lever. While it loads chunks the drum slowly turns. Switched off by redstone, the brake lever flips forward and the drum stops. No glow, no particles.

## Crafting

First you need a **Ratchet Mechanism**, made in one of two ways:

1. **Sequenced Assembly** (cheap): start with a Precision Mechanism, then 2 loops of: deploy a Cogwheel, deploy a Chain, press.
2. **Mechanical Crafting** (no assembly line, more expensive): Precision Mechanism in the middle, surrounded by Chains, Brass Sheets, Cogwheels and an Iron Nugget (check JEI/EMI for the pattern).

Then the Brass Anchor itself:

1. **Item Application:** use the Ratchet Mechanism on a Brass Casing (right-click or Deployer).
2. **Crafting Table:**

| | | |
|---|---|---|
| Brass Sheet | Chain | Brass Sheet |
| Shaft | Ratchet Mechanism | Shaft |
| Brass Sheet | Brass Casing | Brass Sheet |

## Requirements

- Minecraft 1.21.1, NeoForge 21.1 (any version your Create accepts)
- [Create](https://www.curseforge.com/minecraft/mc-mods/create) 6.0.0 or newer within 6.0.x (required)
- [Sable](https://www.curseforge.com/minecraft/mc-mods/sable) any version from 1.0 (optional). With Sable 2.0 or newer ships also stay loaded across server restarts.

Install on both client and server.

Note: Sable 1.0.x itself does not start with Create 6.0.10 (use Create 6.0.9), and Sable 2.0.x needs NeoForge 21.1.228+.

## Good to know

- Anchors on contraptions and trains always load at least a 3×3 area, so the next chunk is ready before the contraption gets there.
- An anchor over a limit shows "Waiting: anchor limit reached" and starts by itself once another anchor is removed or switched off.

## Links

- Source code and issues: https://github.com/Blaublue1303/brass_anchor_create
- License: MIT
- Made with AI assistance (Claude by Anthropic): code, textures, 3D model and logo.
