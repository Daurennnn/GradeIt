# How it was made

Every idea in the app, in the order a picture passes through it, so that you can understand it or build your own. Names in `code` are in the [code reference](REFERENCE.md).

[1 Light, curves, colours](#1-light-curves-and-colours) · [2 Log to normal](#2-from-log-to-a-normal-picture) · [3 RAW](#3-raw-files) · [4 A node](#4-inside-a-node) · [5 Selections](#5-selections) · [6 Blur, noise, effects](#6-blur-noise-and-effects) · [7 Joining nodes](#7-joining-nodes) · [8 Scopes](#8-scopes) · [9 Automatic balance](#9-automatic-balance-and-matching) · [10 Tracking](#10-tracking) · [11 Quick preview](#11-a-quick-preview) · [12 Export](#12-export) · [13 LUTs](#13-luts) · [14 Tests](#14-tests) · [15 Tools](#15-tools-used)

## 1 Light, curves and colours

A camera measures light: twice as much light, twice the number. Files don't store that number directly, because eyes notice small differences in the dark and hardly any in the bright. A **transfer curve** gives dark tones more room.

- Normal video (Rec.709) holds about 6 stops, one stop being a doubling of light.
- **Log** curves give every stop the same room and hold 12 to 17 stops. Seen as if it were normal video, that looks grey and flat.
- **HLG** and **PQ** are the curves of HDR screens.

The three colour numbers also need a meaning: *which* red is "red"? That is the **gamut**, three points on the CIE chart. `Gamut` calculates from them the 3 × 3 matrix that turns one kind of red, green and blue into another, through the XYZ values of the human eye. If white differs too, the Bradford method moves it.

`Curve` holds the formulas as eight numbers each, so one shader can do all of them (`cst.glsl`). The numbers come from the makers' papers. `ColourTests.kt` goes there and back with each curve; all were compared with the library [colour-science](https://www.colour-science.org).

## 2 From log to a normal picture

`Cst` puts it together: undo the curve → light → matrix → fit into the screen's range → the curve of the target.

The step in the middle is the **tone curve**. Light reaching 6 stops above middle grey must fit into a screen that ends 2½ stops above it. Cutting it off gives white patches, squeezing evenly gives a dull picture. So

    y = k · (x / (x + s))^1.25

keeps middle grey at a fixed place, stays nearly even around it, and bends towards white. `s` is found by halving an interval until grey fits. The curve works on red, green and blue separately, which lets strong lights fade to white as on film.

**Last or first.** Colourists usually grade the log picture and transform it at the end: there each stop takes the same room, so gain and offset act like exposure and nothing is cut off yet. `Input.first` moves the step before the nodes, for LUTs that expect a normal picture.

## 3 RAW files

`RawPhoto` reads DNG, which is a TIFF file with extra fields:

1. **Unpack** (`samples`): plain, deflate, or lossless JPEG (`Ljpg`): every value is guessed from its left neighbour, and only the difference is stored, in Huffman codes. Tiles are unpacked on all cores.
2. **Black and white level**: a sensor doesn't count from 0. Subtract the black level, divide by the range.
3. **Lens shading** (gain map), if the file has one.
4. **White balance**: the file says which numbers a grey thing has.
5. **Missing colours**: every sensor point sees only red, green or blue. `demosaic` uses the 5 × 5 filters of Malvar, He and Cutler: the plain average of the neighbours, corrected by how much the known colour bends at this place. Then coloured specks are calmed. For the preview, 2 × 2 points become one, which needs no guessing.
6. **Camera colours → Rec.2020** with the matrix in the file.

The result is light in 16-bit floats. For the nodes it becomes a log picture (DaVinci Intermediate curve), so a RAW photo is graded exactly like log video.

## 4 Inside a node

`node.glsl` runs once per node and point. The order follows Resolve:

1. Noise reduction, colour fringing, blur or sharpen, midtone detail, dehaze (they use neighbouring points)
2. **Primaries**: exposure, temperature and tint, lift, gain, gamma, offset, contrast around the pivot, shadows and highlights
3. **Log wheels**: each range has a weight that fades into the next one
4. **HDR wheels**: the brightness is translated into stops from middle grey; six soft ranges share the picture
5. **Curves**, soft clip, then the hue, saturation and luminance curves and the **warper**
6. Colour boost, saturation, hue, **mixer**
7. **LUT**
8. Glow, halation, mist, vignette, grain
9. Selection and joining

*Lift, gamma, gain:* `out = (in · (gain − lift) + lift)^(1/gamma)`. Lift turns the line around white, gain turns it around black, gamma bends it with both ends fixed, offset moves it.

*A wheel's ball* has two directions but must change three colours. Up is red, right is blue, as on the vectorscope, and green is calculated so that the brightness stays the same.

*Curves* are drawn through the points with a monotone spline, which never swings beyond them (`Spline`), and stored as a table of 1024 values. The "hue vs" curves are closed: the right end continues at the left.

*Warper:* every moved handle pulls colours near it on the hue–saturation disc, weaker with distance; the result is a table of 64 × 64 shifts.

All numbers of a node travel in one array, `uP`. `P.header()` writes a name for each into the shader, so Kotlin and shader can't disagree about the order.

## 5 Selections

`key.glsl` gives every point a number from 0 to 1.

- **Qualifier**: hue, saturation and luminance each give 1 inside the range and fade over the softness; the three are multiplied. *Clean black* and *clean white* stretch the result, blur softens it.
- **Windows**: circle, rectangle and gradient are distances calculated in the shader. Polygons and curves are painted into a small picture with Android's `Canvas` and blurred.
- Windows add up, subtracting ones cut out, and qualifier × windows is the selection. The node mixes its result with its input by that number.

## 6 Blur, noise and effects

A blur is split into sideways and downwards, which costs 2 × 13 instead of 169 reads per point. Large ones run on a copy of ½, ¼ … size; after a strong blur nobody can tell.

**Noise reduction** (`nr.glsl`) is a bilateral filter in luminance and colour difference: neighbours count more, the more similar they are, so edges stay. Colour can be calmed much more than brightness without being noticed.

**Halation** is a red blur of the brightest parts, as light reflected from the back of a film. **Grain** is random per frame, strongest in the middle tones, and its size is a share of the picture height, so preview and export match. **Dehaze** finds local contrast that a veil has lost and stretches it.

## 7 Joining nodes

Every node has a number, the number of the node it gets its picture from, and the one it gets a selection from; 0 is the clip (`Graph.kt`). Only mixers have a list of several. That is all a tree needs. After each change `Grade.tidy` sorts the nodes so that every node comes after those it depends on; a connection that would make a circle is refused by `Grade.can`.

`Pipeline.nodes` walks through that list. In a mixer, `mix.glsl` puts the pictures together:

- *Parallel*: `a + b − common`, where *common* is the last picture both branches share (`Grade.common`). So only the changes of the branches are added, not the picture itself twice.
- *Layer*: b lies on a with a blend mode, where b's node has selected something.
- *Key mixer*: puts selections together: any of them, only where all are, or the first without the others.
- A selection travels in the fourth channel (alpha) of each picture. A node with a blue line multiplies its own selection by that one, or by the opposite of it; *Outside* is just that.
- A *matte* is a picture from a file, kept by the app as grey values (`Mattes.kt`) and drawn into the same channel (`matte.glsl`).

A picture is given back to a `Pool` as soon as no later node needs it: making new ones for every frame would be slow. A node with nothing set hands its picture on without any work.

Grades from before 0.4 were a row in which each node said how it joins the ones before; `Grade.chain` turns that into connections. In 0.4 any node could take several pictures; `Grade.tidy` puts a mixer in front of those.

**The tree on the screen.** `TreeView` finds the nearest point, line or node under the finger. A line in the hand has one fixed end; when it is let go, it is connected, led elsewhere, or, on an empty place, cut. Nodes find their own places until you move one or draw a line; then all keep theirs. The small pictures are the grade calculated up to that node.

*Code: `Graph.kt`, `Pipeline.nodes`, `mix.glsl`, `matte.glsl`, `Mattes`, `TreeView`*

## 8 Scopes

The preview draws a second, small copy (256 points) of the finished picture and reads it back. `ScopeMath` counts it on another thread:

- waveform: one counter for each pair (column, brightness); more hits, brighter dot
- parade: the same three times side by side
- vectorscope: counters over the two colour differences CB and CR of Rec.709
- CIE: back to light, to XYZ, then x = X / (X + Y + Z), y = Y / (X + Y + Z)

A square root before drawing makes rare values visible beside frequent ones.

> **A trap worth knowing.** Filling a texture binds it to the active texture place, and pushes out whatever was bound there. If a table is made while the inputs of a shader are being set up, the shader reads the wrong one, but only the first time. All filling is therefore done in a place no shader uses (`spare`).

## 9 Automatic balance and matching

`Auto.balance`: for each colour, the darkest and brightest percent of the picture are looked up. Lift and gain bring them to the same black and white; gamma brings the middle of the three nearer together, but not all the way, so a sunset stays warm. For a log clip that is transformed last, "white" is not 1 but the value that becomes white after the transform (`Auto.ends`). `Auto.white` does it with one point the person has tapped. `Auto.match` brings black, middle and white of each colour to those of another clip.

## 10 Tracking

`Tracking.move`, after Lucas and Kanade (1981). In the window, up to 60 **corners** are chosen, places where the brightness changes in two directions, because an edge alone can slide along itself. For each, the method asks: which shift explains the difference between the two frames best, given the slopes of the picture? That is two equations with two unknowns, repeated a few times, first on a quarter-size picture for large movements, then finer.

Every point is followed there and back again; if it doesn't return, it is dropped. From the rest, shift, size and turning are fitted, points that disagree are left out, and the fit is repeated.

## 11 A quick preview

- The nodes work at the size shown on the screen, not at the size of the file. Sizes of blur, grain and windows are shares of the picture, so it looks the same.
- While a wheel is dragged, only the newest setting is drawn; older ones are skipped (`Stage.request`).
- Seeking: one at a time, always to the newest wished moment.
- Video frames stay on the graphics chip all the way (`SurfaceTexture`).
- *Automatic quality* halves the size when frames take longer than the video allows, and goes back when there is time.
- **Proxies** are small copies in which every frame is a complete picture (keyframe). Large phone videos store one per second or fewer, and to show a moment in between, the phone has to decode everything since the last one. That, more than the size, makes scrubbing slow.

## 12 Export

`Exporter` connects the video decoder's output to the shaders and their output to the encoder's input surface. No frame passes through the processor. Android's encoders and decoders run at their own pace, so one loop feeds and empties both. Sound packets are copied unchanged if they are AAC, otherwise decoded and written as AAC.

Large photos don't fit into one texture on every phone, so they are made in **strips** with an overlap, large enough for the largest blur (`Pipeline.strip`). TIFF gets the 16-bit values; 8-bit formats get half a step of noise (dither) against stripes in skies.

10-bit export draws into an encoder surface with 10 bits per colour and marks the file as Rec.2020 with HLG or PQ.

## 13 LUTs

A `.cube` file is a cube of colours: for 33 × 33 × 33 inputs the output, everything between is interpolated by the graphics chip. *Exporting* one is simple with this design: a picture that holds each of these inputs once goes through the pipeline (`Pipeline.bake`). Everything that depends on the place, such as windows or grain, is left out, because a LUT doesn't know where a point is.

## 14 Tests

`tools/tests/run.sh` checks without a phone:

- each curve there and back, and fixed points from the makers' papers;
- the node connections: old grades, adding, cutting, deleting, and 75 000 random steps after which every tree must still be in order;
- the app's own shaders in headless Chrome, whose WebGL 2 understands the same language: they must compile, and a node with nothing set must not change a single level.

`tools/check_compat.py` looks for calls that older Android versions don't have. GitHub runs all of it with every change.

## 15 Tools used

[Kotlin](https://kotlinlang.org) · Android SDK (aapt2, d8, R8, apksigner) without Gradle in `build.sh` · Android emulator · [ffmpeg](https://ffmpeg.org) for test videos · [colour-science](https://www.colour-science.org) and [rawpy](https://github.com/letmaik/rawpy) for comparison · Chrome with [Playwright](https://playwright.dev) for shaders
