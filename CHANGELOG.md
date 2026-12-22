# Samidare 0.1.8

**Samidare City adds 381 blocks and 7 items.** Build a shopping street from the apartment upstairs to the loading dock out back. The drink machines you already placed now sell drinks, and the escalator to the next floor actually carries you there.

## Added

- Minecraft 26.1 builds for Fabric and NeoForge (Java 25). Trains are static on 26.1.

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

- On Fabric 1.21.1, some modpacks could show missing textures on composite blocks in the inventory and in the world.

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
| 26.1 | 25 | `samidare-0.1.8-neoforge-26.1.jar` | `samidare-0.1.8-fabric-26.1.jar` |
| 1.21.1 | 21 | `samidare-0.1.8-neoforge-1.21.1.jar` | `samidare-0.1.8-fabric-1.21.1.jar` |
| 1.20.4 | 17 | `samidare-0.1.8-neoforge-1.20.4.jar` | `samidare-0.1.8-fabric-1.20.4.jar` |
| 1.20.1 | 17 | `samidare-0.1.8-neoforge-1.20.1.jar` | `samidare-0.1.8-fabric-1.20.1.jar` |

- **26.1:** use NeoForge 26.1.0.19-beta or Fabric Loader 0.20.1 with Fabric API 0.145.1+26.1. These files target 26.1, not 26.1.x. [Fabric source](https://github.com/Yagami-L1ghT/Samidare/tree/fabric-26.1) · [NeoForge source](https://github.com/Yagami-L1ghT/Samidare/tree/neoforge-26.1) · [Updated Fabric 1.21.1 source](https://github.com/Yagami-L1ghT/Samidare/tree/fabric-1.21.1).
- **Materials:** replace the old resource pack with `Samidare-LabPBR-0.1.8.zip` in `resourcepacks/`. Enable it with a LabPBR-compatible shader. This ZIP covers 1.20.1, 1.20.4 and 1.21.1. For Minecraft 26.1 use `Samidare-LabPBR-0.1.8-26.1.zip` instead. Do not mix this texture layout with an older Samidare pack.
- **Trains:** static trains are included in all builds. For driveable trains use NeoForge 1.21.1 with Create 6.0.9, NeoForge 1.20.1 with Create 6.0.8, or Fabric 1.20.1 with Create Fabric 6.0.8.1.
