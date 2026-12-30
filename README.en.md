<p align="center">
  <img src="src/readme/streetscape-cover.webp" width="720" alt="A Samidare street with a convenience store, restaurant, glass shelter, and pedestrian signal">
</p>

<h1 align="center">Samidare · 五月雨</h1>

<p align="center">
  <a href="README.md">简体中文</a> · <strong>English</strong> · <a href="README.ja.md">日本語</a>
</p>

<p align="center">
  <strong>Minecraft Java 1.20.1</strong> &nbsp;·&nbsp; <strong>Fabric</strong> &nbsp;·&nbsp; Java 17 &nbsp;·&nbsp; <code>samidare</code>
</p>

Samidare is a Creative-mode building mod for **modern Japanese neighborhoods**. Build a row of shops from concrete, curtain walls, and roof tiles. Lay out an intersection with tactile paving, curbs, and traffic lights. Outfit the shops and tram stops with their own fixtures, signs, and interiors.

**[Download Samidare](https://github.com/Yagami-L1ghT/Samidare/releases/latest)** · **[In-game views](#in-game-views)** · **[Blocks and scenes](#what-you-can-build)** · **[Placement and controls](#placement-and-controls)** · **[Install and build](#install-and-build)**

## 0.1.9 · After School

Park two bicycles at one rack, prune a mature Yoshino cherry or open a classroom vent from the pane below. Four bicycles and four motorized two-wheelers are stationary props with seats. Craft a flip phone with a glass block, a copper ingot, an iron ingot and redstone dust. Select the star or press **G** to browse **143 tips** (145 with supported Create integration).

[Changelog](CHANGELOG.md) · [Download 0.1.9](https://github.com/Yagami-L1ghT/Samidare/releases/tag/v0.1.9) · Back up your world first. Forge and NeoForge 1.20.1 have separate builds. Use the dedicated LabPBR pack for 26.1.

## In-game views

<table>
  <tr>
    <td width="50%"><img src="src/readme/street-fixtures.webp" alt="Red and blue vending machines, a postbox, and recycling bins"></td>
    <td width="50%"><img src="src/readme/facade-and-paving.webp" alt="Exposed concrete facade and several paving finishes"></td>
  </tr>
  <tr>
    <td><strong>Sidewalk fixtures</strong><br>Vending machines, a red postbox, recycling bins, and small-format pavers.</td>
    <td><strong>Facades and paving</strong><br>Exposed concrete, glazing, and adjacent surfaces with different finishes.</td>
  </tr>
</table>

<details>
<summary><strong>Show the LabPBR floor and block galleries</strong></summary>

![Rows of wood, stone, and metal flooring samples](src/readme/pbr-floor-gallery.webp)

![A gallery of lights, furniture, street fixtures, and vehicles](src/readme/pbr-block-gallery.webp)

These two screenshots use an optional LabPBR resource pack and shaders to show the materials on tiled surfaces and individual models. The base mod runs on Fabric + Fabric API.

</details>

## What you can build

| Scene | Blocks and details |
| --- | --- |
| **Streets and intersections** | Asphalt, curbs, drains, directional and warning tactile paving, streetlights, traffic signs, vehicle and pedestrian signals, and push buttons. Add postboxes, vending machines, phone booths, and recycling bins along the sidewalk. |
| **Convenience stores and restaurants** | Modular fascia, paired automatic doors, storefront glazing, checkout counters, drink coolers, hot-food cases, oden counters, stocked shelves, and restaurant seating. |
| **Homes and apartments** | Genkan entries, tatami, fusuma partitions, closets, tokonoma alcoves, mailboxes, and editable nameplates, with kitchen and bathroom fixtures, refrigerators, and outdoor AC units. |
| **Structures and exteriors** | Exposed concrete columns, beams, and walls, curtain walls, roof tiles, louvers, sills, drainage fittings, and AC supports. Stone, tile, and timber collections include trim and other matching pieces. |
| **Schools, clinics, and civic spaces** | School gates, desks and chairs, editable classroom boards, clinic seating, notice boards, public information displays, benches, and sports fencing. |
| **Tram stops and station plazas** | Grooved rails, raised ballast track, platform paving, freestanding and hanging station signs, shelters, ticket gates, static train sets, bogeys, and carbody components. |
| **Parks, gardens, and shrines** | Modular planters, tree pits and supports, vines, and multiblock landscape trees. Mix fallen petals and leaves along paths, and build shrine approaches with small or large torii in vermilion and stone. |
| **Construction sites and Heisei Futurism** | Green or orange-and-black construction mesh with matching corners and braces. The Heisei Futurism tab includes aurora panes, jelly glass, aquariums, jellyfish lamps, and polished flooring. |

<details>
<summary><strong>Browse all 18 Creative tabs</strong></summary>

Each English tab starts with “Samidare - ”.

| Use | Tabs |
| --- | --- |
| Building and finishing | Building Materials, Structure and Exterior, Interior Finishes, Lighting and Electrical |
| Shops and homes | Commerce, Housing, Furniture, Kitchen and Bath |
| Transport and streets | Roads and Traffic, Trams, Municipal, Signage |
| Public spaces and equipment | Schools, Medical and Public Safety, Parks and Sports, Electronics |
| Construction and themed builds | Industry and Works, Heisei Futurism |

</details>

### Build a corner convenience store

1. Pick asphalt, curbs, and tactile blocks from Roads and Traffic. Run directional paving along the sidewalk and put warning tiles at crossings and platform edges.
2. Place two convenience-store automatic doors side by side facing the same way and extend the storefront glazing on either side. Mount fascia against the wall, then extend it horizontally or stack rows for a taller sign band.
3. Arrange the checkout, stocked shelves, and coolers inside. Add a vending machine and recycling bins by the sidewalk, and finish the wall with an outdoor AC unit, brackets, and pipework.

## Placement and controls

Find Samidare blocks in the **Creative inventory** under tabs beginning with “Samidare - ”. Items for multi-block objects, such as a standing board or a large door, place the whole object when there is enough room.

| Fixture | How to use it |
| --- | --- |
| **Station signs and boards** | Right-click with an empty hand to edit. A station sign has five fields for kana, kanji, romanization, and the neighboring stations on the left and right. |
| **Nameplates, storefront signs, and displays** | Edit text on nameplates and toggle lighting on supported signs. Assemble Shibuya display panels into a full rectangle that can wrap around an outside corner. Sneak and right-click with an empty hand to import a PNG or JPEG up to **2 MiB**. Set the pixel density and illumination, then choose stretch, fill, or original aspect ratio. |
| **Traffic signs and signal equipment** | Sneak and right-click a hanging sign with an empty hand to cycle four mounting depths. Place it directly against the side of a signal pole or streetlight pole to mount it there. Signal controllers, push buttons, and pedestrian heads share the signal pole profile. |
| **Trains and level crossings** | Pick a train placer from the Samidare Trams tab. Face along the train's length and right-click open ground or straight, level track. Crossing lights and barriers run in a synchronized cycle by default. Sneak and right-click with an empty hand to switch to redstone control. Right-click ticket gates with an empty hand to open or close them. |
| **Shop and household fixtures** | Convenience-store automatic doors open as you approach. Sneak and right-click with an empty hand to change a vending machine’s color or switch an outdoor AC fan. Other appliances have controls suited to their fixtures. |
| **Furniture and street fixtures** | Sit on supported seats. Openable trash cans have closed, open-empty, and open-filled appearances. |

## Install and build

### Install the mod

1. Install **Minecraft Java 1.20.1**, **Java 17** and **Fabric Loader 0.18.4 + Fabric API 0.92.13+1.20.1**.
2. Put `samidare-0.1.9-fabric-1.20.1.jar` in `mods/`. For multiplayer, install the same build on the server and all clients.
3. Enter Creative mode and open a Samidare tab in the inventory. Install **Create Fabric 6.0.8.1** only if you want to assemble and drive trains.

### Run trains with Create

Use the train placer on straight Create track. Link the station to the track segment immediately ahead of the first bogey, with the assembly direction pointing toward the rear of the train. Assemble at the station. Passenger doors follow each station's door-side setting when the train is stopped and close when it departs. Cab doors remain manually operated.

The Series 0 and N700S train placers include their matching driving consoles. Once the train is assembled, right-click the console with an empty hand to take control. On an existing train, fit the matching console in front of the driver's seat with its control panel facing the seat.

### LabPBR materials

Enable the matching LabPBR ZIP from `resourcepacks/` and turn on material reflections in a LabPBR-capable shader pack. The painted body, roof, windshield, lamp lenses, metal trim, and rubber seals use distinct roughness and reflectance.

### Build from GitHub

Install JDK 21 (Gradle) + JDK 17 (Minecraft), check out `fabric-1.20.1`, and run the wrapper from the repository root:

```powershell
.\gradlew.bat build
```

```bash
./gradlew build
```

The release file is `build/libs/samidare-0.1.9-fabric-1.20.1.jar`. Use `runClient` for the development client.

| Path | Contents |
| --- | --- |
| `src/main/java` | Block behavior, interaction, and rendering |
| `src/main/resources` | Hand-authored runtime models, textures, structures, and the mod icon |
| `src/generated/resources` | Generated blockstates, derived models, item models, translations, and loot tables |
| `gradle/wrapper` | Gradle Wrapper pinned to the project’s build version |

## Author and license

Samidare is created and maintained by **Yagami-L1ghT**. Original code is licensed under **MIT** and original game assets under **CC BY-NC-ND 4.0**.

[Code license](LICENSE) · [Asset license](src/main/resources/META-INF/SAMIDARE-ASSETS.txt) · [Report an issue](https://github.com/Yagami-L1ghT/Samidare/issues)
