# Samidare 0.1.6 technical notes: Same city, different rendering

**Samidare Rendering Architecture (SRA)** · December 15, 2026 · [简体中文](README.md) · [Player summary](../../../README.en.md#sra) · [Download 0.1.6](https://github.com/Yagami-L1ghT/Samidare/releases/tag/v0.1.6)

After 0.1.5 shipped, we had a puzzling question to answer. **How could Samidare slow the game down before a player had even seen one of our blocks?**

We gave the client a 3 GiB Java heap and joined an empty world. After garbage collection, 0.1.5 was already using 3,047 MiB. The first resource reload (`F3+T`) ran out of memory. In the same world, the 0.1.6 release candidate used 1,704 MiB and completed two consecutive reloads.

Then we took the camera back to the city from our trailer. With Bliss and LabPBR enabled, simplifying distant models took the measured frame rate from 114.62 to 114.78. **That difference is too small to say the game ran more smoothly.**

The first test compared two versions. The second changed one setting within a single version. Together, they tell us where SRA is doing useful work and where we still have work to do.

SRA covers the steps from authoring a model to drawing it in the game. All six Fabric and NeoForge builds of 0.1.6 use it. We want people with ordinary hardware to walk through a city built from thousands of detailed blocks with shaders on. Are we there yet? No.

[Architecture](#architecture) · [Memory](#memory) · [Static models](#geometry) · [R2 district](#r2) · [Devices](#devices) · [Compatibility](#compatibility) · [Shaders](#shaders) · [Next steps](#next) · [Data and source](#evidence)

---

<a name="progress"></a>

## 1. Where SRA stands

**We’d put engineering maturity at roughly 80 out of 100.** Most of the work we set out to do in the first three stages (P0–P2) has shipped, especially model loading, section-level detail management and compatibility fallbacks. The hard part now is finding out what actually takes time in each frame of a real city.

<details>
<summary>Our assessment in 13 areas (subjective scores out of 100, not pass rates, coverage or speedups)</summary>

| Area | Score | What it means |
|---|---:|---|
| Architecture | 95 | Responsibilities, data flow, lifetimes and fallback paths are defined. |
| Loading and memory | 90 | The clearest measured gain so far. |
| Model analysis | 95 | The entire block registry and all its states have been classified. |
| Static geometry | 75 | Automated checks and rules for specific model families are in use. |
| Hidden faces | 70 | Some families handle adjacency. Complex joins still need individual checks. |
| LOD infrastructure | 90 | Section scheduling, budgets, distance thresholds and restoration work. |
| LOD content | 35 | Four street trees and ten bridge components have tiered geometry. |
| Dynamic devices | 75 | Several renderers share policies. We don’t have one scheduler for every device. |
| GPU instancing | 60 | A tested, deliberately narrow implementation for rotors. |
| Adaptive budgets | 75 | Heap size, available driver estimates, field of view and rebuild limits affect decisions. |
| Shaders and PBR | 40 | Geometry and material fixes are in place. We haven’t isolated the largest GPU costs. |
| Mod compatibility | 85 | Several real conflicts are fixed; some combinations remain open. |
| Tests and measurement | 85 | Registry scans, in-game comparisons, cache stress tests and save upgrades are covered. |

</details>

We can classify every block and switch selected models between three detail levels. Only 14 block IDs currently have geometry for those levels. **What a scheduler can do and how much work it saves in a particular city are different questions.**

---

<a name="architecture"></a>

## 2. The rule behind the architecture

> **Change how we draw the city, not what’s in it.**

A coffee cup, a pudding and a little `07` sign sit on a café table. One player has a high-end graphics card. The other has an old laptop. They can choose different detail settings, but if one of them picks up the cup, the other should see the pudding and the sign exactly where they left them.

A graphics setting must never decide what the cursor selects, what a player can take, what they collide with or what gets written to disk.

```text
Authoring   Geometry    Mark optional parts, check internal faces and materials
                ↓
Client      Visibility  Decide which parts may be visible
            Detail      Choose full, medium or distant geometry
            Cache       Reuse geometry within a budget
                │
                ├─ Static surfaces → vanilla / Sodium section meshes
                ├─ Moving parts   → Dynamic → ordinary rendering / Instancing
                └─ Far terrain    → sampled by Distant Horizons / Voxy

Across layers   Compatibility  Keep the ordinary path available
                Profiler       Offline analysis and targeted client measurements
```

This is a map of responsibilities. The measurement tools include development utilities. External terrain mods build their own distant views.

We deliberately left terrain meshes, vertex buffers (VBOs) and batching to vanilla or Sodium. There’s no second copy of the street in a parallel terrain renderer. Our contribution is information we have when we design each model:

- A swing seat can move outside its anchor block. Testing just the anchor can hide a seat that’s still in view.
- Two neighboring glass panels may not have matching end caps. Orientation matters.
- A `07` sign can be cached with the rest of the table until its number changes.
- A street tree can lose its smallest shoots in the distance without losing the branches that define its silhouette.

A model author might also know which bottles inside a vending machine could disappear at a distance. That’s an example of what we could do next, not a claim that vending machines have geometry LOD in 0.1.6.

---

<a name="memory"></a>

## 3. The biggest gain came before the first street appeared

The client prepares models before it draws your street. A block can have many possible orientations, connections and part combinations. The old path repeatedly built objects to evaluate the same conditions for those states. You paid that cost even if your world contained none of the furniture.

This explains the pressure we reproduced in an empty world. It doesn’t explain every failed connection or every low frame rate.

### 0.1.5 versus 0.1.6

NeoForge 1.21.1, the same route through an empty world, 3 GiB maximum Java heap, no shaders or Create. The test harness requested garbage collection and verified that a collection actually happened before recording each reading.

| Checkpoint | 0.1.5 | 0.1.6 release candidate |
|---|---:|---:|
| After entering the world | 3,046.90 MiB | **1,704.29 MiB** |
| After moving away and returning | 3,054.96 MiB | **1,715.25 MiB** |
| First `F3+T` | Out of memory | 1,705.72 MiB |
| Second `F3+T` | Not reached | 1,707.92 MiB |
| After visiting every block state | Not reached | 1,981.07 MiB |
| After also visiting every item model | Not reached | 2,000.84 MiB |

**The first reading fell by 1,342.61 MiB, about 1.31 GiB or 44%.** This was also the version that added 83 blocks.

We measured the Java heap of the whole client, not Samidare alone, total process memory or VRAM. The NeoForge 1.21.1 release and candidate differed in seven classes concerning ramps and chunk connections. The client rendering code and model assets were identical. We still label the tested build explicitly. A different pack won’t necessarily save 1.31 GiB.

### What changed?

| Before | In 0.1.6 |
|---|---|
| A new tree of conditions for many individual states | Reuse each selector’s predicate only within the same state definition. Don’t share mutable result caches. |
| Street models retained large JSON trees | Keep the geometry in compact numeric arrays. |
| Inventory display models were prepared before they were needed | Build them on demand. |
| Each street model declared the entire material set | Declare only the texture pages it uses. |
| Repeated checks of identical flooring materials | Share the result. |
| 192 cache slots per floor face | 48 slots. |
| Temporary allocations during model construction | Reuse build buffers and intermediate calculations. |
| Caches could grow with the number of combinations | Set explicit limits based on heap size. |

Consider 480 street models. Each used to declare all 274 material pages, for **131,520 references**. Listing just the pages each one uses brought that down to **1,617**, a **98.77%** reduction. Particle textures are counted separately.

Those were redundant references, not 130,000 image files. The 44% memory result belongs to the combined changes, not this one edit. **None of these improvements requires enabling LOD.**

---

<a name="geometry"></a>

## 4. How much did we scan, and how much did we change?

The baseline registry, without additional Create registrations, broke down as follows:

| Model category | Block IDs |
|---|---:|
| Solid | 2,579 |
| Cutout | 282 |
| Six-directional culling | 209 |
| Translucent | 166 |
| Assembly family | 123 |
| Static and dynamic parts | 90 |
| Data-backed | 6 |
| Non-model or assembly carrier | 2 |
| **Total** | **3,457** |

We also counted **168,864 block states, 3,474 items, 1,646 assembly variants and 3,989 street meshes**. A block ID identifies a type. Orientation, connections and other properties can give that type many different states.

**Every block was classified. We recorded fewer solid or cutout faces for 319 IDs.** A model need not lose a face to benefit from on-demand loading or shared material checks.

### With LOD disabled

For this comparison we kept the 0.1.6 registry fixed and changed only the models under test.

| Layer | Before | After | Faces saved |
|---|---:|---:|---:|
| Solid | 7,305,264 | 7,196,568 | 108,696 |
| Cutout | 580,405 | 569,073 | 11,332 |
| Translucent | 108,802 | 108,946 | −144 |
| **Total** | **7,994,471** | **7,874,587** | **119,884** |

That’s the sum across every possible state. It does **not** mean we removed 119,884 faces from every frame. Repairs to Shinkansen car ends and stand-alone nose sections required putting geometry back. The translucent layer actually gained 144 faces.

If the price of a better-looking spreadsheet is a hole in the end of a train, we’ll take the extra faces.

### A glass corner you can take apart again

| Operation | Faces on the corner |
|---|---:|
| Place the corner by itself | 8 |
| Add matching glass below | 7 |
| Match both above and below | 6 |
| Rotate the glass above so the joint no longer matches | 7 |
| Remove both neighbors | 8 |

The last two steps matter. The end cap has to return as soon as the join stops matching. Once the neighbors are gone, the corner must look the same as when it was first placed. None of this changes its collision shape.

We also checked that surrounded asphalt keeps its top face. Three road markings now use a consistent mipmapped cutout layer across detail changes and resource reloads. Complex walls, furniture and railings still need family-specific checks.

---

<a name="lod"></a>

## 5. Why didn’t working LOD make the whole city cheaper to draw?

### Manage sections, not individual trees every frame

Level of detail (LOD) lets us omit features too small to see at a distance. We track only `16 × 16 × 16` sections that contain participating models. The client maintains a camera snapshot and a rebuild queue. Mesh workers use the selected tier rather than querying the camera or settings directly.

| Rule | NeoForge 1.21.1 implementation |
|---|---|
| Default | Off |
| Tiers | Full, medium and distant |
| Full-detail radius | 32, 48, 64, 96 or 128 blocks; default 64 |
| Margin to prevent rapid switching | 8 blocks |
| Normal rebuild budget | Up to 3 SRA-initiated section rebuild requests per game tick |
| LOD enabled under memory pressure | Up to 1 per tick |
| Narrow field of view | Can extend the full-detail radius |
| Spyglass | Temporarily extends full detail |
| Chunk unload or world change | Drop the chunk’s entries or reset the session |
| No tier information | Keep the full model |
| Turning LOD off | Restore full detail in batches |

Walk away from a tree and one set of fine shoots drops out, followed by another set farther away. On the way back, the threshold has an eight-block margin. Taking a step back and forth at a crossing shouldn’t rebuild the crown every time.

A long teleport queues changes rather than forcing the whole city to rebuild at once. These limits apply to changes SRA requests for LOD, not to the game’s normal updates when you place or break blocks.

### Which models actually have tiers?

Four street trees (oak, birch, camphor and pine) and ten bridge components: footbridge columns and feet, railway crossbeams and seats, overhead line bases, end plates and several plate girder joints and repainted parts. **14 block IDs in all.**

| Across all possible states | Full | Medium | Distant | Reduction at distance |
|---|---:|---:|---:|---:|
| Four street trees | 119,976 | 115,576 | 113,336 | 5.53% |
| Ten bridge components | 5,076 | 4,836 | 3,220 | 36.56% |

Trees are deliberately conservative. We removed small shoots rather than rebuilding the entire canopy. Some parts share geometry between two tiers. Unmarked parts keep their original shape.

<a name="r2"></a>

### Back to the R2 district from our trailer

We read an isolated copy of the region used in the earlier benchmark. First we recomputed the three tiers for all 14 IDs from the released models and checked them against the in-game state scan. Then we weighted them by the states actually present in the save. This was an analysis of the existing region, not another timing run.

| R2 sample | Count |
|---|---:|
| Chunks containing Samidare blocks | 107 |
| Sections containing Samidare blocks | 192 |
| Positions occupied by Samidare blocks | **41,481** |
| Distinct Samidare block IDs | 484 |
| Samidare block entity records | 91 |
| Of those, rotor records | 2 |

| Family | Occupied positions | Positions with fewer faces at the distant tier |
|---|---:|---:|
| Street trees | 6,330 | 614 |
| Bridges | 387 | 387 |
| **Total** | **6,717** | **1,001** |

The trees are multi-block structures. Those 6,330 positions are not 6,330 trees, and most positions contain no optional shoots. Even if the entire region used the distant tier, **only 1,001 of 41,481 positions would lose faces: 2.41%.** That’s a share of occupied positions, not a percentage of all geometry or a frame rate gain.

| Family | All full | All distant | Maximum faces saved |
|---|---:|---:|---:|
| Street trees | 57,815 | 54,575 | 3,240 |
| Bridges | 22,719 | 15,063 | 7,656 |
| **Total** | **80,534** | **69,638** | **10,896** |

A real camera preserves nearby detail and can’t see the whole region. The 10,896 faces are an upper bound for these two families in this sample, not a saving per frame. The scheduler knows when to change tiers. It needs more of the expensive geometry in this particular city to work with.

---

<a name="roofs"></a>

## 6. Why we want to look at roofs next

If we simply ranked models by complexity, we might start with a sacred boulder. But how many boulders are there in a shrine compared with roof tiles?

For a few repeated models we expanded the actual states, orientations and part combinations found in the region. We didn’t multiply the heaviest possible state by the number of blocks.

| Block | Positions | Raw static faces |
|---|---:|---:|
| Shrine roof slope | 112 | 67,728 |
| Shrine eaves | 82 | 50,184 |
| Shrine ridge | 34 | 22,796 |
| Tram platform warning strip | 151 | 33,220 |
| Sports netting | 171 | 19,898 |

**Just 228 positions across the three shrine roof pieces account for 140,708 raw faces.** All the tiered trees and bridge parts in the region add up to 80,534 at full detail.

Neither figure accounts for the camera frustum or occlusion. We can’t conclude that a shrine costs more GPU time than a forest. We can decide where to put the camera next.

| Example from the full registry | Peak faces in a single state |
|---|---:|
| Sacred boulder | 1,888 |
| Refrigerator | 1,576 |
| Several high and low tile ridges | 1,105 |
| Round traffic cone | 932 |
| Stacked coin laundry machine | 892 |
| Shrine roof finial | 778 |
| Shrine roof slope | 744 |
| Shrine ridge | 742 |
| Shrine eaves | 701 |

Here’s the roof experiment we’d like to try:

- **Near:** keep each tile’s thickness, curvature, overlap and finished edges.
- **Medium:** keep the roof profile and the rhythm of the tiles, simplifying small features underneath.
- **Far:** use a simpler surface with the existing materials, keeping the silhouettes of the ridge and eaves.
- **Beyond that:** only investigate a dedicated silhouette model if measurements justify it.

Stand under the eaves and look up. The tiles should look just as good as they do today. That’s a condition for the experiment, not a roof feature shipping in 0.1.6.

---

<a name="devices"></a>

## 7. Moving parts and GPU instancing

### Static bodies and moving parts

Static meshes still get drawn every frame. We try not to rebuild them and submit them separately every frame.

```text
Washing machine
├── Body and metal frame   Static
├── Control panel          Static or state-driven
├── Glass door             State-driven
└── Spinning drum          Animated
```

Putting three cups, two books and a table number on a surface shouldn’t create six block entities with six independent renderers. Tabletop layouts use snapshots and cached geometry. An edit updates the affected layout.

### A shared policy for optional detail

`/samidareconfig` offers independent switches for distant device detail and tree/bridge LOD. Both default to off. With device simplification enabled, `DynamicRenderPolicy` can skip optional work beyond these distances:

| Detail | Distance |
|---|---:|
| Fan blade tips | 32 blocks |
| Small lettering on a school duty roster, keeping the heading | 32 blocks |
| Individual lighting calculations for parts | 40 blocks |
| Record artwork, falling back to the default label | 48 blocks |

Walking away doesn’t pause a record or freeze a machine. Several devices share these rules. This isn’t a central scheduler that assigns a rendering time budget to every device.

### Why was one fan slower with instancing?

Instancing lets identical moving parts share a mesh while carrying their own position, rotation and lighting. Preparing instances costs time too. The current path covers desk, pedestal and wall fans, outdoor AC units and washing machine drums.

We forced both paths for identical wall fans on NeoForge 1.21.1 with Flywheel 1.0.6. Lower is better.

| Wall fans | Ordinary mean callback interval | Instanced mean callback interval |
|---|---:|---:|
| 1 | 1.003 ms | 1.180 ms |
| 8 | 0.765 ms | 0.748 ms |
| 16 | 0.795 ms | 1.002 ms |
| 32 | 1.040 ms | 0.901 ms |
| 96 | 1.402 ms | **0.951 ms** |

Small groups went both ways. These intervals include interference from concurrent mesh work and don’t isolate GPU time spent on rotors. The results at 32 and 96 warrant trying instancing for dense groups, not forcing it for every fan.

- Start at **32** eligible, running devices of the same group, in view and within 64 blocks.
- Stop below **24**. Separate thresholds avoid toggling back and forth.
- Keep normal animation if the environment doesn’t support instancing.

**If Iris or Oculus is installed, this path stays off.** The other five builds use ordinary rendering too. If a pack gives a rotor a sorted translucent layer, it also stays on the ordinary path. The regular renderer gives up a part only when a live instance takes ownership.

With 96 fans and the default policy, instance counts after reload, walking away, returning and removing the fans were `96 → 0 → 96 → 0`. Our R2 city had just two rotor records. Forcing instancing there would be hard to justify.

---

<a name="budget"></a>

## 8. How many ways of setting a table should we cache?

At startup, SRA sets two cache budgets based on the maximum Java heap. These limits count faces, not objects or bytes.

| Maximum Java heap | Masonry faces | Tabletop faces |
|---|---:|---:|
| Up to 3.5 GiB | 18,000 | 36,000 |
| Above 3.5 through 6 GiB | 36,000 | 72,000 |
| Above 6 GiB | 60,000 | 120,000 |

At runtime we monitor heap pressure. Where the driver provides `GL_NVX_gpu_memory_info`, we also sample an estimate of available VRAM at low frequency. An unavailable reading doesn’t count as low memory. Separate entry and recovery thresholds keep brief spikes from repeatedly changing the policy. The mod doesn’t force garbage collection or shrink the player’s chosen near radius.

### Tabletop stress test

With a 3 GiB heap, we built 768 snapshots from two real surfaces, each snapshot containing three decorations, across 100 table numbers. We held strong references to the snapshots during the test.

| Measurement | Result |
|---|---:|
| Faces generated | 245,760 |
| Entries retained in the cache | 112 |
| Faces retained | 35,840 |
| Allowed limit | 36,000 |
| Faces retained after resource reload | 35,840 |

We didn’t place 768 tables on a server. The point was to keep many different layouts alive at once and see if the cache kept growing with them. It stayed within budget before and after a reload.

### Zoom in the release build

In the same client scenario, we changed the field of view, then restored it:

| Test | Normal → zoomed → restored full-detail radius |
|---|---|
| 6 GiB, no pressure detected | 64 → 128 → 64 blocks |
| 3 GiB, pressure detected | 64 → 64 → 64 blocks |

Under pressure, ordinary zoom didn’t add another ring of high-detail models. It didn’t take away the chosen 64 blocks either. The spyglass has a separate temporary extension. We tested VRAM thresholds with controlled inputs rather than deliberately exhausting physical video memory.

**These are resource budgets, not a target-FPS system.** Version 0.1.6 doesn’t automatically adjust quality based on GPU frame time or shader load.

---

<a name="compatibility"></a>

## 9. What we verified with other mods

| Environment | What we observed |
|---|---|
| Sodium | The tested scenes used the existing terrain pipeline. |
| EntityCulling | Specific moving and multi-block parts get protection. We don’t disable culling globally. |
| ModernFix | Checked lazy model loading and resource reloads in the combined test pack. |
| XK Deco | The combination passed our checks, including the affected mimic models. |
| Create Reforged on Fabric 1.21.1 | The model-loading test passed. This build does not include native Create train controls. |
| Create on NeoForge 1.21.1 | Includes conditional Flywheel instancing. Lighting on an entire assembled train still needs confirmation on a live server. |
| Iris | The ordinary rotor renderer remains active. |
| BSL + LabPBR | Ran the fixed-camera comparison below. No consistent LOD speedup established. |
| Mellow + LabPBR | The model scan passed in the combined test environment. |
| Distant Horizons | We saw distant terrain in the sample. Models that depend on additional data still need individual checks. |
| Voxy | The no-shader sample showed distant terrain. Fixed recursive support checks on laptops. |
| Voxy + Bliss | Buildings and vanilla reference markers were missing at some distant viewpoints. Still open. |

### Why did the doors turn black and purple only in one modpack?

A Fabric 1.21.1 player reported black-and-purple doors, ATMs, arcade cabinets and much of the kitchen furniture. A minimal test installation worked. Their regular pack did not. Turning off shaders made no difference. One detail was especially useful: **the same blocks were broken in the Creative inventory.**

A moving part being culled in the world wouldn’t explain the inventory. Logs and a small diagnostic mod led us to model loading. Some models had already turned into `builtin/missing` before Samidare could handle them. The files were there. The renderer was being handed a placeholder.

We didn’t ask the player to remove a particular mod. On Fabric 1.21.1 we moved the private geometry for **974 composite models and 112 fixture models** to `META-INF/samidare/geometry/`. Shared loaders see ordinary model fields. Samidare handles only its own indexed models. If a resource pack replaces the entire model we step aside, and texture-only replacements still work.

In both the ordinary and compatibility test environments, we scanned 3,457 block IDs, 168,864 states and 3,474 items before and after a resource reload with the release build. We found no missing or invalid models and no blank item icons. **Then the original reporter confirmed that their own pack worked again.** That mattered more than one more clean run on our machines. Thank you for gathering logs and trying a diagnostic build, especially with a pack that takes so long to restart.

<details>
<summary>Local Fabric 1.21.1 regression screenshots with Mellow and LabPBR</summary>

![Doors, kitchen furniture, arcade cabinets, an ATM and Creative inventory icons in the local test pack](fabric.jpg)

These images are from our local compatibility test, not the player’s private pack. This result doesn’t establish that any one third-party mod was responsible.

</details>

### Two other ways for something to disappear

**A missing moving part.** A swing’s anchor can be behind a wall while the seat swings into view. We protect assemblies like that individually. With Create, Sodium, EntityCulling and NetMusic together, we verified vertex output for moving parts on a double-sided station clock, swing, seesaw, rocking ride, stacked washer and claw machine. This doesn’t establish that EntityCulling caused every past disappearance.

**Missing distant terrain.** One kind of Voxy sampling view returns the same block at every depth. When a laptop checked the collision shape of the block underneath it, it found another laptop, which asked again. We made the rule explicit: a laptop can’t support another laptop. Stop there. That fixes the recursion that could take down the worker. It doesn’t resolve the separate Voxy + Bliss case where even vanilla reference markers disappeared.

---

<a name="shaders"></a>

## 10. Why didn’t shaders and PBR show a clear gain?

Back to the R2 district. We ran NeoForge 1.21.1 on an RTX 3050 Ti Laptop at 1600 × 900 with a 5 GiB Java heap, render distance 10, simulation distance 6 and VSync off. We launched each setup separately and kept the camera fixed. After warm-up we sampled **off → on → on → off**, 150 game ticks per window. For the enabled windows we chose a 32-block full-detail radius rather than the default 64.

![The same crossing with four rendering setups. LOD off on the left, on with a 32-block full-detail radius on the right](r2.jpg)

*Top to bottom: Sodium, BSL, BSL + LabPBR, Bliss + LabPBR. Left off, right on. The images let us compare silhouettes and materials. They don’t measure speed.*

| Setup | LOD off (derived FPS) | LOD on (derived FPS) |
|---|---:|---:|
| BSL 10.1 | 183.91 | 183.81 |
| BSL 10.1 + LabPBR | 96.94 | 97.09 |
| Bliss 2.1.1 + LabPBR | 114.62 | 114.78 |

For each setting, we divided the combined frame count by the combined duration of its two windows. Timing comes from consecutive client `RenderFrameEvent.Post` callbacks. It doesn’t measure display refreshes or GPU time alone. The no-shader callback rate even exceeded the configured 260 FPS limit, so we’ve left it in the [window data](frames.tsv) for inspection rather than reporting it as displayed FPS.

**We didn’t measure a consistent frame rate improvement.** Of the 42 registered sections, 15 moved to medium and 13 to distant detail. Both counts returned to zero when we turned LOD off. The tiers did change. This comparison switches LOD on the same 0.1.6 candidate. It doesn’t measure the combined gains from moving from 0.1.5 to 0.1.6.

### 1. Only a small part of this scene changes

Even at the farthest tier, only 1,001 of 41,481 positions would lose faces. A crossing dominated by bridges might tell a different story. We need more viewpoints.

### 2. Fewer faces don’t necessarily mean fewer shaded pixels

Picture a glass façade filling a third of the screen. Reduce it from 1,000 faces to 100 and it still covers a third of the screen.

Reflections, transmission, normals, highlights, shadows and screen-space effects may all still need work. The building behind the glass needs to be drawn too. Stack several panes and the same pixel can be processed multiple times. That’s overdraw.

The difference we saw with LabPBR in BSL makes pixel shading and shadows worth investigating. Until we can time the individual GPU passes, we cannot say which is most expensive. **It’s a hypothesis, not an established single bottleneck.**

### 3. We can count faces, but we can’t yet account for a whole frame

We know how many faces a model has, whether it has lower tiers, which devices are running, how far away they are, whether memory is tight and which rendering paths are available.

We still need to find out which model families take the most time in a particular view, which glass surfaces cause the most overdraw, and how much those leaves cost in the shadow pass. Is the delay in CPU work, GPU work, rebuilding a section or uploading resources? Which change saves the most time for the smallest visible compromise?

That’s the connection we need to make between model statistics and frame time.

---

<a name="next"></a>

## 11. Next: from individual models to a whole city

We want to start with three fixed views of the shrine roof, platform warning strips and sports netting, plus a mixed street for comparison. We’ll need to separate terrain, cutout, translucent and shadow costs before deciding what’s worth simplifying. We also need to check close-ups, distant views and seams while moving.

**These are research directions for SRA 2.0, not features in 0.1.6 or a commitment to ship them in the next release.**

| ID | Direction | Question to answer |
|---|---|---|
| P3-01 | Scene Profiler | Which models, materials and passes actually cost time in this city? |
| P3-02 | LOD Factory | Can a family of models share authoring rules while keeping human review? |
| P3-03 | Structural LOD | Can we simplify continuous tiled roofs, railings, façades and platforms as structures? |
| P3-04 | Surface Optimizer | Which internal, coplanar or repeated faces can we safely omit at joins? |
| P3-05 | Overdraw Control | Where do glass, foliage, nets and cutouts process the same pixels repeatedly? |
| P3-06 | Shadow-aware Rendering | Where can simpler shadow geometry work without breaking shader compatibility? |
| P3-07 | Adaptive Quality | Can we adjust optional detail against measured load and a player’s chosen target? |
| P3-08 | Dynamic Scheduler | Which optional device details and updates could share a budget? |
| P3-09 | Rendering Diagnostics | Can players report missing models and fallback decisions without repeated restarts? |

### Three examples we’d like to explore

#### A roof rather than a hundred separate blocks

At a distance, a hundred roof blocks form one continuous roof. Sixty neighboring windows form one façade. We could avoid repeated internal parts or build a simpler continuous surface within a section, leaving nearby models untouched.

That wouldn’t create new blocks or change the save. Every piece must still be individually placeable and removable. Lighting, materials, UV continuity, edits and section boundaries all have to survive. We won’t trade a few faces for flicker, light leaks or seams.

#### A diagnostic screen players rarely need to open

A sketch of a possible advanced page. **The values and rankings below are illustrative, not measurements or a shipping UI.**

```text
SAMIDARE RENDERING ARCHITECTURE — PERFORMANCE MONITOR

Rendering path     Sodium + Iris       Target             60 FPS
Pressure           GPU / high          Sections           126
Detail             32 full / 48 medium / 46 distant
Static cache       68%                 Tabletop cache     41%
Devices            127                 Instancing         Fallback

Families to inspect: tiled roofs, glass façades, street trees, sports nets
Compatibility: Sodium, EntityCulling, Iris / Flywheel instancing inactive
```

Most players would never open it. But the next time someone says “it’s only black and purple in my usual pack,” we’d like them to click **Export SRA Diagnostics**, review a privacy-filtered report and choose whether to share it.

The report could list missing models, unbound textures, the active rendering path, fallback reasons and the last resource reload. Nobody should have to install a special diagnostic mod and restart a pack with hundreds of mods several times just to help us track down a bug.

#### Quality settings for players, not graphics programmers

| Possible preset | What it would do |
|---|---|
| Original detail | Keep all model detail. Apply only lossless optimizations. |
| Quality | Simplify distant objects conservatively. |
| Balanced | Adjust optional detail to measured load. |
| Performance | Favor smooth motion and simplify distant detail more aggressively. |
| Custom | Let the player set each option. |

A player might choose a target of 30, 60, 90 or 120 FPS. A single slow frame shouldn’t lower the quality every time they turn around. We’d need an observation window, recovery rules, a firm minimum for near detail and the option to disable adaptation entirely.

---

<a name="evidence"></a>

## 12. Data, source and upgrades from older saves

### Checking the figures

| Data | How to read it |
|---|---|
| [heap.tsv](heap.tsv) | Empty-world comparison. Divide `after_bytes` by 1,048,576 for MiB after collection. Version 0.1.5 did not finish the first reload. |
| [classification.tsv](classification.tsv) | One row per block ID. `states` counts states; `max_faces` is a single-state peak; layer totals cover all states. `empty` includes legitimate multi-block placeholders. A `-` in `renderers` means no separate renderer is listed. |
| [lod.tsv](lod.tsv) | Full, medium and distant totals and changed-state counts for the 14 tiered IDs. These are not [placement counts in R2](#r2). |
| [frames.tsv](frames.tsv) | Four setups with four windows each. `p99_ms` is the interval that 99% of callbacks in that window did not exceed. Lower is better. We didn’t average percentiles across windows. |

### How did we check upgrades from 0.1.5?

“Change how we draw the city, not what’s in it” needs a save test too. For both Fabric and NeoForge on Minecraft 1.20.1, 1.20.4 and 1.21.1, we created a world on a 0.1.5 server, upgraded to the matching 0.1.6 release, saved and restarted. All 39 sampled positions and eight block entity records matched in each run. We also removed and replaced doors and adjoining platforms at a chunk boundary and checked that both sides saved, reloaded and kept ticking.

Separately, on NeoForge 1.21.1 with Create 6.0.9, we wrote **168,760 old states** to test chunks in batches. We decoded, saved and read them again with the new version. Every block and property matched its original coordinates. This old registry is different from the 0.1.6 no-Create model scan in section 4.

No test can cover every pack. Before upgrading, stop the server, back up the entire world, mods and configuration, and test an independent copy first. Don’t let an old build write to a world the new build has already saved.

### Source map

Links are pinned to the 0.1.6 sources. All but the final entry refer to NeoForge 1.21.1. The last one links to the Fabric 1.21.1 fix.

| File | Responsibility |
|---|---|
| [MultipartRuleMixin.java](https://github.com/Yagami-L1ghT/Samidare/blob/v0.1.6/src/main/java/com/l1ght/samidare/city/mixin/MultipartRuleMixin.java) | Reuse multipart predicates within one state definition |
| [SectionLod.java](https://github.com/Yagami-L1ghT/Samidare/blob/v0.1.6/src/main/java/com/l1ght/samidare/client/sra/SectionLod.java) | Index sections, select tiers and budget rebuilds |
| [StreetDetail.java](https://github.com/Yagami-L1ghT/Samidare/blob/v0.1.6/src/main/java/com/l1ght/samidare/client/sra/StreetDetail.java) | Pass detail tiers to models, defaulting to full detail |
| [RenderBudget.java](https://github.com/Yagami-L1ghT/Samidare/blob/v0.1.6/src/main/java/com/l1ght/samidare/client/sra/RenderBudget.java) | Set cache limits and respond to memory pressure and zoom |
| [VideoMemory.java](https://github.com/Yagami-L1ghT/Samidare/blob/v0.1.6/src/main/java/com/l1ght/samidare/client/sra/VideoMemory.java) | Sample driver memory estimates when available |
| [DynamicRenderPolicy.java](https://github.com/Yagami-L1ghT/Samidare/blob/v0.1.6/src/main/java/com/l1ght/samidare/client/sra/DynamicRenderPolicy.java) | Apply distance rules to optional device details |
| [UrbanModel.java](https://github.com/Yagami-L1ghT/Samidare/blob/v0.1.6/src/main/java/com/l1ght/samidare/client/UrbanModel.java) | Build and join street models, including detail groups |
| [SurfaceStore.java](https://github.com/Yagami-L1ghT/Samidare/blob/v0.1.6/src/main/java/com/l1ght/samidare/tabletop/SurfaceStore.java) | Store tabletop layouts with their chunks |
| [TabletopModel.java](https://github.com/Yagami-L1ghT/Samidare/blob/v0.1.6/src/main/java/com/l1ght/samidare/client/TabletopModel.java) | Cache geometry for static tabletop layouts |
| [RotorBatches.java](https://github.com/Yagami-L1ghT/Samidare/blob/v0.1.6/src/main/java/com/l1ght/samidare/client/RotorBatches.java) | Gate instancing and preserve a fallback |
| [FlywheelRotors.java](https://github.com/Yagami-L1ghT/Samidare/blob/v0.1.6/src/main/java/com/l1ght/samidare/client/FlywheelRotors.java) | Instance rotors through Flywheel |
| [FixtureVisibility.java](https://github.com/Yagami-L1ghT/Samidare/blob/v0.1.6/src/main/java/com/l1ght/samidare/client/FixtureVisibility.java) | Protect articulated and multi-block fixtures from false culling |
| [Terminals.java](https://github.com/Yagami-L1ghT/Samidare/blob/v0.1.6/src/main/java/com/l1ght/samidare/terminal/Terminals.java) | Guard laptop support checks against recursive probes |
| [ClientSettings.java](https://github.com/Yagami-L1ghT/Samidare/blob/v0.1.6/src/main/java/com/l1ght/samidare/client/settings/ClientSettings.java) | Define client defaults and distance presets |
| [SceneModelResolver.java](https://github.com/Yagami-L1ghT/Samidare/blob/439146d5e9a195a25d362039fc6299139d6e2c4a/src/main/java/com/l1ght/samidare/client/SceneModelResolver.java) | Resolve private geometry without overriding resource packs on Fabric 1.21.1 |

---

<a name="outlook"></a>

## 13. When will we call this a success?

Detailed models, modern Japanese architecture, thousands of blocks, freely arranged decorations, Create trains and working street fixtures are what we love about Samidare.

But if every new set of beautiful blocks makes the whole mod a little heavier, eventually the size of the collection will work against the people building with it.

We want to keep making more detailed refrigerators, better vending machines, more intricate tiled roofs and more convincing trains. We’d like to build hospitals, schools, malls, airports and large stations. We shouldn’t have to start designing a convenience store by taking things off the shelves because the rest of the city might be too slow.

In 0.1.6 we added 83 blocks and a whole system for arranging and interacting with decorations, and still brought down the client’s heap use substantially in our test.

Next time, we want to prove something else.

**We want you to stand in the middle of a city built with Samidare, turn on Bliss and PBR, and feel the difference without having to read a table of face counts to know we did the work.**

That’s when we’ll call SRA mature.

[Back to the player summary](../../../README.en.md#sra) · [简体中文](README.md)
