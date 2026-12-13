# Changelog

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
