# MascotM3G

A MascotCapsule v3 implementation for J2ME that rasterizes through **M3G (JSR-184)**.
Created by **Jamisson Tavares** ([@jamisson2006](https://github.com/jamisson2006)) as a fork of
[MascotME](https://github.com/rmn20/MascotME) by Roman Lahin and Yury Kharchenko.

> **Status: experimental (0.1.0).** Tested on KEmulator (KEmnn 2.22.1) only, not on real hardware.

## Screenshots
**Deep Abyss 3D** running on MascotM3G, with a character model open in the M3G View:

![Deep Abyss 3D running in KEmulator next to the M3G View](screenshots/deep-abyss.png)

**Robot Alliance 3D** model mirrored as an M3G `Group`:

![Textured robot model in the KEmulator M3G View](screenshots/robot-alliance-m3g-view.png)

## Why
MascotCapsule games normally depend on a native implementation or a software renderer.
MascotM3G explores a different path: hand rasterization to the M3G API, and expose the models
as M3G objects, which helps with study and preservation of these games.

## What changed from MascotME
| Area | MascotME | MascotM3G |
|---|---|---|
| Rasterization | Software, in Java | M3G immediate mode (`M3GRenderer.java`) |
| Output | Own framebuffer drawn with `drawRGB` | Drawn directly on the game's `Graphics` |
| Textures | Paletted byte arrays | Paletted `Image2D` / `Texture2D`, created on demand |
| Model inspection | None | Optional M3G nodes (`M3GModels.java`) |
| Framebuffer ini options | Available | Removed |

## How it works
MBAC/MTRA parsing, animation, transforms, lighting, clipping and polygon sorting run in Java, as in MascotME.
`M3GRenderer` draws the resulting screen-space triangles with M3G immediate mode, without a depth buffer,
straight onto the game's `Graphics`. The software rasterizer has been removed.

With `m3gModels=1`, every drawn figure is also mirrored as a textured M3G `Group` in its current pose,
so it can be inspected in KEmulator's M3G View.

## Compatibility tests
Tested on KEmulator (KEmnn 2.22.1).

| Game | Runs | Models in M3G View |
|---|---|---|
| Robot Alliance 3D (240x320) | Yes | Yes |
| Deep Abyss 3D | Yes | Yes |
| Honey Cave 3D (176x220) | Converted, result not yet recorded | Not yet recorded |

Game files are not distributed with this project.

## Requirements
MIDP 2.0, CLDC 1.1 and JSR-184.

## Building
Compile `src` against the MIDP 2.0, CLDC 1.1 and JSR-184 APIs, then preverify.
ECJ can do both with `-source 1.3 -target cldc1.1`.

## Using it in a game
Add the compiled classes to the game JAR. Emulators and phones with built-in MascotCapsule will
ignore classes in `com.mascotcapsule`. To force MascotM3G, rename the package
(for example to `com.mascotm3g`) both in these sources and in the game's class references.

## Viewing models in KEmulator
1. Add `m3gModels=1` to `mascotme.ini`.
2. Play until the models you want have appeared on screen.
3. Open the M3G View and select a `Group` node.

## mascotme.ini
Optional file in the JAR root, one `key=value` per line. All options are off (`0`) by default.

| Key | Effect |
|---|---|
| `m3gModels` | Mirror figures as M3G nodes (uses extra memory) |
| `showFPS`, `showTimeMetrics`, `showHeapUsage` | Debug overlays |
| `horizontalFovFix` | Fix the narrow field of view of portrait games run in landscape |
| `fbSizeWorkaround` | Detect the screen size with a dummy Canvas |
| `noNearClipping`, `noFarClipping`, `noToonSplitting` | Skip clipping or toon splitting |
| `noLighting`, `noEnvMapping`, `noBlending` | Disable rendering features |

## Known limitations
- M3G has no subtractive blending. It is approximated as `dst * (1 - src)`, and textured polygons ignore shading.
- With a single texture unit, sphere mapping needs a second pass per triangle and may show artifacts with color keys.
- The M3G View mirror covers only figures that have been drawn. It does not include sprites, primitives,
  command-list geometry, lighting, sphere maps or blending, and instances of one figure share one node.
- With `noNearClipping=1`, very large coordinates may overflow 16-bit vertex arrays.
- MascotME's framebuffer options (`fbClearColor`, `halfResRender`, etc.) no longer exist.

## Roadmap
These are ideas, not yet implemented.
- One node per figure instance
- A full per-frame `World` with a perspective camera
- Sprites, effects and primitive geometry as M3G meshes
- Testing on real JSR-184 phones
- Checking glTF export of the mirrored models

## Credits
- **Jamisson Tavares**: creator of MascotM3G, direction and testing
- **Roman Lahin** and **Yury Kharchenko**: [MascotME](https://github.com/rmn20/MascotME), the base of this project

MascotCapsule is a technology of HI Corporation. This project is not affiliated with or endorsed by it.

## License
MIT, see [LICENSE](LICENSE). MascotME code belongs to its authors; MascotM3G changes are by Jamisson Tavares.
