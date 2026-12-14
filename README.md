# Doors Dimension
Minecraft 1.21.1 / NeoForge 21.1.209 / Java 21. Experimental development source.

## Dependencies
Install Dynamic Dimensions AR Edition 0.9.1 for NeoForge 1.21.1 and its required Bad Packets 0.8.2 on client and server. The runtime world adapter uses the DynamicDimensionRegistry load API and never calls the destructive create API.

## Ritual layout
D = enriched gold dust, B = vanilla beacon, . = empty. Same level, solid blocks beneath. No beacon pyramid required.
```
..DDDDD..
.D..D..D.
D..DDD..D
D.D.D.D.D
DDDDBDDDD
D.D.D.D.D
D..DDD..D
.D..D..D.
..DDDDD..
```
Craft dust using four gold nuggets around redstone (8 output). Craft a linking node from two paper, an ink sac, and a feather. Right-click a valid beacon to enter a new or existing name, then right-click an active beacon with a node to attune it. Right-click the note in air to edit its code. Apply identical attuned nodes to two doors, at least one in that realm. Shift-left-click a paired door to open or close the magical passage, then walk through. Ordinary clicks, block identity, and redstone stay vanilla.

## Prototype caveats
No in-game tests yet. Magical openings currently use the ordinary open-door appearance, rather than a black portal surface. Player traversal only. Name is the recovery credential; don't share private names. Dust and note temporarily reuse vanilla textures. Voidstone regenerates via random ticks within its 10 original layers. Runtime world restoration, lighting mixins, portal collision and dedicated-server behavior must be verified before using an important save. First anchor defines coordinate origin; external hubs use 20x X/Z offsets, and may move a few blocks to avoid overwriting builds. Independent realms use normal world bounds. No permanent forced chunk loading.

## 0.2.0 visuals
- Shift-punch a normal linked door to show a two-sided vertical End Gateway plane. Existing door controls and registry data remain unchanged.
- Ritual entrances are permanently active, nonphysical 1x2 planes centered in the block. Existing complete ritual links convert their old oak doors when approached, preserving saved destinations.
- Empty-hand right-click a dust tile toward an edge or corner to toggle that connection. Click its center to clear all arms (or turn them all on if empty). Shift-right-click to restore automatic connections. Ritual validation still checks dust positions only. Models use gold on every face and sit slightly above the floor.
- Runtime dependency updated to Dynamic Dimensions AR Edition 0.9.1+75e1622e-dirty (CurseForge file 7707789).
- Back up old saves before migration; missing endpoints from previously destroyed anchor doors cannot be reconstructed automatically. Rendering compatibility with shader mods is not yet tested.

## 0.2.2
- Destroying an anchor beacon removes both permanent portal planes owned by that beacon, including the counterpart in another dimension. The named realm, builds, other anchors and ordinary coded links remain intact. Loaded anchor positions are validated against actual block state each server tick; old orphan ritual links are pruned automatically. Unloaded beacon chunks are not force-loaded for validation. Rebuild and name an anchor as before to reconnect.
- New custom 16x16 glowstone-style golden dust inventory sprite with scattered red flecks; placed dust is unchanged.

Use 0.2.2 or newer rather than the intermediate 0.2.1 build, which had an anchor-key parsing defect.

## 0.3.0 anchor rules and regeneration
- Breaking a beacon or removing any required dust position invalidates that anchor and removes its two permanent portals. Cosmetic connections still do not affect validity.
- At least one active ritual must anchor a realm for any of its coded doors to work. Losing all anchors closes active portals and disables new links; saved worlds and ordinary link records are preserved, and restoring an anchor restores access. If trapped, another player can restore a named external anchor, or a player with materials can build an internal anchor.
- Right-click a completed ritual inside a Doors Dimension to bind it automatically to that exact realm, without a name prompt or permanent portal. It can attune notes normally. Other valid anchors keep a realm active.
- Destroying either half of a coded door clears its endpoint and closes the paired portal. The surviving endpoint can be reused with the same code. Actual loaded block states are checked, including explosion and support removal; unloaded endpoints are checked once loaded.
- Voidstone uses vanilla scheduled block ticks on exposed horizontal faces, with a 300-tick (~15 seconds at 20 TPS) interval per propagation step. Existing gaps may initially wait for vanilla random ticks to discover them. It never fills diagonally, vertically, outside the original ten layers, or through placed blocks. No forced chunk loading or entire terrain scans.

## 0.3.1 manual runes
Placed gold dust now starts as an isolated dot, never auto-connects and uses original flat transparent gold-colored redstone-style pixel textures, including eight directions. With an empty hand right-click the edge/corner of a tile to toggle an arm; a neighboring dust tile gets the reciprocal arm when present. Center click or shift-right-click clears the tile's arms. Existing saved connections stay as they were. Ritual still validates the 44 required dust positions, not cosmetic arms. Inventory sprite unchanged.

## 0.3.2 node and ritual visuals
- Blank linking nodes have a parchment, ink and feather sprite; writing any code adds ink scribbles. Attunement adds the normal enchantment glint whether written or blank. Inventory tooltips show code and realm name. Previously crafted notes refresh visual metadata when carried; existing custom names remain untouched.
- Dust still starts as a dot. Placing the final dust or placing the beacon in an otherwise complete 44-dust ritual automatically draws the exact octagon, diamond and four spokes without unwanted diagonal branches. Shift-right-click the completed beacon with an empty hand to redraw existing rituals. Manual edits remain cosmetic.
- Diagonal dust arms are two pixel lanes wider. Cardinal arms and inventory dust texture are unchanged. No added dependencies.

## 0.4.0 Lich Key
- Craft with four netherite ingots and one beacon (middle row N N B; bottom row N N empty). Golden sideways skull-key sprite; bound keys glint and show realm name and destination coordinates.
- Right-click an unlinked door inside an anchored Doors Dimension to bind or rebind the reusable key. The door is reserved for this key and cannot be used as a normal coded link. Destroying the door invalidates the binding; the key can be rebound.
- Sneak + right-click air to create a two-sided, nonphysical escape portal one or two blocks ahead, if unobstructed. The first player to use it teleports beside the bound door, consuming the portal, not the key. It disappears after 15 seconds if unused. One active portal per key and summoner; no persistent source endpoint. Portal is available in any dimension where placement is permitted, including its own realm.
- Losing all anchors disables the key and closes its active portal; restoring an anchor restores intact bindings. Bindings survive restarts, active escape portals do not. No additional dependencies. Player traversal only.

## 0.4.1 portal reliability
- Key reactivation clears its previous portal before choosing a placement, and expiry uses the server-wide overworld clock. No item use limit or traversal cooldown blocks a fresh key portal. Collision-free space (including non-solid vegetation) can be used; blocked space remains disallowed. Key binding is unchanged.
- Ordinary linked doors close their source door and consume the magical portal immediately on traversal. The physical destination door opens without activating a return portal. A fresh shift-punch is required for another traversal. Permanent anchor gateways stay permanent. Lich Key arrivals also open their physical destination door.
- Netherite-colored skull key sprite at a new resource path. CI checks the packaged model and PNG structure, CRC and decompression before publishing.

## 0.5.0 keys, locks and physical nodes
- Right-click air or a block to summon an escape portal in clear space ahead, regardless of look pitch. An unbound key right-clicks an unused door inside an anchored realm to bind; sneak-right-click an unused realm door to rebind an existing key.
- Left-click a linked door with a bound Lich Key to toggle a lock on the entire pair, or a reserved key door to lock that endpoint. Only the exact locking key can unlock it; both ends are blocked from magical activation. The server sends lock visuals only to the player holding that exact key, and the client draws the glint when targeting the door. Normal physical door use is unchanged.
- Destroyed/despawned dropped key entities invalidate their binding and release their locks. Offline inventories and unloaded containers do not count as destroyed. Arbitrary mod/command deletion of inventory stacks is not globally tracked; breaking the key's bound door also releases its locks.
- Linking Nodes are consumed on attachment and serialized with full item components. One per door, two matching codes/realm to pair. Breaking a door drops its attached node; 0.5.1 removes the sneak-right-click retrieval shortcut. Existing legacy links migrate to attached nodes once, so old reusable inventory copies are not removed.

## 0.5.1 natural doorway traversal
- Nodes can only be recovered by destroying their attached door. Sneak-right-click is no longer intercepted and the node remains hidden.
- Temporary magical gateways are still consumed immediately on traversal, but the physical source and destination doors remain open for 100 server ticks (~5 seconds) before closing. Lich Key arrival doors use the same timer. Reopening a magical gateway cancels its pending physical close; ordinary redstone-powered doors are not forcibly closed. Pending timers are kept in the save state and overdue unloaded doors close when loaded again.
- Arrival yaw points away from the actual exit side of the destination doorway (including the opposite-side fallback if the preferred exit is obstructed). Pitch is retained; permanent anchor planes also align arrival yaw, but stay open. No new dependencies.

## 0.5.2 final polish
- Fixed diagonal gold dust pinches at tile corners and central dot joins. All four diagonal sprites now use extended transparent canvases at the original pixel scale, with exactly one owner for each shared seam pixel. Straight lines, dust color, ritual layout and all gameplay mechanics remain unchanged.
