# Samidare 0.1.6

**Set a table for two, right down to the spoons.** Place a cream soda, a pudding and a little `07` sign on the same café table. Pick up the spoon without disturbing anything else.

Available for **Fabric and NeoForge on Minecraft 1.20.1, 1.20.4 and 1.21.1**. [Choose your file](#installation)

## Tables and decorations

- Added **15 tables and counters** across six designs: window counters, single-pedestal café tables, low writing desks, art-room worktables, kitchen islands and record cabinets.
- Added **68 tabletop decorations**, including color and material variants. Mix coffee cups, cream sodas, desserts, books, stationery, glass vases, miniature vending machines and model trains on one surface.
- Aim at a free spot and right-click to place a decoration. **Left-click** it to pick up just that piece. **Sneak and right-click with an empty hand** to rotate it in place.
- Open a drawer, turn the pages of a book or change the records on display. Right-click a table number with an empty hand to enter one or two digits. Leading zeroes are kept.
- Item tooltips now identify compatible surfaces and decorations. Existing desks and counters work too. Devices such as desk fans and turntables now sit flush on supported low surfaces.

## Placement preview and settings

- Decorations and supported multiblock structures show a translucent preview. Press **V** by default to rotate it. Red means the placement is blocked. Ordinary blocks do not show a preview.
- Open **`/samidareconfig`** to toggle previews, simplify distant tree crowns and bridge details, set the full-detail distance or reduce detail on distant devices.
- Single-player world owners and server operators can switch copper exchange on or off without restarting. One copper ingot buys 16 Samidare coins when enabled. Switching it off does not affect existing balances.

## Rendering and performance

- Reduced memory use during startup and resource reloads. Inventory models are built as needed, and street models no longer load long lists of unused textures.
- Reduced hidden faces on paving, glass and street trees. Improved rendering of stacked glass, road markings and animated devices. These improvements also apply with distant detail (LOD) turned off.
- Updated the optional LabPBR resource pack for the new furniture and decorations.

## Fixes

- **Fabric 1.21.1:** fixed a model-loading conflict that could turn doors, ATMs, arcade cabinets and kitchen furniture into black-and-purple placeholders both in the world and in the Creative inventory. The fix is built in. No separate patch is needed.
- Fixed unnecessary connection updates at chunk boundaries that could stall the server while nearby chunks were loading. Ramp rails can be removed without breaking the ramp.
- Improved compatibility with EntityCulling for moving parts such as swing seats, rocking rides and claw machine claws.
- Fixed blocked passages between cars on two Shinkansen models.
- Improved turntable artwork loading and MP3 screen rendering. Nearby players can hear supported NetMusic records with a NetEase track ID without each starting playback. Other external audio links still require the listener’s permission.

## Installation

**Back up your world first.** Replace the old JAR with **one** matching file in `mods/` on both the server and all clients. Remove any old Samidare hotfix or model checker. For an existing save, keep the same Minecraft version and loader. Fabric also requires **Fabric API**.

| Minecraft | Java | NeoForge | Fabric |
| --- | --- | --- | --- |
| 1.21.1 | 21 | `samidare-0.1.6-neoforge-1.21.1.jar` | `samidare-0.1.6-fabric-1.21.1.jar` |
| 1.20.4 | 17 | `samidare-0.1.6-neoforge-1.20.4.jar` | `samidare-0.1.6-fabric-1.20.4.jar` |
| 1.20.1 | 17 | `samidare-0.1.6-neoforge-1.20.1.jar` | `samidare-0.1.6-fabric-1.20.1.jar` |

- **Trains:** all builds include static trains. For driveable trains use NeoForge 1.21.1 with Create 6.0.9, NeoForge 1.20.1 with Create 6.0.8, or Fabric 1.20.1 with Create Fabric 6.0.8.1. Fabric 1.21.1 does not include native Create train controls.
- **Music:** vanilla discs work without extra mods. Linked records require a compatible NetMusic build.
- **Materials:** put `Samidare-LabPBR-0.1.6.zip` in `resourcepacks/` and enable it with a LabPBR-compatible shader. The same ZIP works across all six builds.
