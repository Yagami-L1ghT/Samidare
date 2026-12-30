# Samidare 0.1.9 — After School

## Downloads

| Minecraft | Loaders | Java |
| --- | --- | --- |
| 1.20.1 | Forge, NeoForge, Fabric | 17 |
| 1.20.4 | NeoForge, Fabric | 17 |
| 1.21.1 | NeoForge, Fabric | 21 |
| 26.1 | NeoForge, Fabric | 25 |

Use **one** matching build on the client and server. Forge 1.20.1 and NeoForge 1.20.1 are separate downloads. Fabric requires Fabric API. Back up the complete world before upgrading and test a copy first. To roll back, restore the pre-upgrade world and its mod set together. LabPBR is optional and client-side; use the separate pack for 26.1. Verify files with `SHA256SUMS.txt`.

## Added

- Four bicycles: Japanese city, school, electric-assist and family electric-assist. The existing rack now accepts a different bicycle on each side.
- Four motorized two-wheelers: a retro scooter, compact electric scooter, underbone motorcycle and postal delivery motorcycle. All eight are stationary props with seats, not drivable vehicles.
- A mature Yoshino cherry with a spreading crown and staggered branches.
- A shapeless 2×2 recipe for the first flip phone: one **glass block**, one copper ingot, one iron ingot and one redstone dust. Opening the catalog does not require copper exchange.
- **Things to try** on the phone, tablet and laptop. Select the star or press **G** to browse 143 tips, or 145 with the supported Create integration. Follow a tip to its related item.

## Changed

- Updated the optional LabPBR pack for the eight two-wheelers, Yoshino cherry and all three devices. All 2,260 block textures have matching normal and specular maps at their original resolution.
- Stack classroom windows vertically. Right-click a lower pane with an empty hand to toggle the top vent in that column, within reach. Sneak-right-click the office window assembly with an empty hand to cycle between center, outside and inside mounting.
- Reworked the AE86 engine bay, wheels, tire sidewalls, panel lines and right-hand-drive cabin. Refined the three physical devices without replacing the paper-style interface.
- Reduced hidden geometry on rails and façades, repeated collision work and allocations during chunk reconnection. The standard build retains the original texture resolution. These changes do not require LOD.

## Fixed

- Pruning now exposes the neighboring foliage surfaces without replacing the removed block.
- Addressed texture bleeding on selected roof edges, wall-backed tile sampling on Forge and light passing through bicycle shelters.
- Fixed raw item translation keys on NeoForge 26.1. Older office windows without a mount setting load centered.

## Technical notes

- In one fixed Samidare City view with LOD disabled, the last optimization pass removed 13,185 candidate faces compared with the previous development build. A separate 16-chunk refresh benchmark measured median thread allocations of 8,128 bytes versus 565,888 bytes for already connected chunks. These are not whole-game memory or frame-rate claims.
- Tested all nine builds on isolated clients and dedicated servers, including save/reopen tests using 0.1.8 fixtures. A two-client permissions and synchronization test ran on NeoForge 1.21.1. A reconstructed Fabric 1.21.1 mod set passed item and block model scans before and after resource reload.
- One NeoForge 1.21.1 run with Create encountered a bitmap-font upload error after a resource reload. Two repeats, a seven-reload test and a further ten reloads with the final LabPBR pack passed. The cause is unconfirmed. Please include the full client log and mod list if it recurs.

---

# Samidare 0.1.8

**Samidare City adds 381 blocks and 7 items.** Build a shopping street from the apartment upstairs to the loading dock out back. The drink machines you already placed now sell drinks, and the escalator to the next floor actually carries you there.

## Added

- **Homes:** entryway storage, slippers, kitchen cabinets, appliances, a bath controller, bunk beds and a folding futon. The two bunks can be used separately. Fold the futon away in the morning to free up the floor.
- **Offices and high-rises:** two-by-three top-hung windows, curtain wall framing, lobby furniture, workstations, meeting booths and office equipment. Right-click a window with an empty hand to open it, or sneak and right-click to open a connected row.
- **Shopping streets:** covered walkways, shop windows, bakeries, supermarkets, drugstores, bookshops, ramen counters and commercial kitchens. Add a cinema, karaoke rooms, bowling lanes or a twin-screen rhythm cabinet to the next floor.
- **Industry:** workshop machinery, electrical cabinets, pipes, cold-room doors, loading bays and powered roller conveyors. On NeoForge 1.21.1 with Create, connect horizontal belts to both ends at the same height to move items around corners. The rollers can also be placed without Create.
- **Street details:** two new road signs, a curved **Shop Lightbox** and the **AE86**. Open the doors, hood and rear hatch, raise the headlights or take one of four seats. The car is a stationary build, not a driveable vehicle.

## Changed

- Tabletop decorations now rotate in **45° steps**. Adjust the angle with **V** by default, including the handle of a pan on the new single burner.
- Cinema seats share armrests, desks share supports, and adjacent counters and ramen tables join along their edges. Remove the middle section and the remaining ends finish themselves.
- Reworked models, pixel textures and inventory views across kitchens, furniture, schools, public services, roads, signs and railways. Trimmed unused texture space without downscaling the artwork. Updated the optional LabPBR pack to match.

## Fixed

- Connected corridor sinks now run together and keep their continuous rim while water is flowing.
- Twin-tube and ceiling lights respond correctly to manual switching and redstone. The water dispenser now fills bottles at the blue cold-water button.
- Washroom partitions meet stall doors and turn corners. Hurdles no longer have a solid block of collision beneath the bar.
- Corrected backwards inventory icons and restored missing terminal prices for the two menu curtains.

## Try it in game

**Buy a drink.** Check the price with an empty hand, then hold a **Copper Offering Coin** and right-click the button under your selection. Pick up the drink from the bottom hatch. One coin buys mineral water, green tea, oolong tea, soda, a sports drink or canned coffee. A blocked hatch won't take your coin. Samidare Coins are for the building terminal, not the vending machine.

**Ride to the second floor.** Fit a two-block-wide escalator between landings, adding one sloping section per step up. Empty-hand right-click cycles the entire flight through **up → down → stop**. Step on and let go of the movement keys. No Create installation is required.

**Open a ramen shop.** Join Shop Lightboxes across the entrance. Sneak and right-click with an empty hand to edit both lines; right-click normally to switch the whole sign on or off. Inside, hang a turner or ladle from one of three hooks. Each of the four refrigerator doors opens separately, provided there is room in front.

**Serve three bowls.** Fill the **Stock Kettle** with a water bucket, then add raw chicken, pork or beef. Use empty bowls to serve three portions of **Soup Stock**. Drinking the stock gives the bowl back. To carry a place setting, sneak and right-click the exposed rim of a serving tray with an empty hand, then right-click a new surface. The dishes keep their arrangement.

## Installation

**Back up your world first.** Keep your Minecraft version and loader. Replace the previous Samidare JAR with **one** matching file in `mods/` on the server and all clients. Fabric requires **Fabric API**.

| Minecraft | Java | NeoForge | Fabric |
| --- | --- | --- | --- |
| 1.21.1 | 21 | `samidare-0.1.8-neoforge-1.21.1.jar` | `samidare-0.1.8-fabric-1.21.1.jar` |
| 1.20.4 | 17 | `samidare-0.1.8-neoforge-1.20.4.jar` | `samidare-0.1.8-fabric-1.20.4.jar` |
| 1.20.1 | 17 | `samidare-0.1.8-neoforge-1.20.1.jar` | `samidare-0.1.8-fabric-1.20.1.jar` |

- **Materials:** replace the old resource pack with `Samidare-LabPBR-0.1.8.zip` in `resourcepacks/`. Enable it with a LabPBR-compatible shader. All six builds use the same ZIP. Do not mix this texture layout with an older Samidare pack.
- **Trains:** static trains are included in all builds. For driveable trains use NeoForge 1.21.1 with Create 6.0.9, NeoForge 1.20.1 with Create 6.0.8, or Fabric 1.20.1 with Create Fabric 6.0.8.1.

---

# Samidare 0.1.7

**Hang a satchel from a desk, sketch the seating plan on the blackboard, then mark out the courts for sports day.** Samidare 0.1.7 adds **82 blocks** and brings freehand drawing and a new text editor to existing boards.

Available for **Fabric and NeoForge on Minecraft 1.20.1, 1.20.4 and 1.21.1**. [Choose your file](#installation)

## Classrooms, corridors and the gym

- Added sliding classroom doors, transom windows, a teacher’s desk, a wall clock, a corner TV, a PA speaker, air conditioners and a retractable projection screen. Hang a satchel on either side of an existing student desk and leave the top free for books and stationery.
- Build fabric curtains one block at a time. Two panels can meet in the middle and still open independently in opposite directions.
- Added corridor noticeboards, sinks, a water dispenser, motion-activated lights, cleaning supplies, cafeteria fixtures and washroom fittings. Use a glass bottle at a sink or the dispenser’s cold tap to fill it.
- Set up a **3 × 5 table tennis table** with separate paddles and balls. Added folding hoops, bleachers, vaulting boxes, mats, ball carts, equipment lockers and racks, hurdles, goals, nets and track surfaces. The folding hoop and projection screen also respond to redstone.

## Draw your own courts and running tracks

Hold **Court Line** in your main hand and press **V** by default to open the guide. **Shift + scroll** cycles through the tools.

- Right-click two points for a straight line, three for an arc, or a center and a point on the rim for a circle. Copy a straight or curved line into up to eight parallel lanes at a time.
- Adjust line width and snapping. Crossings stay flat, and you can erase one stroke without removing the other. Left-click to step back one point or press **Ctrl+Z** to undo.
- Paint on continuous, level runs of maple sports flooring, gym slabs, red or blue track and cushioned surfacing. Removing one floor block clears only the paint on that block. The original block-by-block tool is still available in the guide.

## Hand-drawn boards, lettering and menu curtains

- Right-click a classroom blackboard, standing board or connected blackboard/whiteboard with an empty hand. Switch between writing and drawing without losing either layer. Freehand drawing includes **15 colors, five brush sizes, undo, redo and clear**. Clearing the drawing leaves the writing alone.
- The editor now previews the finished layout. Long text wraps and scales to fit on boards, so lines no longer disappear after the first few rows. Writing boards accept up to **2,048 characters** and writable menu boards and flat signs up to **512**.
- Supported surfaces offer alignment, letter and line spacing, bold, italic and underline. Choose the game font or one of four bundled display styles: Gothic, Mincho, Handwritten or JPN Pixel. The input field keeps your usual game font. Existing writing is preserved; table numbers still take just one or two digits.
- Added **Ivory and Indigo Menu Noren**. Give each hanging panel a vertical name and an optional price. Leave the prices blank for a simple shop sign. Sneak and right-click to change the mounting position.

## Performance and fixes

- Reduced client memory use when entering a world, reloading resources and browsing large numbers of models. Reduced unnecessary work at chunk borders and around sensor lights.
- Removed unused texture space without downscaling the artwork. Updated the optional LabPBR pack to match the new layout and campus materials.
- Fixed occupied swing seats sometimes staying still in long-running worlds or after a client lost the seat’s occupied state.
- Fixed clipped board text and improved spacing on signs, menus and direction boards. Drawings and text now save together, with a warning if another player changed the board during editing.

## Installation

**Back up your world first.** Keep your Minecraft version and loader. Replace the previous Samidare JAR with **one** matching file in `mods/` on the server and all clients. Fabric requires **Fabric API**.

| Minecraft | Java | NeoForge | Fabric |
| --- | --- | --- | --- |
| 1.21.1 | 21 | `samidare-0.1.7-neoforge-1.21.1.jar` | `samidare-0.1.7-fabric-1.21.1.jar` |
| 1.20.4 | 17 | `samidare-0.1.7-neoforge-1.20.4.jar` | `samidare-0.1.7-fabric-1.20.4.jar` |
| 1.20.1 | 17 | `samidare-0.1.7-neoforge-1.20.1.jar` | `samidare-0.1.7-fabric-1.20.1.jar` |

- **Materials:** replace the old resource pack with `Samidare-LabPBR-0.1.7.zip` in `resourcepacks/`. Enable it with a LabPBR-compatible shader. All six builds use the same ZIP. Do not mix this texture layout with an older Samidare pack.
- **Trains:** static trains are included in all builds. For driveable trains use NeoForge 1.21.1 with Create 6.0.9, NeoForge 1.20.1 with Create 6.0.8, or Fabric 1.20.1 with Create Fabric 6.0.8.1.

---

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
