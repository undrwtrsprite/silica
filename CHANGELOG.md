# Changelog

> **Release note rule:** Every Silica release and update must include a concise **tagline** (e.g. `Silica 0.2.0 — Minimal UI, Bayer Dither & Instances`) and short changelog bullets that stay understandable while keeping the technical detail clear.

Every migrated or rewritten class is listed below alongside release history.

## v0.4.0 — The Toybox Update

Silica's extras are now mods you pick yourself, with a minimap, a mod API, sharper texture packs, and a lot more speed.

### New: Mods

- **Pick your extras.** A new Mods page switches optional features on and off, each with a short video of what it does.
- **Chosen during setup.** The last setup step shows the mods as a carousel, with a Show all view to zoom out and jump between them.
- **Nine to start:** Inventory Tools, Pick Block, Daytime Bed Spawn, Distant Terrain, Better Grass, Connected Textures, Chunk Animation, Minimap & Waypoints, and Commands & Flight.
- **Connected Textures:** glass side by side becomes one window, and bookshelves join up with packs that draw it (a `ctm.png`). It starts off: turn it on in Video Settings, whenever you like.
- **Community mods (experimental):** drop in a Silica mod, or add a classic Beta 1.7.3 jar mod. Back up your game folder first.

### New: Texture packs

- **Sharper packs work on every version** from Alpha 1.0 to Beta 1.7.3, with their own animated water, lava, fire and portals, smooth held items, and their own compass and clock (the things MCPatcher and OptiFine used to add).
- **Modern resource packs** (1.13 and later) work as texture packs.
- **A new Textures tab** in the launcher: add or drop any pack, it is converted to one the game can read, and you pick which to play with.
- **Alpha 1.0 and 1.1 get a Texture Pack button** in Options.
- **Pack letters.** A texture pack's own font shows as soon as the pack is loaded.

### New in game

- **The same menus on every version.** Video Settings, Controls and Music and Sounds now put each button in the same place from Alpha 1.0 to Beta 1.7.3. Older versions gain the Chunk Animation switch, and Alpha 1.0 gains mouse sensitivity and Music and Sound volume sliders.
- **Minimap and waypoints,** with markers that float over each saved spot.
- **Discord status** showing your version and what you are doing. Turn it off in Settings under Privacy.
- **Toggle sneak** is now a button in the Controls screen.

### Performance

- **Less work for every frame:** the game now decides what to draw far less often while you stand, walk or look slowly, and no longer asks what dimension you are in the slow way many times a frame.
- **Distant terrain is much lighter** at every setting, and pieces with nothing solid in them are no longer rebuilt over and over.
- **Older versions save and generate chunks in the background,** as Beta 1.7.3 does, so exploring hitches less.
- **Lighting updates keep to their time budget,** removing some long stalls on Alpha.

### For mod makers

- **A mod API** (`dev.betavk.api`) and a `new-mod.sh` starter. See docs/MODDING.md.

### A fresher launcher

- **Redesigned Settings, Advanced, Benchmark and Logs pages,** with cards that line up.
- **A new Play card:** a silicon wafer that turns into a world and back.
- **A new version card** where a toy train delivers the bricks that build the number.

### Fixes

- **No more flickering light** across the screen, seen most on Alpha.
- **Screenshots (F2)** save what you see at any frame rate.
- **Distant terrain keeps up with your building,** instead of showing blocks you have since changed.
- **Distant terrain reads your saved world on Alpha and Beta 1.2 and older,** so places you have built look right from afar.
- **Water and lava** no longer behave oddly while distant terrain is being made.
- **Fog with Distant Terrain** ends where the terrain does, holds still as you travel, and has no more dark strips or floating patches.
- **Distant water** no longer shimmers into horizontal stripes, and Alpha 1.0 and 1.1 distant terrain has its caves.
- **Zoom** starts at the same distance each time instead of remembering your last scroll.
- **Music & Sounds:** Done now works with the mouse.
- **Skins and capes are always on:** the "Show player skins and capes" switch in Settings is gone.
- **Setup no longer jitters** while the download numbers count.

## v0.3.9 — The Little Sprout Update

Chunks can now sprout up out of the ground, LODs lose their holes, and Alpha runs much smoother.

### New: Chunk Animation

- **New chunks rise into place** as they load. Off by default: switch it on in **Video Settings → Chunk Animation**.

### Distant terrain (LODs)

- **No more holes of sky when flying back and forth:** ground you have already seen stays on screen while the real chunks load in, on Beta 1.7.3 and the older versions tested (Alpha 1.0.4, 1.1.2_01, 1.2.6, Beta 1.2_02, 1.5_01).
- **Soft transitions:** LODs and real chunks now fade into each other instead of popping (`Handover`).
- **Matches the real terrain:** trees, lakes, ores, caves and ice holes now come from the game's own world generation instead of a guess. Some gravel and flowing water can still differ.
- **Snow is right the first time:** it no longer shows up late, and non-winter Alpha worlds no longer get snow in the distance.
- **No more random dirt blocks:** far tiles are colored by the most common visible block.
- **Saved LOD cache rebuilds once** the first time you load each world.

### Performance

- **Alpha lag while generating chunks:** the slowest 1% of frames on Alpha 1.2.6 went from about 98 ms to 24 ms in our flight test.
- **Lower CPU use:** flying into new ground on Beta 1.7.3 went from about 4.1 cores to 2.9.
- **Chunks appear in a more sensible order,** with fewer gaps behind closer ones at high flying speed.
- **Fewer memory-cleanup pauses:** 221 down to 65 in a benchmark run.

### Visual fixes

- **Thin dark lines on grass and snow** while moving are gone.
- **Fullscreen stays on the monitor the window is on** instead of jumping to the main one.

### Also new

- **What's New screen:** after updating, the launcher shows these notes once, with its own animation: a seed lands, an island sprouts up chunk by chunk and a blossom tree grows (`WhatsNewScreen`, `SproutBanner`).

### Stability and memory

- **Graphics memory is freed when you quit to the title,** so it no longer climbs from world to world.
- **Distant terrain** no longer leaks memory, overwrites your edits with an old cached copy, or stops saving its cache after one error.
- **Older versions:** fixed a background chunk-building crash on Alpha 1.2.6 and a cache that kept old worlds in memory.
- **Unsupported draw mode (triangle fans)** is now handled properly on Apple Silicon.

### Launcher and website

- The launcher no longer freezes when a helper tool prints many errors, or loses the last lines of the game log.
- Failed downloads are freed from memory, and benchmarks now use an installed engine hotfix.
- Fixed an error in the player-stats service on empty requests.

## v0.3.8 — Signed Engine Hotfixes, Pre-Staged Updates & Multi-Version Telemetry

- **Signed game-engine hotfixes (`StageHotfix`, `Paths`, `AppState`, `make_stage_hotfix.sh`):** Added Ed25519-verified stage hotfix delivery (`hotfix.json`) for `hooks`, `patchagent`, `mcprep`, and shaders without rebuilding or restarting `Silica.app`, automatically superseded once a newer app release ships and inspectable/resettable in **Settings → About Silica**.
- **Background pre-staged app updates (`Updater`, `UpdateScreen`):** Quietly downloads, signature-verifies, and `codesign`-extracts new DMGs while open so clicking **Restart to Update** swaps in place immediately.
- **Accurate multi-version **Versions played** telemetry (`api/players.js`, `site.js`, `AppState`):** Tracks every version actually played per 24h window instead of overwriting with idle launcher heartbeats, fixes `GAME_VERSION_RE` for `_01-<timestamp>` Alpha builds, formats Infdev labels cleanly, and observes active instance edits immediately.

## v0.3.7 — In-App Update Screen & Background Update Checks

- **Dedicated update prompt (`UpdateScreen`, `RootView`):** Added a modal update screen showing the release tagline, `vCurrent → vNew` version diff, scrollable Markdown release notes, live download/signature/install progress, error recovery links, and `Later` / `Update & Restart` actions.
- **Startup, focus & periodic checks (`Updater`, `App`, `AppState`, `SettingsView`):** Checks signed GitHub releases on launch, every 10 minutes while Silica stays open, and when the app becomes active (5-minute cooldown), respecting dismissed versions until an even newer release lands and waiting until after Minecraft exits if a game is running.

## v0.3.6 — Apple Silicon Pro/Max/Ultra Chip Detection & Telemetry Fallbacks

- **Detailed chip reporting (`Telemetry`, `api/players.js`):** Added `Pro`, `Max`, and `Ultra` tier parsing across `M1`–`M5` and future `M6`+ Apple Silicon chips, added fallback detection via Metal (`MTLCreateSystemDefaultDevice()?.name`) and IOKit `IOPlatformExpertDevice` (`product-name`, `platform-name` SoC IDs, `compatible`) when `machdep.cpu.brand_string` omits the chip model, and separated virtualized environments (`Apple Silicon VM`) and `Intel` from the generic fallback.

## v0.3.5 — Constant-Width Launcher Navigation Tabs

- **Fixed navigation tab jitter (`RootView.TopNavBar`):** Reserved the `.semibold` active tab label width via a hidden `ZStack` spacer label so switching between tabs no longer shifts adjacent tabs (`Instances`, `Worlds`, etc.) horizontally.

## v0.3.4 — Beta 1.5_01 Grass Textures, Alpha Lighting Unblock & Pre-Beta 1.4 World Fixes

- **Beta 1.5_01 black grass/dirt side fix (`McCompat`, `AsyncMesh`, `Hooks`, `Canonicalizer`):** Added `McCompat.isFancyGrass()` supporting `RenderBlocks.field_27406_a` alongside `RenderBlocks.fancyGrass` (plus canonicalizing `field_27406_a` -> `fancyGrass`) so tile `38` grass side overlays split into the alpha-tested cutout pass instead of painting opaque black over dirt sides in `b1.5_01`.
- **Alpha & Infdev "Saving chunks" hang fix (`WorldHooks`):** Prevented pre-Beta 1.2 `World.scheduleLightingUpdate_do`'s `while (lightingToUpdate.size() > 50000) updatingLighting()` emergency drain from spinning indefinitely when recursion depth hits the guard — caps depth cleanly at `8` and trims excess queued lighting entries past `50000`.
- **Pre-Beta 1.4 world list, Resume fallback & Beta 1.8+ `startWorld` hooks (`Canonicalizer`, `PatchRegistry`, `PatchSet`, `Worlds`, `McCompat`):** Normalized the `GuiSlot` hierarchy (`func_22242_a` -> `drawSlot`) and added a runtime `slotDrawBridge` to fix `AbstractMethodError` on `b1.3_01` `GuiWorldSlot`; hardened `Worlds.menuAction` against failed/missing saves, demo controllers (`b1.3-demo`), and Infdev (`!HAS_GUI_SELECT_WORLD`) without dereferencing `thePlayer.health` when null; and added `PatchRegistry.atStartArgs` + `Worlds.startWorld3` so `Resume`, backups, and autosave work in `b1.8` / `b1.8.1`.

## v0.3.3 — Cross-Era Bugfixes & Clear Mod Compatibility Policy

- **Experimental Beta 1.8 / 1.8.1 inventory, Creative, UI & controls fixes (`McCompat`, `Inventory`, `InventoryPlus`, `PickBlock`, `VideoScreen`, `Zoom`, `Controls`, `Keys`, `Hud`):** Dispatched `PlayerController.windowClick` vs `func_27174_a`, skipped custom drag/sort/key/wheel conveniences inside `GuiContainerCreative`, routed `GuiVideoSettings` `Done` through `parentGuiScreen` vs `field_22110_h` and `EntityRenderer.getFOVModifier(float, boolean)` vs `getFOVModifier(float)`, fixed `Keys.applySneak` + edge-tracked toggle sneak (`KeyBinding.field_35965_e`) without `handleKeyPress`, guarded `Sneak: Hold/Toggle` on `Keys.HAS_SNEAK` and aligned `Done` beside `Sneak` on 14-binding screens without overlapping Sensitivity/Invert, raised held-item HUD text above the XP/food bar (`HAS_WORLD_SETTINGS`), and supported Right Shift on double-click gather.
- **Infdev Better Grass, Alpha `/fly` & chunk-mesh safety (`McCompat`, `Hooks`, `Commands`, `AsyncMesh`):** Guarded `Block.colorMultiplier` for Infdev Better Grass (`Fast`/`Fancy`), added MCP v2.4 legacy walk/step/flight fallbacks (`field_9290_aS`, `field_9291_aR`, `field_863_b`, `func_351_a`) for `/fly` in `a1.2.3`–`a1.2.6`, and skipped `null` blocks safely in `AsyncMesh.buildMesh`.
- **Mod compatibility notice (`README`, website, launcher):** Added prominent notices across the README, website, setup wizard, and Instances view explaining that heavy engine modifications mean external/third-party mods are not supported outside what will be released with Silica's own mod API.

## v0.3.2 — Reliable Walking Across Every Era & Seamless Focus Key Sync

- **Pre-Beta 1.6 walking & chunk stability (`WorldHooks`, `PatchSet`):** Prevented `ChunkProviderLoadOrGenerate.provideChunk`'s `32×32` modulo ring eviction from calling `Chunk.onChunkUnload()` on chunks retained in `loadOrGenCaches` — which previously removed `thePlayer` from `world.loadedEntityList` (freezing movement permanently) whenever distant or wide-render-distance chunks collided with the player's chunk — and skipped redundant disk writes on unmodified evicted slots (`keepLoadOrGenChunk`, `saveLoadOrGenSlotChunk`, `saveLoadOrGenSlotExtra`).
- **Held-key sync across focus & fullscreen transitions (`Keyboard`, `Display`):** `Keyboard.clear()` now emits release events for previously held keys so keys released off-window cannot stick, `GLFW_REPEAT` refreshes `down[]`, and regaining window focus calls `Keyboard.sync(window)` via `glfwGetKey` to resume physically held movement keys seamlessly.
- **Experimental Beta 1.8 menu & sustained walk test (`Gfx`, `WalkTest`, `MainLoop`):** Added `Gfx.glCopyTexSubImage2D` for `b1.8`/`b1.8.1` main menu panorama rendering and a multi-version `-Dbetavk.test=walk` harness verifying movement across `ChunkProviderLoadOrGenerate` collisions, menus, and focus transitions.

## v0.3.1 — Seamless Updates, 128-Chunk LOD Visibility Across Eras & Multi-Version Online Counter

- **No more Setup popup on updates (`InstallManager`, `AppState`, `PlayView`):** Added automatic migration of legacy v0.2.x root jars (`client.jar`, `readable.jar`, `resources/`) into `versions/b1.7.3/`, gated first-run setup and launch readiness on `baseReady` (`jdk && client && assets`), kept existing `client.jar` intact when re-running setup, and let `Play` silently re-prepare missing or bumped version jars.
- **Wide render distances across Alpha, early Beta & experimental builds (`WorldHooks`, `PatchSet`, `Boot`):** Fixed `ChunkProviderLoadOrGenerate.chunkExists` 32-chunk ring wraparound aliasing, unlocked and safely bounded `canChunkExist` / `func_21111_d` past 15 chunks (`effectiveChunks + 4` in-world, `15` during initial spawn preload to prevent cascade OOM), flushed evicted cached chunks in `saveChunks`, sped up `b1.8`/`b1.8.1` `updateRenderers`, and enabled legacy merge sort for Infdev/Alpha `EntitySorter` comparators.
- **Crisp 128-chunk LODs & eased fog across every version (`MainLoop`, `McCompat`, `LodEngine`, `LodChunkSource`):** Eased open-air `GL_FOG_START` / `GL_FOG_END` across all 1-arg and 2-arg `setupFog` / `func_4140_a` signatures when LODs or wide distances (`> 12` chunks) are active, removed the `jobs.size() < 512` gate that starved LOD meshing at 128 chunks (`DATA_QUEUE_CAP` raised to `8192`), and added Infdev `replaceBlocks` lookup in `LegacyGen`.
- **Multi-version live player counter (`Telemetry`, `api/players.js`, `players.html`, `site.js`):** Anonymous heartbeats now include the active Golden Age version (`"custom"` for modded jars, keeping custom names private) with a live **Versions played** breakdown on [silicalauncher.xyz/players](https://silicalauncher.xyz/players).

## v0.3.0 — Golden Age Engine: Unified Alpha–Beta, Bugfixes & Experimental Infdev / Beta 1.8

- **Unified Golden Age Engine (`Canonicalizer`, `PatchSet`, `McCompat`, `PatchRegistry`):** Fixed all remaining mapping, bytecode hook, options/sliders, movement (`b1.6`, `b1.8`), inventory (`CompatGuiInventory`), infinite lighting (`a1.0.16`/`a1.0.17_02`), audio slider linking (`a1.0.10–a1.0.13_01`), bed sleep (`b1.3_01`/`b1.3-demo`), stack memory (`MemoryStack`), and instant fullscreen bugs across all **61 Alpha 1.0–Beta 1.7.3** versions (`bad=0` verified on Vulkan).
- **Experimental Infdev & Beta 1.8 support (`Display`, `Mouse`, `Cursor`, `PixelFormat`, `MainLoop`, `Gfx`):** Added multi-version platform shims (`Mouse.setNativeCursor`, `PixelFormat`, AWT `MouseHelper` fallback), `HAS_WORLD_SETTINGS` / `HAS_LIGHTING_TO_UPDATE` guards, and `KeyBinding` canonicalization so **`inf-20100630-1340`**, **`inf-20100630-1835`**, **`b1.8`**, and **`b1.8.1`** run cleanly on Vulkan behind an opt-in **Experimental** toggle.
- **Multi-version Golden Age launcher (`VersionCatalog`, `InstanceStore`, `InstancesView`, `PlayView`):** Added correct chronological version ordering, an **Experimental versions** toggle with amber badges in Instances & Play, instance version preservation on duplication, automatic prepared-jar cache invalidation (`prep.version`), and refreshed Golden Age branding and assets.

## v0.2.1 — Sharp Textured LODs, Disk Cache, Better Grass & Flight

- **True-textured tiled LODs (`gfx.vert`, `gfx.frag`, `VulkanRenderer`):** Hardware-tiled terrain atlas sampling with mip-clamped borders gives distant greedy-merged terrain crisp 1:1 block textures alongside full border tree canopies (`SurfCell`) and coarse cliff grass/snow splitting.
- **Persistent `.lod` disk cache (`LodDiskCache`, `LodChunkSource`, `LodEngine`):** Saves compressed region-bucketed LOD terrain inside `saves/<world>/lod/`, keeps explored distant LODs in view via bidirectional quadtree cover + background streaming, avoids reload storms with block-data change hashing, and auto-evicts far chunks under flight to prevent OOM.
- **Better Grass (`Opts`, `VideoScreen`, `mesh/Hooks`, `LodMesher`):** Added a `Better Grass` toggle (`Off`, `Fast`, `Fancy`) in Video Settings that drapes grass textures down side faces on sloped terrain across both live chunks and distant LODs.
- **Flight command (`Commands`, `CommandSuggestions`, `PatchSet`):** Added `/fly [on|off|speed <0.1-20>|<0.1-20>]` for high-speed world testing and building, suppressing fall damage and post-flight step sound spam.

## v0.2.0 — Minimal UI, Bayer Dither & Instances

- **Ground-up launcher redesign:** Replaced the sidebar layout with a lighter website-matched top-bar workspace (`#11151b` / `#191f27`), subtle 4×4 Bayer-dithered motion (`DitherAurora`, `DitherHorizonStage`), and deterministic world seed previews (`WorldDitherMap`).
- **Instance system:** Replaced the Jars tab with `InstanceStore` for isolated Beta 1.7.3 profiles, separate save directories, per-instance Vulkan/OpenGL and fullscreen overrides, duplication, and auto-migration of existing custom jars.
- **GitHub release notes in Settings:** `UpdateManager` now parses the newest GitHub release tagline and changelog (`LatestRelease`) into About Silica and update banners.
- **Anonymous live telemetry:** Launcher heartbeats report random session ID, renderer, Apple Silicon generation, macOS version, and build tag to `/api/players`.

## Unreleased

### Phase 1 spike (branch `phase1/vulkan-spike`)

New code only, no Minecraft classes migrated yet:

| Class | Origin | Notes |
|---|---|---|
| `dev.betavk.spike.VulkanSpike` | new | GLFW `NO_API` window, Vulkan 1.2 instance, device, swapchain, clear, pixel readback on MoltenVK from LWJGL natives. Also smoke-tests shaderc. See [`docs/phase1-spike-report.md`](docs/phase1-spike-report.md). |

Build scaffolding: Gradle (Kotlin DSL), `:spike` module, `scripts/env.sh` (selects the arm64 JDK 21), arm64 guard in `build.gradle.kts`.

### Phase 0 (branch `phase0/baseline`), partial

- Source obtained: RetroMCP-Java v1.2 (sha256 707ffc3f...) run on the Prism instance's official b1.7.3 client jar (sha1 43db9b49..., verified). Result: 678 client classes, ~65k lines, in the local-only repo `mc-src/` (first commit = pristine decompile; `git diff` against it is the record of every changed class). Fields still unnamed as `field_NNNN_x` (~5.5k uses).
- New: `:game` Gradle module (build config only, no Mojang code) compiling `mc-src` on JDK 21 `--release 21`: **0 errors, 8 warnings**.
- Java 21 runtime issue found: `NetworkMasterThread` calls `Thread.stop()`, which throws `UnsupportedOperationException` on Java 20+.
- Dead URL confirmed: `http://s3.amazonaws.com/MinecraftResources/` (`ThreadDownloadResources`).
- LWJGL 2 natives are x86_64-only, so the original cannot run on an arm64 JVM. Rosetta runs were rejected (native-only requirement), hence step 3 came first.

### Phase 1 step 3: LWJGL 2 -> LWJGL 3 (GLFW + OpenGL 2.1 + OpenAL), native arm64

New (this repo, no Mojang code): module `:platform` with `dev.betavk.platform.{Display,Keyboard,Mouse,GLU,Sys,DisplayMode,LWJGLException}` (LWJGL-2-compatible API over GLFW; LWJGL 2 key codes kept so options.txt bindings still work; Retina aware; test hooks `-Dbetavk.screenshot/screenshotFrame/exitFrame`, `-Dbetavk.vsync`), and `dev.betavk.audio.AlSoundSystem` (+ `AudioSelfTest`) in `:game`.
Changed in `mc-src` (28 files; `git diff` against its first commit is authoritative): import repoints in all LWJGL-using classes, plus real rewrites of:

| Class | Change |
|---|---|
| `client.Minecraft` | no AWT Frame/Canvas/Controllers; `startMainThread` runs the loop on the main thread; resize via `Display.wasResized()`; fullscreen uses desktop mode |
| `MinecraftImpl` | rewritten, no AWT; crash output to stderr |
| `MouseHelper` | rewritten on the platform `Mouse`, no AWT/Cursor (fixes "Native cursors not supported") |
| `GuiScreen` | clipboard via GLFW |
| `SoundManager` | paulscode LWJGL 2 OpenAL library replaced by `AlSoundSystem` |
| `ThreadDownloadResources` | dead `s3.amazonaws.com` URL replaced by local asset-index install (`-Dbetavk.assets`) |
| `NetworkMasterThread` | `Thread.stop()` (throws on Java 20+) -> `interrupt()` |
| `RenderHelper`, `EntityRenderer`, `Tessellator`, `ClippingHelperImpl`, `RenderGlobal`, `OpenGlCapsChecker` | LWJGL 3 GL API renames (`glFogfv`, `glLightfv`, typed `*Pointer`, `glGetFloatv`, `glGetQueryObjectuiv`, `GL.getCapabilities()`) |

Verified: arm64 JVM (not translated), main menu renders (screenshot via hook), OpenAL Soft 1.24.1 initialises, Ogg decode and AL playback pass `:game:audioTest`.
Known gaps: door open/close and bow sounds (assets not downloaded; index points at a third-party mirror); music is decoded whole rather than streamed; `.mus`/music playback in a world not yet exercised; world/gameplay not yet exercised; GL error check each frame still on.

### Phase 1 completion (step 3 remainder)

- New: `dev.betavk.Main` (CLI: `--username --session --server --width --height --fullscreen --gamedir --assets --vsync --bench[=N]`), `dev.betavk.net.Endpoints`.
- `client.Minecraft`: `getAppDir` honours `-Dbetavk.gamedir`; window size/fullscreen from `betavk.width/height/fullscreen`; the dead `ThreadCheckHasPaid` is no longer started.
- `EntityPlayerSP`, `EntityOtherPlayerMP`, `EntityPlayer`: dead `s3.amazonaws.com` skin/cloak URLs now opt-in via `-Dbetavk.skinUrl/.cloakUrl` (default: none, default skin).
- `NetClientHandler`: dead `minecraft.net/game/joinserver.jsp` replaced by opt-in `-Dbetavk.joinUrl`; online-mode servers now disconnect with an explanatory message instead of hanging on a dead host.
- `sun.*` usage: none exists in this source (checked). macOS paths: `Library/Application Support/minecraft` is already handled by `getAppDir`.
- Verified natively with `-Dbetavk.windowtest=true`: resize to 1100x650, fullscreen 1920x1080 (GUI rescaled), back to windowed; screenshots checked.

### Phase 2 step 5: Renderer interface (OpenGL 2.1 backend)

New (generated by `scripts/GenGfx.java` from the GL members the game uses, via LWJGL reflection): `dev.betavk.render.Renderer` (132 methods), `GLRenderer`, `Gfx` (static facade + 83 enum constants); hand-written `GLBackend` (registers context init and framebuffer grab with the window layer).
`mc-src`: 74 classes rewritten mechanically (`GL11/GL12/GL13/GL14/GL15/ARB*/NVFogDistance.*` -> `Gfx.*`; `GL.getCapabilities()` checks -> `Gfx.supports*()`; `GLU.*` -> `Gfx.glu*`); `Minecraft.startGame` installs the backend. `platform`: `GLU` removed; `Display` no longer references OpenGL (hooks instead).
Audit: no `org.lwjgl.opengl` or `GL1x.` reference remains outside `dev.betavk.render`.
Benchmark (arm64, M5, GL 2.1), avg FPS, baseline vs refactor (single baseline run; refactor runs vary 4-8% among themselves, so any difference is not resolvable):
normal 218.3 vs 191.7 / 206.8; short 420.4 vs 398.8 / 416.2 / 410.2. One far-distance run was invalid (window lost focus for 196 frames) and was not repeated.

### Phase 2 step 6 (first cut): Vulkan backend

New in `dev.betavk.render.vulkan` (no Mojang code): `VulkanRenderer` (implements all of `Renderer`), `VkCore` (instance/device/swapchain+D32 depth, 2 frames in flight, submit/present, resize), `Arena` (first-fit sub-allocator for display-list vertices), `ShaderCompiler` (shaderc GLSL->SPIR-V at build time, Gradle task `compileShaders`), shaders `gfx.vert/.frag` (fixed-function emulation: colour, texture, alpha test, fog, 2-light lighting, GL->Vulkan clip-space fix). `dev.betavk.render.Backends` selects `-Dbetavk.backend=gl|vulkan`. `platform.Display`: `GLFW_NO_API` mode, `presentHook`.
`mc-src/client.Minecraft`: two lines now call `Backends.install()/create()`.
Design: one packed 32-byte vertex; CPU matrix stack; pipeline cache keyed on blend/depth/cull/mask/topology/polygon-offset; per-draw dynamic UBO; display lists = recorded op lists + persistent vertex arena (unified memory, no staging); textures with GPU mip chains, sampler cache, per-frame upload command buffer; negative-height viewport (GL Y/winding preserved, front face CCW, verified by screenshot).
Verified: main menu and a generated world render; mid-run screenshots match GL frame for frame except a distant-fog tint difference (open) and unseeded mobs.
Benchmark (arm64 M5, avg FPS GL baseline vs Vulkan v2, single runs): far 197 vs 335, normal 218 vs 345, short 420 vs 379. 1% low is worse on Vulkan (113/136/208 vs 61/61/63): p99 sits at about 16.4 ms in every run, a 60 Hz cadence, cause not yet established (suspect MoltenVK presentation pacing in windowed mode). GC events fixed from 342 to 37 after removing per-call lambda/array allocation.
Not done: occlusion queries (off), VBO path, validation layers (no Vulkan SDK), pixel-exact diff tooling, resize/fullscreen on Vulkan not exercised.

### Investigation: first-person hand lighting and Vulkan stutter

- **Hand (fixed, both backends):** `Tessellator.addVertex` duplicated vertices 0 and 2 when converting quads to triangles but did not copy the normal, so duplicated vertices had a zero normal (ambient-only lighting): gradients and a diagonal wedge on lit models (visible on the first-person arm). Fixed by copying the normal. `Tessellator.setNormal` also sign-extended negative bytes, clobbering the other components; now masked with `& 255`. (The original `x * 128.0F` quirk, which flips +X normals, is left as is.)
- **Stutter:** MoltenVK acquires the Metal drawable lazily inside `vkQueueSubmit`; in windowed mode the 3-drawable pool recycles at display cadence, so submit blocks for about one refresh interval (12 ms on a 60 Hz display, which also hard-caps it at 60 FPS). Measured with `-Dbetavk.vkstats=true` (per-frame fence/acquire/submit/present times). Swapchain acquire and present cost about 0.01 ms. In fullscreen 1920x1080 (monitor 0): Vulkan 398 FPS avg, p99 9.8 ms; GL 197 FPS avg, p99 8.7 ms.
- `VkCore`: submit and present now run on a dedicated thread (`Vulkan submit`), with the game thread waiting only to reuse a slot; this did not remove the stall (back-pressure moved to the fence wait) but is kept since it never blocks the game thread on encoding.
- `platform.Display`: `-Dbetavk.monitor=N` opens the window on a given monitor; `getDesktopDisplayMode()` initialises GLFW on demand (starting with `--fullscreen` crashed with an NPE before).
- Benchmarks must pin the monitor: `BENCH_MONITOR=0 scripts/bench.sh ...`.

### Reference benchmark (both backends, monitor 0 = 144 Hz primary, 854x480 windowed, seed 1337, single runs)

| avg FPS / 1% low FPS | far (256) | normal (128) | short (64) |
|---|---|---|---|
| OpenGL 2.1 (`gl-m0`) | 203.6 / 129.2 | 223.6 / 142.7 | 452.9 / 228.9 |
| Vulkan (`vulkan-m0`) | 497.9 / 161.5 | 548.7 / 170.6 | 586.6 / 171.3 |

Vulkan avg FPS +145% / +145% / +30%; 1% low +25% / +20% / -25%. Chunk rebuild avg ms +17-27% (Vulkan, includes recording into the arena). RSS 10-18% lower. These supersede the earlier unpinned `baseline-gl21` / `vulkan-v*` runs. Raw results: `bench/results/gl-m0`, `bench/results/vulkan-m0`.

### Vulkan correctness pass

- **Fog (fixed):** the GL backend advertises `GL_NV_fog_distance`, so the game uses radial (eye-distance) fog on GL; the Vulkan backend used planar depth and reported no support. Vulkan now emulates `GL_EYE_RADIAL_NV` in the vertex shader (`alpha.w` flag) and reports `supportsFogDistanceNV() == true`. Measured with the new `scripts/imgdiff.py` against the GL frame at the same path position: mean colour per horizontal band now matches within 0.1/255 (was up to 8/255 low at the horizon); overall mean |diff| 7.79 -> 3.94.
- **Residual difference (open, minor):** fine texel-level noise on terrain (mostly red channel) plus random snow particles and mobs; cause of the terrain grain not established.
- **Resize / fullscreen on Vulkan:** verified with `-Dbetavk.windowtest=true` (1100x650 -> 1920x1080 -> 1100x650); swapchain recreated each time, GUI re-laid-out.
- **Pipeline cache** is persisted to `~/Library/Caches/beta-vulkan/pipeline.cache` (`-Dbetavk.cachedir` overrides); saved at exit, loaded at start.
- `Backends.create()` logs backend capabilities. GL reports occlusionQueries/VBO/fogDistanceNV all true; Vulkan reports occlusionQueries=false (not implemented) and vbo=false.
- New: `scripts/imgdiff.py` (screenshot diff by band, amplified diff map).

### Phase 3 step 8 (part): occlusion culling on Vulkan

- `VulkanRenderer`: `GL_ARB_occlusion_query` implemented on `VkQueryPool` (one pool of 4096 per frame slot). Results are collected when a slot is reused (fence signalled), so `RESULT_AVAILABLE` turns true about 2 frames after issue; pools are reset lazily in the frame's upload command buffer on first use. Queries that cannot be issued (pool full, minimised window) report "visible". `supportsOcclusionQueries()` is now true. `VkCore.onSlotAcquired` hook added.
- Finding: the game only issues occlusion queries when `gameSettings.advancedOpengl` ("Advanced OpenGL") is on, which is off by default; no earlier benchmark used occlusion culling on either backend.
- Verified: with Advanced OpenGL on at far distance, rendered chunks drop 398 -> 113 (289 occluded) on Vulkan and 341 -> 112 (270 occluded) on GL; GL and Vulkan frames match with nothing wrongly culled.
- Benchmark switch `BENCH_ADVANCED=1` (`-Dbetavk.bench.advanced`); result JSON now includes the game's renderer counters (`renderers_debug`).
- Benchmark (monitor 0, avg FPS / 1% low, culling ON): far GL 256 / 120 vs Vulkan 491 / 150; normal GL 323 / 139 vs Vulkan 567 / 178; short GL 603 / 247 vs Vulkan 589 / 171. Effect of culling: GL +26% / +44% / +33% avg FPS; Vulkan -1% / +3% / 0%. Vulkan is bound by main-thread CPU work (about 1.7-2 ms per frame), not by the GPU, so reducing GPU work does not help it; at short distance GL with culling (603) matches Vulkan (589).

### Phase 4 step 12 (start): CPU profile and primitive chunk map

Profile (JFR, normal distance, culling off, monitor 0; `scripts/jfr_top.py`): the Vulkan backend itself is 0.5% of main-thread CPU samples; the main thread is game code. Chunk rebuild (`WorldRenderer.updateRenderer`) is 51% (GL) / 62% (Vulkan); chunk lookup via `ChunkProvider` `HashMap` 22% / 14%; `runTick` 17% / 12%. Hot methods: `World.getBrightness`/`Block.getBlockBrightness`, `RenderBlocks.renderStandardBlockWithAmbientOcclusion`, `ChunkCache.isBlockOpaqueCube`.
- New `dev.betavk.util.IntMap` (open addressing, Fibonacci hashing, backward-shift delete; `main()` self-check against `HashMap`, 2M random ops). `ChunkProvider.chunkMap` now uses it: the packed chunk key's low bits become x XOR z after `HashMap` hash spreading, so diagonals of chunks collided into treeified buckets.
- Result: chunk lookup share of main-thread samples 21.6% -> 9.1% (GL), 13.8% -> 6.5% (Vulkan); `HashMap` self time ~10-14% -> ~0.5%. FPS (avg, normal distance): GL 224 / 212 / 227 vs 224 / 206 before; Vulkan 538 / 540 / 547 vs 549 before (one earlier Vulkan profiling run measured 273, an outlier not reproduced in three later runs). Net FPS effect is within run-to-run noise (about 5%); lookups remain 5-7% (`IntMap` self) because every block access still calls `getChunkFromChunkCoords`.

### Phase 3 step 8: chunk meshing on worker threads (`-Dbetavk.meshworkers=N`, default 0)

New: `dev.betavk.mesh.{MeshPool, MeshWorker, MeshResult, MeshTest}`. Far chunk rebuilds (the 2/frame the game already defers) are meshed on workers from a `ChunkCache` snapshot taken on the game thread; workers record vertices (capturing `Tessellator`) and the game thread applies them to display lists within a 2 ms/frame budget. Near chunks (within 16 blocks, i.e. block edits) stay synchronous.
Isolation, by construction: per-worker `Tessellator`, shallow `Block` copies (`Block.shadowCopy`; RenderBlocks rewrites bounds), `WorldChunkManager` (scratch arrays shared with terrain generation), `isLit` flag; `Vec3D`/`AxisAlignedBB` pools bypassed on workers; tile-entity maps not read on workers; non-overworld dimensions stay synchronous.
`mc-src` changes: `Tessellator` (per-thread `get()`, capture mode, `drawCaptured`; 80 references re-pointed), `Block` (`Cloneable`, `shadowCopy`), `Chunk.markLit`, `ChunkCache` (worker-aware manager and tile entities), `WorldRenderer` (`buildMesh`, `applyMesh`, `updateRendererFar`, generation-tagged job tracking, `isOrphan`/`isBuilt`), `RenderGlobal` (applies results, sends far renderers to workers), `Vec3D`, `AxisAlignedBB`, `RenderBlocks` and `BlockStep` (block identity compared by id: `tallGrass`, `grass`, `stairSingle`).
Verification: differential test (`-Dbetavk.meshtest=true`) meshes sampled sections synchronously and on 3-4 workers (all jobs at once) and compares used vertex slots exactly: 4 seeds, >10,500 sections, ~19M vertices, 0 mismatches; workers 3.3x faster wall than serial. Bugs found by it: workers using the game thread's `Vec3D` pool (crashed the game thread), identity comparisons against `Block` singletons (tall-grass offset, slab check).
Bug found by a user report ("chunks disappear"): a renderer retargeted while its job was in flight had the old job's result dropped as stale and the rebuild request lost, leaving the new target unmeshed. Fixed with per-job generation tracking; verified with fault injection (`-Dbetavk.meshdelay=ms` delays results): 121 stale drops, 0 orphaned renderers. Natural-latency holes in view (new `holes_*` metrics): 1.08 avg with workers vs 1.26 without.

### Chunk generation speed (user report: "chunk gen seems slow")

Measured first (`GenStats`, `-Dbetavk.bench` output `gen_summary`): terrain ~0.9-1.0 ms/chunk, populate (trees/ores/lakes) ~0.85 ms/chunk, lighting ~0.5 ms/chunk, all on the game thread; world start ~0.95-1.1 s for ~290 chunks (terrain 280-300 ms, populate ~230 ms, lighting ~110 ms, rest JIT warm-up).
- **Default meshing workers = 1** (`-Dbetavk.meshworkers`): measured on 4 P + 6 E cores, 1 worker +3-4% avg FPS and up to +10% 1% lows vs game-thread meshing; 2-3 workers no better (contention with the game thread, more GC). Workers run at minimum priority.
- **Rejected experiment:** raising the far-section budget above 2 per frame (`-Dbetavk.meshbudget`, default stays 2) cut FPS ~40% (202 -> 119): the original cap sheds work for sections that are retargeted before being built. Sections in view converge within 1 s even in the original path (`holes_startup_per_second`).
- **Terrain prefetch** (`dev.betavk.gen.GenPool`, `-Dbetavk.genworkers=N`, default 2): worker threads with private `ChunkProviderGenerate` instances (private `WorldChunkManager`, scratch buffers) generate terrain ahead of demand, nearest first, around the player (radius up to 18 chunks by render distance) and around the spawn at world creation. `Chunk.func_1024_c` was split into `heightAndSky` (worker) and `neighbourLighting` (game thread, reads neighbours and schedules lighting). `ChunkProviderGenerate.provideChunk` takes a prefetched chunk, waits for a running job, or cancels a queued one and generates inline.
  Differential test (`-Dbetavk.gentest=true`): 4 seeds, ~3,700 chunks, blocks/metadata/sky light/heightmap identical to the game-thread provider (3 concurrent workers; 0.72 ms/chunk serial, 3x faster wall).
  Effect: terrain generated on the game thread during a 40 s run 726-804 chunks -> 363-562; world start 1067-1135 ms -> 904-1078 ms. Populate and lighting still run on the game thread and are now the largest generation costs.
- New: `World.isChunkLoaded`, `Minecraft.runTick` calls `GenPool.onTick`, `Minecraft.changeWorld2` calls `GenPool.prefetchSpawn`.

### Phase 4 step 14: save-format and world-generation compatibility (verified against Mojang's own b1.7.3 server)

Oracle: the b1.7.3 `minecraft_server.jar` downloaded by RetroMCP runs natively on the arm64 JDK 21 (seed 1337, McRegion). New tools: `dev.betavk.tools.WorldDiff` (`gradle :game:worldDiff -PworldA -PworldB [-PstrictLight=true]`: per-field chunk NBT comparison, per-chunk block diff counts, block-id change pairs, solid-shape agreement), `-Dbetavk.worldgen=true` (deterministic 25x25 spawn-area load in the server's nested order, then explicit `saveWorld`), `-Dbetavk.bench.world=NAME`.
Results:
- **Client world -> original server -> re-saved**: 625 chunks, Blocks/Data/HeightMap/SkyLight/BlockLight/TileEntities identical (0 differences, 0 shape disagreement).
- **Original server world -> my client (loaded, flown 20 s, saved)**: 625 chunks identical; 2,320 frames, no errors, renders correctly.
- **Generation vs the original server** (same seed/spawn): terrain shape agrees to 0.005% of blocks (859 of 17.3M); the remaining 0.275% of blocks are ore/dirt veins, trees, lakes: feature placement depends on chunk load order, which differs between server and client.
- **All my changes vs the original code path** (identical load order): 117 of 18.9M blocks differ (0.001%), 5 in solid shape. The original path against itself differs by 110-116 blocks, almost all lava (ids 10/11) from unseeded fluid randomness, so this is the noise floor: threading and prefetch change nothing.

### Phase 5: SwiftUI launcher (`launcher/`)

SwiftPM package (macOS 14+, Swift 5 mode, builds with Command Line Tools: `swift build`, `launcher/build_app.sh`). Core: `InstallManager` (first-run download of the arm64 Temurin 21 JDK with SHA-256 check and `os.arch` verification, Mojang's client jar and 468 sound files with SHA-1 checks, from Mojang's version manifest and `pre-1.6` asset index), `GameRunner` (launches the staged game with `-XstartOnFirstThread`, streams logs through a thread-safe buffer drained on a timer), `CrashHints`, `Worlds` (backup/export via `ditto`, import from zip or folder, Trash), `BenchmarkStore` (history, before/after table). UI: animated procedural hero (parallax, day/night palettes, `TimelineView(.animation)` so it follows the display rate, frozen under Reduce Motion), material panels, spring transitions, `matchedGeometryEffect` for the selection pill and the Play/Running morph, Worlds, Benchmark (run, compare OpenGL vs Vulkan), Logs (filter, follow, crash hints), Settings.
- SDK note: `@State` is a macro whose plugin ships only with full Xcode; the launcher uses `@Local`, a `@StateObject`-based equivalent (`Core/Local.swift`).
- Verified: `--selftest` (real first-run downloads, launch through the launcher's flags, benchmark JSON parsed back: PASS, `os.arch=aarch64`); `--snapshots <dir>` renders every tab in light and dark. Interactive behaviour (hover parallax, button clicks) was not exercised: only rendered snapshots and the non-UI pipeline.
- Bug found by the self-test: Mojang's asset index lists `{"hash","size"}` (RetroMCP's lists `size` first), so `ThreadDownloadResources` installed 0 sounds; it now parses either order and installs only sound prefixes (326 files). Mojang's index also contains the door/bow sounds that were missing before.

### Phase 4 step 13 and Phase 6: JVM flags, soak

- JVM (normal distance, 2 runs, GL): default G1 202-220 FPS / 4 ms max pause; fixed pre-touched 2 GB G1 198-211 FPS (+1.3 GB RSS); ParallelGC 200-201 (15 ms pauses); generational ZGC 197-200. Default G1 with a heap cap is used (`GCProfile.balanced`).
- 10-minute Vulkan soak with shipped defaults (160k frames): average FPS per quarter 265.5 / 268.1 / 265.6 / 267.1 (no degradation), 0 orphaned chunks, 0 mesh fallbacks, 5 stale mesh results dropped of 165k, max GC pause 16 ms. Live heap after GC rises 152 -> 816 MB (66 MB/min) in this worst-case straight-line flight; the original code path (all my threading off) rises at 72 MB/min, so it is pre-existing. Cause (class histogram): the world's scheduled block-tick queue (water/lava ticks scheduled as chunks generate) backs up at ~1,000 processed ticks per game tick (740k pending entries after 150 s) plus chunk byte arrays.
- `NextTickListEntry.hashCode` packed x/z/y/id into overlapping bit fields, so the dedupe `HashSet` treeified almost every bucket (`HashMap$TreeNode`); replaced by a proper mix (the set is only used for de-duplication; ordering comes from the `TreeSet`). Treeification is gone; ~120 B per pending tick instead of ~141 B; heap growth on the original path in the same flight fell from 72 to 55.7 MB/min (-23%) at unchanged FPS.
- Note: MoltenVK logs `VK_ERROR_FEATURE_NOT_PRESENT: Metal does not support disabling primitive restart` once at startup (strip/fan topologies); harmless.

### Deferred populate (opt-in, `-Dbetavk.deferpopulate=1`, default off)

`ChunkProvider.prepareChunk` can queue populate (FIFO, drained by `GenPool.onTick` at 3 ms/tick, 6 ms when >12 pending; chunks loaded inside a populate are populated at once; spawn area drained before the first frame; `Benchmark` drains before saving). Populate cannot run on workers: it writes live into neighbouring chunks in an order-dependent way.
- World vs immediate populate (same seed/spawn, 625 chunks): 4,258 of 18.9M blocks differ (0.023%), 271 in solid shape (0.0014%); two immediate runs differ by 201 (lava). Not byte-identical because all neighbours are loaded before each populate runs. `RAW TERRAIN` check fails on one edge chunk for the same reason.
- Vulkan, windowed, far/normal, 2 rounds: avg FPS 269-273 both ways, p99 11.1-11.3 ms both ways, max frame 57-69 ms off vs 67-80 ms on. No benefit measured, so it stays off by default. Results in `bench/results/defer-{off,on}-r{1,2}`.

### Launcher restyle

`RootView`/`PlayView` redesigned after a reference screenshot: no sidebar or material panes; a top bar with logo, a centred icon-only tab pill (`matchedGeometryEffect` selection) and a status chip; Play is a rounded hero card (procedural landscape, white Play pill) over a "Setup" grid of icon tiles (profile, renderer, Java, client, sounds, game build) with status checks or Set up/Retry pills. Content scrolls in a `ScrollView`; `--snapshots` swaps it for a plain container because `ImageRenderer` draws nothing for scroll views. Verified by snapshots (light/dark, all tabs); hover/click behaviour still not exercised.

Launcher restyle, second pass: the Setup tile grid was replaced by two compact cards under the hero (player name with initial avatar; renderer with a custom sliding Vulkan/OpenGL toggle) and a single quiet "ready" line. The full requirements checklist (JDK, client, sounds, game build, Set up button) only shows, in an orange card, when something is missing.

Launcher renamed **Cinder** (window title, top bar, alert, bundle display name; bundle id `dev.betavk.launcher` and `BetaVulkan.app` path unchanged so settings and scripts keep working). The Ready/Setup-needed chip was removed from the top bar.

### Metal capture (Xcode 27.2 installed)
One-frame GPU capture via MoltenVK's auto-capture (`MTL_CAPTURE_ENABLED=1`, `MVK_CONFIG_AUTO_GPU_CAPTURE_SCOPE=2`, `MVK_CONFIG_AUTO_GPU_CAPTURE_OUTPUT_FILE`) produced a 35 MB .gputrace; `xctrace record --template 'Metal System Trace'` recorded 25 s of the benchmark flight (396 MB). Neither was inspected in the GUI; local only.

### Fix: missing chunks at far render distance (Vulkan mesh memory)

Symptom (user report): holes in the terrain where caves show through. Cause: all chunk meshes were sub-allocated from one 256 MB vertex buffer; at far render distance it was 254/256 MB full and `glDrawArrays` silently dropped every draw that did not fit ("display-list arena full; dropping a draw", 1,000-9,900 times per 60 s far run in every earlier benchmark log; I had filtered those logs and my `holes` metric only counts sections with no mesh at all). Fix: mesh memory now grows on demand in 256 MB buffers (up to 8); far distance settles at 2 x 256 MB. Far/normal after the fix: 267.6 / 264.7 FPS, 0 dropped draws. `scripts/bench.sh` now warns when a run logs a dropped draw or an exception. The Benchmark `-Dbetavk.bench.settle=true` census (12 s hold after the flight, counts unloaded chunks and unmeshed renderers) was added while looking for this; it cannot see dropped draws.

### Validation layers (Khronos, via Homebrew vulkan-validationlayers + loader)
`-Dbetavk.validate=true` (see `bench/validation/` for the loader/ICD/manifest files and the env: `VK_LAYER_PATH`, `VK_ICD_FILENAMES`, `-Dorg.lwjgl.vulkan.libname=<brew loader>`). A far-distance flight and the resize/fullscreen test run with 0 errors/warnings after one real fix: an empty frame signalled a fence its slot had not waited on or reset. Remaining by design: acquire (game thread) and present (submit thread) touch the swapchain concurrently; the layer flags this occasionally. Serialising them under a lock was tried; it is only safe with a short-timeout acquire and is used only under `-Dbetavk.validate`, because I could not show it free of cost (a measured 270 -> 147 FPS drop turned out to be the launcher's 120 Hz hero animation competing for WindowServer; fixed by pausing the animation while the game runs or the window is inactive).

Launcher icon: `launcher/Icon/make_icon.swift` draws an original ember-cube icon (CoreGraphics, no game art) into an iconset; `iconutil` makes `Icon/Cinder.icns`, which `build_app.sh` copies into the bundle (`CFBundleIconFile`). Rebuild the icon with `swift Icon/make_icon.swift Icon/Cinder.iconset && iconutil -c icns Icon/Cinder.iconset -o Icon/Cinder.icns`.

### In-game options: FPS counter, FOV, fullscreen

- `GameSettings`: new `fov` (30-110 degrees, default 70, was hard-coded) and `showFps`, both saved in `options.txt` (`fov:`, `showFps:`); `EnumOptions` gained `FOV`, `SHOW_FPS`, `FULLSCREEN`, shown in Video Settings (FOV slider, Show FPS and Fullscreen buttons).
- F6 toggles the FPS counter (top right, white at 60+ FPS, yellow under 60, red under 30, hidden while the F3 screen is up); it is saved. F11 (already in the game) and the new Fullscreen button toggle fullscreen (`Minecraft.isFullscreen()` added).
- `EntityRenderer`: the world uses the FOV setting (underwater is 6/7 of it, as 60 was of 70); the held item/hand is drawn with its own 70 degree projection (`handPass`), because with one shared projection the arm is stretched and thrown across the screen at wide FOV (seen at 100). Checked by screenshots at 70, 100 before and 100 after.

Fix: the FOV slider did not slide. `GuiVideoSettings.actionPerformed` rebuilt the whole screen after every click, which recreated the slider under the cursor and dropped the drag; sliders now skip the rebuild, and options are saved when the screen closes (`onGuiClosed`). Regression test: `-Dbetavk.bench=true -Dbetavk.guitest=true` presses and drags the real slider (kept after click, press 25% -> 49, drag 75% -> 91, past the end -> 110: PASS).

### FPS lock
`GameSettings.maxFps` (0 = unlimited, else 30-240 in steps of 10; saved as `maxFps`), a "Max FPS" slider in Video Settings, enforced by `Minecraft.limitFps()` at the end of each frame (park until 1.5 ms before the slot ends, then spin; the schedule restarts after a hitch instead of bursting). Measured (Vulkan, windowed): cap 60 -> 59.6 avg FPS, p99 16.7 ms, 1% low 59.9. The 144 cap could not be shown to bite because the unlimited ceiling on the display at that moment was 138 FPS. Slider test (`-Dbetavk.guitest=true`): left 30, middle 140, right Unlimited, PASS.

### Cinder benchmark tab
Stop button (ends the game, discards the partial run, and also skips the Vulkan half of a comparison); a progress card with "Run N of M · renderer · distance · distance k of 3", a percentage bar and the stage (starting the game / warming up / measuring), driven by the game's own `[bench] world ready` / `measuring` log lines; Run and Compare are disabled while a benchmark runs. Verified in the live app: start, progress 1% -> 7% (Warming up), Stop -> game gone, "partial run discarded".

### FPS lock: frame-pacing fix
Report: frame-time problems with the Max FPS slider. Cause: after a frame that overran its slot the limiter paid the time back (it kept the old schedule), so slow frames were followed by bursts of very short ones. Now an overrunning frame restarts the schedule from "now". Vulkan, windowed, 20 s flights, p99 frame ms / 1% low FPS: cap 120 12.88 / 77.6 -> 9.17 / 109.1 (target 8.33); caps 30/60/75/90/100 give p99 = 33.36/16.69/13.36/11.14/10.02 (targets 33.33/16.67/13.33/11.11/10.0). Caps above what the machine sustains (144 here, unlimited ceiling about 138 at the time) cannot be held, as expected. Isolated hitches of 20-40 ms (p99.9) and one of about 90 ms in each run are present at every cap and uncapped; they are chunk/GC work, not the limiter.

### Stutter fix: chunk loading no longer hitches (user report: stutters even uncapped)
Method: the benchmark can now attribute every frame longer than `-Dbetavk.bench.hitchms=N` to what ran on the game thread (chunk rebuild, game-thread terrain, populate, lighting, GC pause). Fullscreen, Vulkan, normal distance, before: 11 frames of 24-40 ms, one about every 2.7 s (each time the player crossed a chunk boundary), made of game-thread terrain generation (10-16 ms) plus populate of the whole new row of chunks (13-21 ms) in one frame; p99.9 32.5 ms.
Causes and fixes:
1. The prefetch only covered a circle of the render-distance radius, but the game keeps a SQUARE of about +-10 chunks loaded whatever the render distance, so the corners and the leading edge were generated on the game thread (`-Dbetavk.genmissdebug=true` prints those misses). `GenPool` now prefetches 3 chunks beyond the render radius and the whole +-12 square.
2. Populate is now deferred by default (`-Dbetavk.deferpopulate=0` turns it off): queued, drained at 3 ms per tick (6 ms when more than 12 are pending), spawn area drained before the first frame. Worlds differ from immediate populate in 0.023% of blocks (0.0014% in solid shape), see the earlier entry. It looked useless before only because the windowed numbers were noise.
After (fullscreen, Vulkan, uncapped, same flight): far / normal / short 339.8 / 368.7 / 398.8 FPS avg, p99.9 12.3 / 12.5 / 13.9 ms, worst frame 16.4 / 14.6 / 16.6 ms (was up to 38.7), at most one frame over 16 ms per run, game-thread terrain misses 101 / 172 / 58 (mostly world start). Cap tests earlier: see the FPS lock entries.
Remaining: about 1 frame in 10 takes 6-10 ms when uncapped at 370 FPS; it is `vkQueueSubmit` blocking in MoltenVK for a display drawable (submit p99 8.3 ms, max 14.5 ms on the submit thread, fence wait p99 4.7 ms on the game thread). 3 frames in flight (`-Dbetavk.frames=3`) gives 399 FPS and p99 9.5 ms (vs 372 / 10.1); 4 does not start. Default stays 2.
Fixed on the way: `VulkanRenderer.ringStamp` was hard-coded to 2 slots (crashed with `-Dbetavk.frames=3`). The harness' own mid-run screenshot (a 170 ms frame) is now excluded from the statistics.

### Benchmarks always fullscreen
`scripts/bench.sh` and Cinder's benchmark runs pass `-Dbetavk.fullscreen=true`; a benchmark no longer leaves fullscreen when the window loses focus (`Minecraft`, `betavk.bench` check).

### Walking hitch fix: chunk saving moved off the game thread (user report: hitches when walking around)
Why my benchmarks missed it: the flight pinned the world clock every frame, so the 40-tick autosave never fired, and the flight is noClip. New: `-Dbetavk.bench.walk=true` (a survival player on foot: collision, gravity, jumping over obstacles, turning when stuck, mob spawning), the clock is set once so autosave runs, and `FP` timers split every long frame into tick (spawn / unload / autosave with chunk count / scheduled ticks / block ticks) and render / present (`[hitch-parts]` lines with `-Dbetavk.bench.hitchms=N`).
Finding (fullscreen, Vulkan, normal distance, walking): a 14-21 ms frame exactly every 2.0 s, all of it autosave: `World.tick` -> `saveWorld(false)` -> up to 24 modified chunks per call, each building NBT, deflating and writing the region file on the game thread.
Fix (`McRegionChunkLoader`): the NBT is built on the game thread with private copies of Blocks/Data/SkyLight/BlockLight/HeightMap; deflate and region write run on a "Chunk writer" thread (under the `RegionFileCache` lock, because the cache closes evicted region files). `loadChunk` flushes first when that chunk has a write in flight; `saveExtraData()` (end of every full save) and `func_814_a` flush everything. `-Dbetavk.asyncsave=0` restores the synchronous behaviour.
Checks: after the fix no frame is attributed to autosave; worst frame in a 60 s walk 16.8 ms (p99.9 12.5 ms), 0 exceptions. Same-spawn worlds written with async saves: 625/625 chunks readable by WorldDiff, async vs sync 171 differing blocks, async vs async 315 (noise floor from earlier tests 110-201, lava), shape disagreement 1-3 of 18.9M. A world written by async saves reloads in the game (walk on it for 30 s) with 0 errors and 0 orphaned renderers.
Still seen occasionally while walking: one game-thread terrain miss of about 14 ms, a 14 ms random-block-tick frame, and the 6-12 ms MoltenVK submit waits described above.

### Quality-of-life features (batch 1)
Already in Beta 1.7.3 and left alone: item-name tooltips on hover, durability bars, shift-click.
- **Zoom**: hold C (rebindable in Controls as "Zoom"; saved as `key_key.zoom`). The FOV eases to 30% of normal (`EntityRenderer.updateZoom`), the mouse wheel changes the zoom level while the key is held (and does not change the hotbar), mouse sensitivity drops while zoomed. The hand keeps its plain 70 degree projection (the hand projection override now also triggers while zoomed).
- **Held-item name**: switching to an item shows its name just above the hearts for 2.5 s, fading out (higher when the armor row or air bubbles are showing). It retries until the name resolves instead of marking the item as seen with an empty name.
- **Double-click to gather**: double-clicking a slot while holding a stack collects the matching items from all other slots into the cursor stack (`Container` click mode 6; crafting output slots are skipped).
Test: `-Dbetavk.bench=true -Dbetavk.featuretest=true` (held name, zoom at a frozen camera, durability bar, gather: PASS). Notes for the next person: the benchmark world is saved on exit including the player's inventory, so a test must clear it; the game does not tick while its window is unfocused, so the test drives the HUD tick itself.
Not done, candidates: render distance in chunks beyond 16 (the renderer grid is capped at 400 blocks and cost grows quickly), drag-to-distribute stacks, sneak toggle, F3 biome line.

### QoL batch 2: tooltip fade, shift-crafting, drag in the inventory
- **Tooltips**: the held-item name now really fades out (the HUD leaves blending off, so the text alpha was ignored; blending is switched on for it; the fade lasts the last second) and sits a little lower (47 px above the bottom, 57 with armor or air bubbles); the hover tooltip in inventories sits closer to the cursor (6 px above instead of 12).
- **Shift-crafting**: shift-clicking a crafting output keeps crafting and moving the results into the inventory until the ingredients run out or it is full (`Container`, any `SlotCrafting`). Test: 16 planks in a column = 64 sticks, grid empty.
- **Hold and drag in the inventory** (`GuiContainer`, `Container.planDrag/applyDrag`): with a stack on the cursor, hold the left button and drag over slots to spread it evenly, or hold the right button to place one item per slot, with a live preview (white = gets items, red = cannot take any, with the amount). One slot visited is still the old plain click (so double-click gather, swapping, etc. are unchanged). Shift + left drag shift-clicks every slot you pass over (crafting outputs excluded).
Tests (`-Dbetavk.featuretest=true`): gather, shift-craft, left drag 3/3/3 with 1 left on the cursor, right drag 1/1/1/1, mid-fade screenshot: PASS.

### LOD: distant terrain (Options > Video > LOD: Off / 24 / 32 / 48 / 64 / 96 chunks, default 48; saved as `lod`)
Beyond the chunks meshed in full detail the world is drawn as cheap low-poly tiles out to the LOD distance, which pushes the view from about 200 blocks (the renderer grid is capped there) to up to 1,536 blocks.
- `dev.betavk.lod.LodManager`: tiles of 64x64 blocks = 8x8 cells of 8 blocks (height and colour of the surface at each cell's centre). A low-priority worker (`-Dbetavk.lodworkers`, default 1) samples the real terrain generator with its own provider (`ChunkProviderGenerate.lodTerrain`: the same noise and biome surface, no caves, no trees, no lighting), so the distant terrain matches the detailed one on approach. Grass uses the biome colour map, snow/ice in cold biomes by the game's own temperature rule, water at sea level.
- Each tile is one display list (top quad per cell plus skirts to lower neighbours; vertex colours with a baked directional shade and the current daylight, so it darkens at night; drawn untextured, no culling, under the normal fog, 2.5 blocks below the sampled height so it hides under the detailed terrain where they overlap). Lists are recorded 4 per frame, re-recorded a few at a time when the daylight changes, and dropped when far behind the player.
- `EntityRenderer`: far plane and fog extend to the LOD distance; the LOD pass runs right after the terrain pass. LOD is off in the Nether.
Measured (fullscreen, Vulkan, flight benchmark): short distance + LOD 64 397 FPS (short alone about 399) with the view out to 1,024 blocks instead of 64; normal distance 369.4 -> 361.2 FPS with LOD 64 (about 2%), p99 9.9 -> 9.7 ms, RSS +54 MB; far distance + LOD 64 339.5 FPS (340 without). About 1,030 tiles (16 chunks each, 10 ms per tile on the worker) fill the ring within about 10 s. Slow frames with LOD on are the same MoltenVK waits and periodic block-update ticks as without it.
Known limits of v1: no trees or caves in the distance, flat colours, one 8-block resolution at every distance, the sampling repeats work the detailed chunk generation also does near the boundary, and tiles are regenerated each session (not cached to disk).
`-Dbetavk.bench.lod=N` sets the LOD distance in the benchmark, `-Dbetavk.bench.time=N` the world time.

### LOD v2: three detail levels, smooth terrain, disk cache
- **Levels**: level 0 = 4-block cells (64-block tiles) from the edge of the detailed terrain to 384 blocks; level 1 = 8-block cells (128-block tiles) to 768; level 2 = 16-block cells (256-block tiles) to the LOD distance (up to 96 chunks). Every tile is a 16x16 grid; the rings overlap and the coarser level is drawn lower (2.5 / 5 / 9 blocks below the sampled height) so the finer one wins in the overlap.
- **Look**: each cell averages several samples of the real terrain generator (1, 4 or 16 columns per cell); the mesh is a smooth height field with corners shared between cells (and across tile borders), shaded from its slope against the sun for relief, with a little per-cell grain. Forest, rainforest, taiga, seasonal forest and swamp get a dark foliage speckle over the grass to suggest tree cover (population is not run for LOD). Skirts are only drawn on tile borders whose same-level neighbour is not ready yet.
- **Cache**: sampled tiles are written to `<game dir>/lodcache/v2/<seed>/L<level>/<tx>_<tz>.bin` (about 1.7 MB for a 96-chunk LOD) and read back on later sessions: a second run loaded 370 tiles from disk and sampled none. `-Dbetavk.lodcache=0` turns it off, `-Dbetavk.lodworkers=N` sets the sampling threads (default 1-2 by core count).
- **Cost** (fullscreen, Vulkan, flight benchmark, normal distance): LOD 96 372.8 FPS, p99 9.6 ms (369 / 9.9 without LOD); about 590 tiles sampled in the first ~60 s of a fresh world (56 ms per tile on average: level 2 tiles cover 256 chunks).
- Screenshots (`-Dbetavk.lodshot=true -Dbetavk.lodshot.wait=N -Dbetavk.bench.alt=35`: the camera stops, looks at the horizon in four directions once the LOD queue is empty, saves `/tmp/lod-1..4.png`). The pale translucent slabs on the horizon in those shots are the game's clouds, which now show much further out.
- Held-item name: moved down again (41 px above the bottom, 52 with armor or air bubbles); the inventory hover tooltip is back at its original height.

### LOD v3: the real blocks (user request: "use the original blocks as the base so you can barely tell")
The smooth shaded height field was replaced by what the real chunk mesher would draw for a surface:
- **Textured with the game's own atlas**: the top block's real texture on top (grass and leaves in the biome colour from the game's colour maps, snow cover and ice by the game's temperature rule, sand, gravel, stone, water at sea level), real side textures down the cliffs (top block's side, then up to three blocks of dirt, then stone: at most three quads per side), the game's face shading (top 1.0, z faces 0.8, x faces 0.6), and daylight through the lighting state's ambient term at draw time (dusk and night cost nothing and need no re-recording).
- **Five levels**: 1-, 2-, 4-, 8- and 16-block columns, with rings from the edge of the detailed terrain to 192 / 320 / 560 / 960 blocks / the LOD distance (up to 1,536). Tile edges 64 / 128 / 256 / 512 / 512 blocks (a 64x64 grid of cells for the first four levels). Each cell takes the surface height, top block and tint from up to 4x4 column samples of the real terrain generator (`ChunkProviderGenerate.lodTerrain`, low-priority workers, no caves or lighting).
- **Trees**: the population step is not run for LOD, so canopies are approximated at the density of each biome (forest 9 per chunk, rainforest 11, taiga 8, seasonal forest 5, swamp 4, a few in plains), deterministic per chunk, standing on grass: leaf-textured columns with the biome foliage colour and a log-textured trunk column below the crown.
- **Cost control**: meshes are built on the workers into captured vertex data (about 1 ms per tile); the game thread only records them into display lists under a per-frame budget (300k ints, `-Dbetavk.lodbudget`). Each tile is recorded as four quadrant lists so frustum and ring culling work on smaller pieces (a whole big tile drawn for a corner inside its ring was the first version's main cost). A tile is meshed only once its same-level neighbours are sampled (it used to be meshed 2.8 times). Rows of water or ice are one flat quad using the middle texels of the water texture. Faces wind counter-clockwise outward so back-face culling is on.
- **Disk cache** (`lodcache/v4/<seed>/L<level>/`, about 1.8 MB for a 96-chunk LOD, 2-4 KB per tile).
- **Measured** (fullscreen, Vulkan, flight benchmark at normal render distance, steady state after the fill, same session): no LOD 335.6 FPS (p99.9 13.05 ms); LOD 48 299.0 (12.40 ms, RSS +355 MB); LOD 96 291.4 (11.79 ms, RSS +565 MB); 4-7 frames over 14 ms in 40 s in every case. The first versions of this block LOD cost 26-40% (700 draws, 1.1M vertices a frame) before the culling, sub-list and meshing changes above; a fresh 96-chunk fill takes about 1-2 minutes in the background at 2 worker threads.
- Screenshot tool: `-Dbetavk.lodshot=true -Dbetavk.lodshot.wait=N -Dbetavk.bench.alt=12` (`/tmp/lod-1..4.png`, waits for the LOD queue to empty). `-Dbetavk.lodnodraw=true` generates and records everything but draws nothing.
- Known limits: no caves or ores, canopies are approximated (positions differ from the real trees, which appear when you get close), no biome variants of leaves beyond the foliage colour map, water is opaque and flat from a distance.

## LOD v4: real trees
- LOD trees are now the game's own: `LodTrees` replays the tree part of `populate` (same seed, same random sequence including the lake, dungeon, clay and ore draws, same tree generators and biome rules) on a stand-in `World` that knows only the terrain surface. Each tree stands exactly where the game will plant it, with its real trunk (log texture, spruce/birch variants), floating canopy (leaf box with underside, per-block-layer sides, spruce leaf texture, biome/pine/birch tint) and size. Coarse levels (8/16-block cells) draw canopies as leafy blocks and tint sparse ones into the ground colour.
- Checked against the real world: over a 14x14-chunk area every simulated tree matched a real one (176/176 leaf columns, identical heights); the real world had 2 chunks with extra or moved trees (a dungeon or cave room in the chunk shifts its draws; caves are not simulated). Test: `-Dbetavk.treetest=true -Dbetavk.treetest.half=7`.
- Fixed: trunk faces and leaf faces shared planes in trunk cells (z-fighting); leaves now start above the trunk top there. The bug that made the first version miss (a lapis ore draw counted twice) was found by comparing per-step random-call counts against the real populate.
- Tile cache bumped to v5 (canopy and trunk data per cell).

## LOD v4.1: leaves, ice and water
- Canopy per column is now the topmost run of leaves (bridging a single empty layer, which spruce rings need) instead of lowest-to-highest leaf, so big trees no longer get leaf curtains hanging down to the ground.
- 8- and 16-block cells no longer draw leaf boxes unless the cell is at least 70% canopy (8-block only); sparse and far canopies tint the ground instead of standing as dark slabs.
- Water and ice colour is computed, not tiled: the game's translucent water/ice composited over the real sea floor (depth, bed block, light lost per layer), constants calibrated from pixels of the real renderer (deep water about 41,54,165; ice over water about 97,125,177 in daylight). Previously LOD water was brighter and LOD ice almost white.
- Tile cache bumped to v6.

## LOD sampling yields to real chunks
- LOD tile sampling now rests after each tile (three times as long as it worked while real chunks are queued for generation or meshing, half as long otherwise) and waits briefly before starting a tile while the chunk queue is busy. Walking benchmark, LOD 48 vs 0, 40 s: real chunks generated 1048 vs 1045 (repeat runs of LOD off ranged 1045 to 1333), so a slowdown in the benchmark was not reproduced; this is for the first minutes after a LOD cache reset, when two workers were sampling flat out.

## Chunk fill-in no longer depends on frame rate
- Cause of "chunks generate super slow": the game handed at most 2 far chunk sections per frame to the meshing worker (the original game's limit), so the world filled in at 2 x FPS sections a second. My benchmarks ran uncapped at 300-400 FPS and never showed it; with Max FPS at 160 it is 320 sections/s, at 60 FPS 120/s, while a Far view is thousands of sections. `MeshPool.farBudget()` is now a rate (`-Dbetavk.meshrate`, default 900 sections/s, 0 = the old fixed 2 per frame), never below 2 per frame.
- Measured, Max FPS 160, flying 40 blocks/s, Far, LOD off, fresh world: sections missing within 96 blocks averaged 95.7 (max 209) before, 0.25 (max 2) after; initial fill about 5 s before, about 1 s after; FPS unchanged (156 vs 158).
- Benchmark knobs added: `betavk.bench.speed` (blocks/s), `betavk.bench.maxfps`. Chunk disk-load timing is now in the gen summary (0.1 ms per chunk, not a factor).

## LOD v4.2: sparse canopies, ice
- Canopies at 2/4/8-block cells are drawn when at least a quarter of the cell is leaves, as a box as wide as that coverage (a sparse spruce is a thin tree, not a bare trunk and not a slab); 16-block cells tint the ground harder (up to 90%) so snowy forests are no longer white. Cache v7.
- Ice colour re-measured with a like-for-like shot (same camera, real chunks vs LOD) at a frozen lake: the earlier calibration used a glancing, shadowed ice pixel. Ice is now the texture's (125,174,255) at 0.62 over the water layers below it over the sea floor, with the ice itself passing full daylight, which reproduces the pale blue (about 160,192,240) the game shows over a shallow lake. Deep water (32,48,160) re-measured too.
- Test hook: `-Dbetavk.findice=true` prints frozen lakes near the origin; `betavk.bench.speed=0` holds the camera still for A/B shots.

## LOD v4.3: translucent ice
- LOD ice is drawn the way the game draws it: the lake floor as seen through the layers below the ice (water over sea floor), then the real ice texture on top using its own alpha, with blending on for the LOD pass (one block per cell at the two finest levels so the texture mottling shows). Cache v8. Walking benchmark with LOD 48: 299.6 FPS, p99.9 9.9 ms, no holes (no cost from the blend state).

## LOD v4.4: translucent water, reversed-Z depth, ice colour at distance
- Water at the two finest levels is drawn like the game's: the sea floor (its real block texture, lit by the three light levels lost per water layer, black below five layers) with the water texture over it using its own alpha, plus wall skirts where floors step or meet the shore so nothing shows through gaps. Deep water is one black floor and merged runs of a single translucent quad. Cache v9.
- Depth: the Vulkan depth buffer is now reversed (1 at the near plane, 0 at the far plane, compare ops flipped, depth bias negated, clear value 0), with the perspective z built on the CPU as A + B*w (no cancellation). The standard mapping left float depth with about 0.8 blocks of resolution at 800 blocks, which is the z-fighting between LOD levels when zooming at distance; now it is even over the whole range. The projection matrix the game reads (frustum culling) is unchanged.
- Water and ice cells at coarse levels take the colour of their water samples only (snow and shore samples washed them out), and the LOD detail rings moved out (224/384/640/1024 blocks instead of 192/320/560/960).
- Walking benchmark LOD 48 after all of it: 235-251 FPS (was about 296 before translucent water and the blended pass); detail rings left at 192/320/560/960. This is the last change to the hand-rolled LOD; the next step is a Voxy-style design.

## Shareable build, milestone 1: your jar to a booted menu
- New `tools/mcprep` (ASM): obfuscated b1.7.3 jar + RetroMCP's mapping table -> a readable, access-widened jar in `build/mc/` (git-ignored), with the 17 LWJGL 2 classes the game uses redirected to our platform and graphics layer (`dev.betavk.platform.*`, `Gfx`, and new `dev.betavk.compat.*`: GLContext, ContextCapabilities, Controllers, Cursor, Lwjgl2Gl for the nine GL calls whose LWJGL 2 shape differs) and `paulscode.sound.SoundSystem` redirected to our OpenAL 3 `AlSoundSystem`. `LinkCheck` proves every call out of the jar exists on our side (0 missing).
- Milestone check: the **unpatched** game (no mc-src, no edits) started by `tools/m1boot/M1Boot.java` reaches the main menu on the Vulkan backend (screenshot identical in content to the current menu). `scripts/mcprep.sh [your-jar]` automates the preparation from a user's own jar.
- Plan and remaining milestones: `docs/SHARING-PLAN.md`.

## Shareable build, milestone 2: the patch framework
- New `agent` module: a `-javaagent` that applies patches to Minecraft classes as they load (ASM). Patch kinds: `atStart`, `atStartCancelable`, `atEnd`, `beforeCall`, `afterCall`, `redirectCall` (static and instance), `replaceBody`, `addField`; hooks are public static methods in our classes receiving `this` and the arguments. A patch whose target is missing throws (a mapping or version mismatch fails loudly), and an exception in a transformer halts the JVM instead of silently running unpatched. Class-file version 49 (the game's) needs no stack maps; newer classes get frames recomputed.
- `./gradlew :agent:selfTest` applies every patch kind to a toy class with bytecode verification on: all pass. On the real game (also with `-Xverify:all`): `atEnd Minecraft.startGame`, `atStartCancelable GuiMainMenu.drawScreen` and `redirectCall GuiMainMenu.drawString` run; the menu shows "Minecraft Beta 1.7.3  [patched]".
- New `hooks` module (our hook classes, `PatchSet`, and the `Boot` entry point; compiles against the user's readable jar, skipped when it is absent). `scripts/run-patched.sh` starts the game from the prepared jar with the agent attached.

## Shareable build, milestone 3: the small hooks
- Patch framework additions (all covered by `:agent:selfTest`): `onReturn`, `replaceFloat`, `afterFieldSet`, `atStartReturnIfNotNull`, `addMethod`.
- Ported from the in-tree edits to hooks on the user's own classes (no Mojang code): graphics backend start-up and the pixel-size window after `Display.create`; desktop mode for full screen; `-Dbetavk.gamedir`; the dead paid-account check; focus-loss behaviour; the FPS lock (`Opts.maxFps`); resize handling (no AWT canvas); mouse un-grab; F6 FPS toggle; mouse-wheel zoom; field of view (the game's FOV result is scaled, 70 = unchanged) with the hand keeping its plain 70 degree projection; zoom key (a real key binding in the Controls list, saved as `key_Zoom`) with slower turning while zoomed; the FPS counter and the fading held-item name; our options (`fov`, `showFps`, `maxFps`, `lod`) read from and written to the same `options.txt` the earlier build used, so existing files load unchanged; a Video Settings screen with FOV and Max FPS sliders (no screen rebuild while dragging, so the slider drags), LOD, Show FPS and Fullscreen.
- Checks on the real game, run with `-Xverify:all`: `-Dbetavk.test=hud` starts a world and screenshots FOV 70, FOV 100 and zoom (wider view, close-up, hand unchanged); `-Dbetavk.test=video` opens the screen, drags the slider, clicks the LOD and Show FPS buttons and verifies `options.txt`: all PASS.
- New `Boot` entry point replaces the in-tree `startMainThread` (same arguments as `dev.betavk.Main`).

## Hand model fix (reversed-Z)
- The vertex shader decided "perspective or not" by the length of the matrix's w row, which is the scale of the model-view transform, so the small, scaled hand model could fall under the threshold and get the orthographic depth path (bugged hand). The renderer now passes the flag explicitly (`normal.w`, set from the projection matrix) and the shader uses it.

## Voxel LOD v1 (shareable build)
- New `dev.betavk.vox` package in the `hooks` module: real voxels instead of a heightfield. Generated from the game's own generator (terrain, caves, biome surface) on a stand-in world, plus the replayed tree planting, snow and ice and per-voxel light; five levels by mipping; per-voxel meshing into display lists; quadtree selection so each spot is drawn at one level; translucent water and ice; caves and overhangs now show in the distance. Connected to the game only through `VoxHooks` (after the terrain pass, far plane, world reset).
- Checks: `-Dbetavk.test=voxunit` (mip rules, disk round trip, voxels vs the real world: 0.157% class differences, all leaf columns matched) and `-Dbetavk.test=vox` (screenshots in four directions; `betavk.test.perf=true` for FPS). Speed at 1080p Far: no LOD 323 FPS, LOD 24 285, LOD 96 275.

## Voxel LOD: seam audit
- Debug view `-Dbetavk.vox.debuglevels=true` (each level tinted) used to audit level borders and the hand-off to real chunks at several settings: no gaps or doubled surfaces found.
- Fixed a step at every level border: water and snow were scaled with the voxel size (sea level fell to 62.2 and snow thickened to 2 blocks at level 4); they now keep the game's heights (water 63.889, snow 1/8 block) at all levels.
- Harness: the vox test closes the game menu that opens when the window loses focus.

## LOD removed from every build (for now)
- In-tree build: the LOD call and far-plane push are gone from `EntityRenderer`, the LOD option from the Video Settings screen, and `lodChunks` is always 0 (a saved `lod:` value is ignored and no longer written). Shareable build: the voxel LOD patches, the LOD button and the `lod` option are removed; the voxel code stays in `hooks` (`dev.betavk.vox`) unconnected, to be revisited later.

## Shareable build, milestone 4: inventory
- `hooks/.../Inventory.java` (our own code, no Mojang code): double-click gathers matching items onto the cursor (a click mode the game ignores, handled by a start-of-method hook on `Container.func_27280_a`); shift-clicking a crafting result crafts until the ingredients run out or the inventory is full; holding a button and dragging over slots spreads the cursor stack (left: evenly, right: one each, with a tinted preview and the amounts), and shift-drag shift-clicks every slot passed. Screens are patched at the start of `mouseClicked`/`drawScreen` and the end of `drawScreen`.
- Check `-Dbetavk.test=inv` (strict verification on): gather (64 on the cursor, 31 left, other item untouched), shift-craft (64 sticks, 0 planks left), distribution (3/3/3 cursor 1; 1/1/1/1 cursor 6), and a real drag across three slots on the open inventory screen (3/3/3, cursor empty): all PASS, the same expectations as the in-tree `featuretest`.

## Shareable build, milestone 5: rendering core
- Patch framework: `redirectCallNth`, `replaceInt`, `redirectStaticRead`/`redirectStaticWrite`, `everywhereRedirectStaticRead` (a read of a static field in every Minecraft class), and `atStartCancelable` now works on methods with a result (returns null/0/false). All covered by `:agent:selfTest`. The agent log only lists classes it changed.
- `dev.betavk.hooks.mesh` (our code): far chunk sections are meshed on worker threads as in the in-tree build: a `ChunkCache` snapshot on the game thread, a worker with private Block copies, its own capturing tessellator, biome manager and lit flag, results turned into display lists on the game thread with a generation counter that drops stale results; per-frame time budget with deferred sections, the 900 sections/s rate, near sections stay synchronous. Connected to unmodified classes: `RenderGlobal.updateRenderers` (frame start, far budget constant, the far-section `updateRenderer` call), `WorldRenderer.setDontDraw`, `ChunkCache` (no tile entities and a private biome manager on workers), `Chunk.getBlockLightValue`'s lit flag, the Block comparisons in `RenderBlocks`/`BlockStep` (a worker passes private copies), and `Tessellator.instance` read everywhere becomes "this thread's tessellator".
- Vertex packing fixes (the same as in-tree): when a quad becomes two triangles the duplicated vertices carry the normal too, and `setNormal` masks each byte.
- Small corrections: better `NextTickListEntry.hashCode`, un-pooled boxes and vectors on workers, `Thread.stop()` replaced by `interrupt()`, the clipboard through GLFW instead of AWT, skin/cloak URLs only from `-Dbetavk.skinUrl`/`cloakUrl`.
- Checks: world renders with workers on; sync (0 workers) vs async (1 worker) screenshots of the same scene differ in 1.06% of pixels against 1.09% between two async runs (clouds and water animation), i.e. the same picture; at 1080p Far, fixed camera, the patched game runs 241 FPS against 235.6 for the in-tree build; the inventory and settings checks still pass with strict verification.

## Shareable build, milestone 6: world and chunks
- `dev.betavk.hooks.world` (our code, no Mojang code): the loaded-chunk map is an open-addressing int map instead of a HashMap whose keys collided along diagonals (`IntKeyMap`, swapped in with the new `replaceNew` patch); population is deferred to a queue drained under a per-tick budget in the original order (`Populate`, from the four `populate` calls in `prepareChunk`); terrain prefetch workers generate chunks ahead of demand with the game's own generator on a private stand-in world, and the game thread finishes the neighbour half of the lighting (`GenPool`, `provideChunk` returns a prefetched chunk when there is one, the spawn area is prefetched and populated before the first frame); chunk saves build the NBT with private array copies on the game thread and deflate/write on a background thread, with a flush before a pending chunk is read back and at the end of every save (`RegionWriter`).
- Checks (`-Dbetavk.test=world`): a worker-generated chunk equals the game's own (blocks, heights, sky light, lowest block); edited blocks are on disk after an asynchronous save and load back. Flying at 40 and 80 blocks/s in a new world, fullscreen, Far, 160 FPS cap: 157 and 153 FPS, sections missing within 96 blocks averaged 0.00 (max 0) at 40 and 12.2 (max 79) at 80 (the in-tree build measured 0.25 and 29.7 under the same flights).
- Test notes: a windowed Vulkan run is quantised to the display's 60 Hz by MoltenVK, so frame-rate tests must be fullscreen (`-Dbetavk.fullscreen=true`); `-Dbetavk.alwaysactive=true` stops the game treating an unfocused window as paused.

## Shareable build, milestone 7: switch-over
- `ThreadDownloadResources.run` is replaced by `hooks/Assets.run` (sounds and music installed from the asset index in `-Dbetavk.assets`, no download from the dead S3 bucket; 326 sound resources installed in the patched game). The session-server join in `NetClientHandler.handleHandshake` goes through `Assets.join` (opt-in `-Dbetavk.joinUrl`, otherwise a disconnect message). Skins and cloaks were already hooks (`-Dbetavk.skinUrl`, `-Dbetavk.cloakUrl`).
- Build split: `:game` is now only our code (renderer, compat layer, endpoints) and builds without `mc-src` (checked with `mc-src` moved away and a clean build); the OpenAL sound system moved to `:hooks`; everything that needs the decompile (old `Main`, mesh/gen/lod/bench classes, `WorldDiff`) moved to `:legacy`, included only when `mc-src` exists and used for 1:1 comparisons. `scripts/bench.sh` now runs `:legacy:runGame`.
- `scripts/run-patched.sh` picks up the asset store (`BETAVK_ASSETS` or the launcher's); README now documents the setup from your own jar. Screenshots that had been committed under `bench/validation/` (they contain game art) are untracked and ignored.
- Checked from a build without `mc-src`: `hud` (renders, exits), `inv` (gather, shift-craft, both drags PASS), `world` (worker chunk equals the game's own; async save then load PASS).
- Not ported, on purpose: the old benchmark harness and its frame-part timers (`FP`, `GenStats`), which were diagnostics tied to the in-tree classes; `betavk.test=fly` replaces them for the numbers that matter. The Swift launcher still starts the in-tree build; moving it onto `scripts/run-patched.sh`'s flow is open.

## Launcher on the shareable build
- `gradle :hooks:stageGame` stages our jars, the patch agent and the `mcprep` tool (`hooks/build/stage`, `launch.json` with `dev.betavk.boot.Boot`, `-javaagent` and the patch set). The launcher's setup gained a step "Prepare your jar": RetroMCP-Java fetches the b1.7.3 name table, `mcprep` writes `versions/b1.7.3/readable.jar`, the jar's resources are unpacked beside it (all under Application Support, nothing in the app). Play starts Boot with our hook classes, the readable jar and the resources on the class path. Old settings that point to `game/build/stage` are moved to `hooks/build/stage`.
- `--selftest` (a fresh prepare from the downloaded jar, then the patched game with the HUD test, sounds installed): PASS, exit 0, 326 sound resources.
- The Benchmark tab says the harness is not part of the shareable build (use `betavk.test=fly`); porting it is open.

## Benchmark harness in the shareable build
- `hooks/Bench` (our code, called once per frame from `MainLoop.afterFrame`): same method and result file as the in-tree harness (fixed seed, time-driven camera, warm-up, frame times, GC pauses, memory, holes, mesh stats), `-Dbetavk.bench*` properties unchanged, so the launcher's Benchmark tab and `scripts/bench.sh` work on the patched game (`BENCH_LEGACY=1` runs the in-tree build). Left out: the in-tree one-off modes (LOD shots, feature/GUI/mesh/gen tests, which are `betavk.test=*` now), the per-frame rebuild timing (rebuilds are the mesh workers' delivered sections) and the frame-part timers.
- Same run on both builds (Vulkan, fullscreen, Far, 10 s warm-up, 20 s): patched 336.1 FPS avg, 1% low 132.7, p99 7.54 ms, max 25.4 ms, holes 0; in-tree 331.2 FPS avg, 1% low 126.7, p99 7.89 ms, max 12.8 ms, holes 0. Within run-to-run noise on the averages; the patched run's single 25 ms frame was not investigated.

## Parity check: shareable build against the in-tree build
- **Screenshots** (`-Dbetavk.shots=DIR` with the bench world, in both builds; 13 scenes: biomes, ocean, sunset, night, aerial; 1280x720, same seed, places, clock, weather, every section built). Found and fixed on the way: not a rendering difference but leftover view-bob state in the in-tree player (a 0.23 degree camera tilt that the patched game does not have); the capture now zeroes bob in both. After that, mean |diff| per scene is 0.0 to 1.5 / 255 for Desert, Taiga, Tundra, Swamp, ocean, sunset and night, which is the same as running one build twice. What remains is cloud phase and tree placement (Forest, Rainforest, aerial shots), which also differ between two runs of the in-tree build alone (Forest-day 21.7 and Rainforest 4.7 / 255 in-tree against itself).
- **Performance** (Vulkan, fullscreen, uncapped, 10 s warm-up, 30 s, two runs each, patched / in-tree): Far 336.4, 327.9 / 341.0, 297.0 FPS; Normal 411.9, 359.2 / 411.4, 359.2; Short 495.1, 495.9 / 503.5, 489.7; walking 297.8, 295.3 / 298.8, 298.1. p99 and 1% lows within noise; holes 0 everywhere except Short (average 1.07 and 0.59 patched against 0.41 and 0.28 in-tree, max 25 against 7). Resident memory is higher in the patched game at Normal and Short (about 1.3 GB against 0.8 GB).
- **Worlds** (`-Dbetavk.worldgen=true`, 25x25 chunks around 0,0, then `WorldDiff`): patched against in-tree differs in 0.006 to 0.041% of blocks, patched against itself 0.022%, in-tree against itself 0.022%: the same load-order variation (the spawn point is random). Terrain shape disagreement 0.0014% or less everywhere.
- **Fresh clone**: a clean `git clone` plus `scripts/mcprep.sh <jar>` plus `scripts/run-patched.sh` builds and runs (HUD test, 326 sounds). Fixed a false "does not look like the b1.7.3 jar" warning in `mcprep.sh` (a pipefail effect).

## Memory: patched build resident size
- The patched game sat at about 1.3 GB resident at Normal/Short distance against about 0.8 GB in-tree. Not a leak: live heap after GC is 150-200 MB in both. G1 grows the committed heap to 700+ MB after the start-up burst of world generation (the in-tree build does it in 3 of 8 runs, the patched in 7 of 8). `-Xmx1g`, or `-XX:MaxHeapFreeRatio=40 -XX:MinHeapFreeRatio=15`, bring it to 820-840 MB with the same FPS and pauses; with `-Xmx1536m` plus those ratios 4 of 4 runs stayed at about 830 MB, with only the ratios 1 of 2. `scripts/run-patched.sh` and the launcher's Balanced profile now use them (launcher default heap 1536 MB; saved settings keep their value).

## Best heap size
- Heavy flight (50 blocks/s, Far, 70 s, two runs per size, patched; G1 with the free ratios): 512 MB fails to start (OutOfMemory); 768 MB runs but spends the most time in GC (about 1.6 s of 70 s, 1% low 59-70 FPS); 1024 and 1536 MB about 1.6-1.8 s GC; 2048 MB and above about 1.0-1.2 s GC; FPS the same from 1024 MB up (248-264 average). Longest pauses grow slightly with size (6-7 ms at 1 GB and 1.5 GB, 10-14 ms at 2 GB and above). In-tree build, same flight at 2 GB: the same behaviour.
- Live heap after GC climbs about 200 MB per 30 s in that flight (243, 433, 650 MB) in both builds: b1.7.3 single player never unloads chunks (nothing adds to the drop set), so memory is roughly 250 MB plus 70 KB per loaded chunk for the whole session. Walking an hour at Far is about 1.5 GB; the fast flight is ten times quicker than walking.
- Normal flight, four runs each: 2 GB and 3 GB caps both stay at 800-870 MB resident (8 of 8). So the free-ratio flags keep memory low and the cap is only the ceiling: default is now 3072 MB (`run-patched.sh`, launcher), 2-4 GB is fine.

## Chunk unloader (patched build only)
- `hooks/world/Unloader`: b1.7.3 single player never unloads a chunk (nothing puts one in the provider's drop set), so memory grew by about 70 KB per chunk seen, and the queue of scheduled block updates (water and lava spreading) grew without bound while flying because chunk generation schedules far more than the 1000 per tick the game handles (1.28 million `NextTickListEntry` after 2.5 minutes at 50 blocks/s). Every tick up to 5 loaded chunks outside the view plus 10 chunks (27 at Far) are put in the game's own drop set, which saves them (asynchronously) and frees them; scheduled updates outside that range are removed (4000 checked per tick, the game would drop them unticked anyway). `-Dbetavk.unload=false` turns it off, `-Dbetavk.unload.margin` and `-Dbetavk.unload.pertick` tune it. Not in the in-tree build.
- Check (`betavk.test=unload`): a gold block placed at spawn, the player flies 1600 blocks away, chunk (0,0) is unloaded after 0.3 s, back at spawn the block is read back from disk and is still there; world and inventory checks still pass.
- 270 s flight at 50 blocks/s: live heap after GC stays at 227-276 MB (without it 238 to 497 MB and climbing, 865 MB at 100 s in an earlier run). Cost: 0.14 ms per tick on average, 1.6 ms at most. FPS equal at walking-flight speed (258 and 245 against 245 and 247); in the extreme flight (about 70 chunks a second) p99 is about 3 ms higher (20.2 against 17.3 ms, two runs each) and 1% low about 7 FPS lower.
- The unloader is now off by default (vanilla keeps every visited chunk loaded and simulated); `-Dbetavk.unload=true` turns it on. Kept for later.

## Drag spreading shows the item
- While a left or right drag spreads the cursor stack, every empty slot it will fill now shows the item (a ghost icon under a light tint) next to the amount it will get; before, only the number showed. Slots that already hold the item keep their icon. `betavk.test=inv` with `-Dbetavk.test.dragshot=PATH` holds a drag and saves a picture of it.
- Shift-craft checks widened: torches from two ingredients (64 coal over 64 sticks, 256 torches, nothing left) and chests in a 3x3 crafting table (8 stacks of planks, 64 chests, nothing left).

## Inventory conveniences (patched build)
- `hooks/InventoryPlus`, all as sequences of the game's own window clicks (so they work in single player and on a server): number keys 1-9 over a slot swap it with that hotbar slot (refused when the item would not fit the other slot, so nothing ends up on the cursor); Q over a slot drops one item, Ctrl+Q the whole stack; shift + double-click moves every stack of that kind from that side; scrolling over a slot moves one item to the other side (down) or pulls one of the same kind from it (up; hotbar and main inventory are the two sides when no container is open); a small Sort button above the inventory and above chests merges partial stacks and orders them (blocks before items, by id, damage, bigger stacks first); a second line "Durability: left / max" under the item name for tools and armor.
- Checks (`betavk.test=inv`, new): swap with a full and an empty hotbar slot, Q and Ctrl+Q, wheel both ways, shift + double-click (50 cobblestone to the chest, dirt kept), sort of a messy chest, and the furnace output (shift-click on it already moves the whole stack in vanilla, 40 of 40). `betavk.test=invshot` takes pictures of the chest and inventory screens (Sort buttons and the durability tooltip).

## Quality of life, round 1 (patched build)
- **Options screen** as newer versions lay it out: FOV slider first (moved from Video Settings), Difficulty, Sensitivity, Invert Mouse, Music & Sounds..., World..., then Video Settings, Controls, Done (`hooks/OptionsScreens`).
- **Sensitivity** shows a percentage on a wide exponential scale (6% to 1600%, 100% at the default slider position, which still turns exactly as vanilla does).
- **GUI scale** is Auto, 1x, 2x, 3x, 4x (vanilla stopped at 3x), limited as before by a 320x240 minimum scaled size, so 4x needs a large window.
- **Music & Sounds** screen: master volume, music, sound effects (the game's two sliders) and ambient (weather and caves). Master and ambient are applied in our sound system, so they affect sounds that are already playing; checked with a volume-mix test.
- **F3** adds block and chunk coordinates, facing with yaw and pitch, biome, sky and block light, the block looked at (name, id, metadata, position) and the time of day, under the game's own lines.
- **Middle-click pick block**: selects the item that places the block, from the hotbar or fetched from the inventory into an empty hotbar slot; nothing when you have none (wool colour and the items for redstone, doors, signs, beds, cakes and so on are matched).
- **Worlds**: a Resume button on the title screen for the world played last; the world list can be sorted by last played (the game's own order) or by name, and shows each world's seed; a World screen with a periodic autosave (level, player, changed chunks; 189 ms in a test world) and a backup zip when a world is opened (keeps the newest 3, 5 or 10, none within five minutes of the last, fast compression).
- Fixed a crash of the earlier world hook: leaving a world to the title screen with a population still queued could run it with no view entity set (lava meeting water plays a sound that needs one).
- `mcprep` now clears the synthetic flag on fields and static accessors so our code can reach inner-class links like the world list's slot; checks: `betavk.test=video` (all the screens, labels, the saved file and the volume mix), `inv`, `worlds` (Resume, order, seeds, backup pruning, autosave), `f3` and `invshot` (pictures).
- Not changed on purpose: sprinting and anything else that alters how the game plays.

## Launcher redesign
- **New look** (`Theme`): an ember-and-obsidian palette that follows light and dark mode, one card style, gradient primary buttons with glow and press feedback, sliding segmented controls. A left sidebar (Play, Worlds, Settings, Advanced) replaces the row of icon pills; Benchmark and Logs moved under Advanced; the status of the install sits at the bottom of the sidebar.
- **Play page**: a hero card with a new animated scene (a blocky landscape in four depth layers with haze, a day that passes starting from the real time, a square sun and moon on arcs, clouds with shaded undersides, stars, trees, a lake that shimmers under the sun, fireflies and embers), a card that tilts toward the pointer with a moving glare, a greeting by time of day, three quick cards (player, window or fullscreen, Vulkan or OpenGL) and your recent worlds. Staggered entrance animations; Reduce Motion is respected and the scene stops while the game runs.
- **Guided setup** (`SetupWizard`): opens by itself on first run, or from Settings (Run setup again). Choose "Download it for me" or "Use my own copy" (it finds the b1.7.3 jar the Minecraft launcher left on the Mac and checks its checksum against Mojang's), press Install everything, and Java, the game, the patching (name table, remap, access) and the sounds run one after another with a progress ring, a step list that animates, plain-language errors and a Try again button. The game build (our jars, the patch agent and the preparation tool, no Mojang code) is now shipped inside the app by `build_app.sh`, so setup needs nothing else from this repository.
- **Settings** in plain terms: performance presets (Recommended, Smooth, Low memory) with Fine-tune hidden under a disclosure, display mode and window size, files and setup, about. Worlds page restyled with thumbnails.
- **New icon**: a cube of glowing blocks lifting off sparks on an obsidian plate (`Icon/make_icon.swift`).
- `--snapshots` renders every page in light and dark, the setup in its four states and the scene at four times of day. `--selftest` still passes with the bundled game build. Not exercised on a clean Mac: the Java download inside the wizard and the "use my own copy" path with a jar picked by hand.

## Cinder brand: the Fissure mark
- New logo (`launcher/Icon/make_icon.swift`, original art): a dark faceted stone split by one angular opening with a glowing core, an ember cooling into ash. Graphite base, one warm accent. One geometry feeds everything: the macOS icon (`Icon/Cinder.icns`), and in `docs/assets/` the icon PNG, the one-colour mark in black and white PNG and as `mark.svg` (uses `currentColor`), horizontal lockups for dark and light backgrounds, and a 1280x640 banner for the repository's social preview. The README opens with the banner.
- The app bundle keeps its file name (`BetaVulkan.app`); Finder, the Dock and the menu bar show "Cinder" through localized bundle names (Finder reports the displayed name as Cinder.app).
- Icon decision: back to the original Cinder icon (the ember-lit cube on a dark plate). The Fissure mark, its lockups and the banner are removed; `docs/assets/icon.png` is the original icon and the README shows it.

## Mouse: centred cursor on open, no camera snap on close
- `platform/Mouse.setGrabbed`: releasing the cursor (a screen opens) now centres it in the window after the mode switch; GLFW otherwise restores it to where it was when it was captured, so the inventory opened with the pointer off to one side. Capturing it (a screen closes) clears the accumulated movement and ignores movement for 80 ms, so a mouse move in the same instant no longer turns the camera in one jump.
- Check (`betavk.test=mouse`, fed through the same cursor callback): movement arriving right after the capture gives dx 0, dy 0; 120 ms later the mouse turns the camera again; after a release the cursor reads the centre of the window (427, 240 of 854x480). The real pointer position after the switch was not watched on screen (tests never capture the cursor).

## Movement keys no longer stick when a screen opens
- `hooks/Keys`: in Beta a movement key pressed in the same tick as the inventory key, but after it, was recorded as held after the screen had cleared the keys, and the screen then swallowed the release, so the player walked on with the inventory open. Now a movement press does not count while any screen is open (`EntityPlayerSP.handleKeyPress`), and when the game takes the mouse back (`Minecraft.setIngameFocus`) the six movement keys take the state the keyboard is really in, so holding W through an inventory visit walks on and a released key stays released.
- Check (`betavk.test=keys`): W counts while playing; opening the inventory clears it and a W press right after is ignored; the player's forward input is 0 with the inventory open; closing with W held walks on; closing with nothing held stands still.

## Renamed to Silica, with a new theme and icon
- The launcher is now **Silica** (silica is sand, glass and what chips are made of; "Cinder" was also the name of a well-known C++ library and an OpenStack service). The bundle is `launcher/Silica.app` with the executable `Silica`; every text in the app says Silica. Unchanged on purpose so existing installs keep working: the data folder `~/Library/Application Support/BetaVulkan`, the bundle id `dev.betavk.launcher`, the Swift package name and the `-Dbetavk.*` properties.
- **Theme**: glass and sand. Cool slate surfaces, a teal-to-blue glass accent for buttons, selection and progress, warm sand for hints and warnings (`Theme.tint`, `tintDeep`, `sand`).
- **Icon and brand** (`launcher/Icon/make_icon.swift`, original art): a silicon wafer, a disc with one flat edge etched into dies, with a single die lit in warm sand. `docs/assets/` has the icon, the one-colour mark (black, white, SVG), lockups for dark and light backgrounds and a 1280x640 banner; the README opens with the banner.
- `--selftest` passes from `Silica.app` (saved settings that pointed into the old bundle fall back to the game build inside the new one).
