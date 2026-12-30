# Changelog

## [0.6.1]

**Beta.** Made with the help of AI (Claude by Anthropic).

**New chart menu in the Create style**
- Wooden window with a paper map, the Chart Anchor in 3D beside it, and a brass bar for the chunk budget.
- Shift-drag picks or removes a whole area; buttons add the 3×3 around the anchor, undo, or clear.
- Chunks pop in, the pointed chunk is highlighted, clicks tick like Create's scroll inputs, a full budget shakes the bar.
- Tooltips say what each chunk and button does; an arrow shows where you are looking.

## [0.6.0]

**Beta.** Made with the help of AI (Claude by Anthropic).

**New block: Chart Anchor**
- Right-click opens a map around the anchor. Click or drag to pick single chunks, in any shape. Closing the map saves.
- Craft it from a Brass Anchor, an Empty Map and a Compass.
- Its own look: a surveyor's table with a tilted map and a spyglass that turns while it loads.
- With Goggles or a Wrench, the outline follows the chosen shape.
- On contraptions and trains the shape moves along (it does not rotate) and the 3×3 around the anchor is always included. Breaking the block forgets the shape.
- Server configs `chartMaxRadius` (default 4, a 9×9 map) and `chartMaxChunks` (default 25).

## [0.5.0]

Made with the help of AI (Claude by Anthropic).

**Named anchors**
- Rename an anchor in an anvil: the name shows in the goggles, the status line and `/brassanchor list`, and stays on the item when you pick it up.

**Server options**
- `offlineGraceMinutes` (default 0): with `requireOwnerOnline`, anchors keep loading this many minutes after their owner left.
- `disabledDimensions` (default empty): anchors load nothing in these dimensions.
- `/brassanchor mine` also shows how many anchors of your per-player limit are in use, if a limit is set.

**Testing**
- New automated test: an anchor on a real Sable ship (assembled, loading, and removed again), run with Sable 2.0.0 and 2.0.7.

## [0.4.0]

Made with the help of AI (Claude by Anthropic).

**See what is loaded**
- Look at an anchor while wearing Engineer's Goggles or holding a Wrench: a frame shows the loaded chunks (brass while loading, grey otherwise). Not shown for anchors on Sable ships.

**Server options (both off by default)**
- `requireOwnerOnline`: standing anchors and anchors on contraptions and trains only load while their owner is online. Anchors on Sable ships are not affected.
- `ownerOnlyChanges`: only the owner and operators can change the radius or use the wrench on an anchor. It does not stop others from mining it.

**Commands and redstone**
- `/brassanchor mine` shows every player their own anchors.
- A comparator reads radius + 1 while the anchor loads, else 0.

**Fixes**
- Anchors waiting for a limit now start when a contraption or train anchor goes away.
- A contraption anchor whose entry had expired registers again.
- A reloaded server config is applied to existing anchors.

**Testing**
- Game tests run with every Create 6.0.x (6.0.0 to 6.0.10). A server boots with Sable 1.0.6, 1.2.2, 2.0.0 and 2.0.7. Sable 1.0.x itself does not start with Create 6.0.10.

## [0.3.0]

Made with the help of AI (Claude by Anthropic).

**Status and goggles**
- Engineer's Goggles tooltip and the sneak right-click status show the chunk count (radius 1 = 3×3 = 9 chunks), the owner's name and whether the anchor is waiting for a limit.
- The owner's name is saved when the anchor is placed. Anchors placed with an older version show no owner until they are placed again.
- The limit status now reads "Waiting: anchor limit reached" instead of "Inactive".

**Owner messages**
- New server config `announceLimitToOwner` (default `true`): when an anchor starts waiting because of a limit, or starts again, its owner gets a message above the hotbar. Only owners who are online get it.

**Admin command**
- `/brassanchor list dimension <dimension>` shows only the anchors in one dimension.
- `/brassanchor list owner <player>` shows only the anchors of one player (online players first, then the server's name cache).
- Plain `/brassanchor list` works as before.

## [0.2.1]

Made with the help of AI (Claude by Anthropic).

**Models without gaps**
- The shaft through the windlass is visible again. It used the transparent part of Create's shaft texture, so you could look through it between the bearings and the drum.
- The chain now runs from the hawse hole up into the drum instead of floating in the air in front of it (two crossed planes like the vanilla chain).
- Ratchet mechanism item: the round faces no longer show small holes at the pixelated edge, and the chain hangs from the wheel instead of floating next to it.
- No gameplay changes; the drum turns exactly as in 0.2.0.

## [0.2.0]

Made with the help of AI (Claude by Anthropic), including code, textures, 3D model and logo. First public release.

**The anchor**
- New block: **Brass Anchor**, keeps chunks loaded and ticking (machines, crops, animals) without a player nearby.
- Right-click to change the radius (1×1 up to 5×5 by default), sneak-right-click for status, redstone turns it off.
- Rides along on Create contraptions and trains and loads the chunks around its current position.
- Sable support: an anchor on a ship keeps the ship loaded (also across restarts) and loads its surroundings.
- Mechanical look: a brass anchor windlass whose chain drum turns while the anchor is active. No glow or particles.
- The Ratchet Mechanism item is now a real 3D model (brass ratchet wheel with shaft, pawl and chain).
- New item **Ratchet Mechanism** (Sequenced Assembly or Mechanical Crafting). The anchor is made by applying it to a Brass Casing or in the crafting table.
- Can be rotated and picked up with the Wrench, faces the player when placed.
- Engineer's Goggles tooltip, `/brassanchor list` admin command, server config with radius and per-dimension limits.
- Anchors that hit the per-dimension limit start automatically once another anchor is removed or switched off.

**Server limits**
- The per-dimension limit now counts every anchor: standing ones, anchors on Create contraptions and trains, and anchors on Sable ships. Before, moving anchors were not counted, so the limit could be bypassed.
- New per-player limit `maxAnchorsPerPlayer` (default 0 = off). The player who places an anchor is saved as its owner. Anchors over a limit wait and start by themselves once there is room again; anchors on contraptions retry every 5 seconds.

**Commands**
- `/brassanchor list` shows standing, ship and moving anchors with dimension, radius and owner. Click the coordinates to get a teleport command.

**Create integration**
- Ponder scene: hold W over the anchor to see how it works (placing, radius, redstone, goggles).

**Compatibility**
- Wider compatibility: works with every Create 6.0.x (from 6.0.0), any NeoForge 21.1 that Create accepts, and every Sable version from 1.0 (before: Sable 2.0.6+ only).
- With Sable older than 2.0 ships are kept loaded through the chunks around them (no restart persistence). If a future Sable version changes its API, only the Sable part switches off instead of crashing the game.
- Create recipes use the recipe format every Create 6.0.x understands.

**Other**
- English mod description in the mod list and English config comments (German kept alongside).
- Releases are uploaded to CurseForge automatically (as "Release") when a version tag is pushed.
- Automatic GameTests on every change: anchor loads and unloads chunks, redstone, per-player limit and queue.

## [0.1.0] - 2026-12-12

- New block: **Brass Anchor**, keeps chunks loaded and ticking (machines, crops, animals) without a player nearby.
- Right-click to change the radius (1×1 up to 5×5 by default), sneak-right-click for status, redstone turns it off.
- Rides along on Create contraptions and trains and loads the chunks around its current position.
- Sable support: an anchor on a ship keeps the ship loaded (also across restarts) and loads its surroundings.
- Made with AI assistance (Claude by Anthropic), including code, textures, 3D model and logo.
- Mechanical look: a brass anchor windlass whose chain drum turns while the anchor is active. No glow or particles.
- The Ratchet Mechanism item is now a real 3D model (brass ratchet wheel with shaft, pawl and chain).
- New item **Ratchet Mechanism** (Sequenced Assembly or Mechanical Crafting). The anchor is made by applying it to a Brass Casing or in the crafting table.
- Can be rotated and picked up with the Wrench, faces the player when placed.
- Engineer's Goggles tooltip, `/brassanchor list` admin command, server config with radius and per-dimension limits.
- Anchors that hit the per-dimension limit start automatically once another anchor is removed or switched off.
