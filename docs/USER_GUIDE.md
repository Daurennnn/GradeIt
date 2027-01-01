# User guide

[Install](#install) · [First steps](#first-steps) · [The screen](#the-screen) · [Input](#input) · [Tools](#tools) · [Nodes](#nodes) · [Scopes](#scopes) · [Video](#video) · [Many clips](#many-clips) · [Export](#export) · [Settings](#settings) · [Recipes](#recipes) · [When something is wrong](#when-something-is-wrong)

## Install

1. On the phone, open the [`apk`](../apk) folder, tap the newest file, then **Download raw file** (the arrow pointing down).
2. Open it. Android asks once whether the browser may install apps.

Needs Android 10 or later. The app has no internet permission. Updates install over the old version and keep your grades.

## First steps

1. **+ Add** and choose videos, photos or DNG files. Or use *Share* or *Open with* in your gallery and choose **Grade it**.
2. Open **Input** if the clip was recorded in log or HDR, and say in which format. The flat picture turns normal.
3. **Wheels → Auto**, or set black with *Lift*, white with *Gain* and the middle with *Gamma*, looking at the waveform.
4. Add a node with **+** for the look, and more for details such as the sky or a face.
5. **Export**.

Hold the picture to see it before the grade. Everything can be undone. Your files stay as they are.

> Adding with **+** keeps a link to the file: don't move or delete it. Files that arrive through *Share* are copied into the app, because Android gives no lasting access to them.

## The screen

From top to bottom:

- **Bar**: back, undo, redo, **◧** compare and view, **⋮** more, Export.
- **Picture**: pinch to magnify (the picture grows into the black borders, or shrinks to fit above raised controls), drag to move, double tap to fit. Hold: before the grade. Tap: place a point (see *Points*).
- **Time line** (videos): the white line in the middle is the moment you see, the film moves under it.
  - Drag or throw the film, or tap a place to go there.
  - Pinch to change the scale, from the whole clip to single frames; double tap for near and far. Up close it clicks for every frame and stops on whole ones.
  - Drag the two edges to set the in and out point. Diamonds are keyframes, the thin line below shows which part of the clip you see.
  - Tap the time for single frames, in and out points, repeating and keyframes.
- **Scopes**: tap one to change, enlarge or remove it; **+** adds one, up to four; **Hide** puts them all away at once, and **Show scopes** brings the same set back.
- **Nodes** (only with tools for a node): tap to select, hold for more, **+** to add.
- **Handle** above the controls (phone upright): drag it up for more room, down for less; the scopes and timeline move with it, the picture keeps its size (pinch it smaller to see all of it). Double tap: back.
- **Tools** of the open group. Tap ? for an explanation.
- **Groups** at the bottom: on the left what changes **only the open node**: *Colour* (Wheels, Curves, Log, HDR, Warper, Mixer), *Select* (Masks, Tracking, Qualifier), *Effects* (LUT, Blur, Film & lens). On the right what belongs to **the whole clip**: *Nodes* (the tree), *Looks* (versions and looks), *Clip* (Input, Crop). Each group remembers its last tool.

Held sideways, the picture is on the left and the controls on the right.

**Sliders**: drag; double tap = back to the start; hold = type a number; move your finger far above or below the line while dragging = ten times finer.
**Wheels**: the ball tints, the dial below makes darker or brighter. Both move slowly and relative to your finger, so you don't have to hit the ball.

**⋮ → Open in full screen** shows only the graded picture, with play and the time line for videos. The controls fade after 3 seconds (a paused video keeps them); a tap shows or hides them; ✕ or Back returns.

**◧ Compare and view**: before | after with a movable line, before above after, another clip beside this one, false colour, clipping warning, scopes on or off.

| False colour | Brightness of the finished picture |
|---|---|
| purple | crushed black, below 2 % |
| blue | very dark, up to 10 % |
| green | middle grey, 38 to 46 % |
| pink | light skin, 52 to 60 % |
| yellow | bright, from 85 % |
| orange | almost white, from 95 % |
| red | clipped |
| grey | everything in between |

## Input

What the clip was recorded as, and what the result is made for. HDR videos (HLG, HDR10), Display P3 photos and RAW files are recognised. **Log usually isn't**: the file doesn't say so, you have to. (A file name with *applelog*, *slog3*, *vlog*, *olog* or *milog* in it is enough, and the app gives a hint when a clip looks like log.)

| Recorded as | Phones and cameras |
|---|---|
| Apple Log, Apple Log 2 | iPhone 15 Pro and later |
| Samsung Log | Galaxy S25, S26 and others. Needs Samsung's LUT, see below |
| O-Log, O-Log2 | OPPO, OnePlus |
| Mi-Log | Xiaomi |
| HLG, HDR10 | most phones, when "HDR" video is on |
| S-Log3, V-Log, Canon Log 2 and 3, N-Log, F-Log, F-Log2, D-Log, LogC3, LogC4, Log3G10, Blackmagic Film Gen 5, DaVinci Intermediate | cameras, drones |

**Samsung Log.** Samsung publishes no formula that this app may use, but gives away the right LUT: in **Clip → Input**, *Get it from Samsung* opens [their page](https://developer.samsung.com/mobile/samsung-log-video.html). Download *Samsung Log to Rec709 3DLUT* and add the file there, `.cube` or the `.zip` as it is. The app then uses it for every clip marked as Samsung Log.

**Transform last or first?**
- *Last* (the usual way): you grade the log picture, and it becomes normal after the last node. Highlights that look white can still be brought back.
- *First*: you grade a normal picture. Choose it for creative LUTs that expect a normal picture.

**Tone curve** fits the large range of log and RAW into a normal screen, with soft highlights. Off: exact brightness, but bright parts clip early.

**Made for**: Rec.709 for videos, sRGB for photos, Display P3 for phone screens with strong colours, HLG or PQ for HDR videos. The preview can't show HDR; judge it with the scopes and on an HDR screen.

**Exposure** changes the light itself, in stops, like in the camera.

## Tools

| Tool | What it does |
|---|---|
| **Wheels** | Lift, gamma, gain, offset, as wheels or bars. Exposure, contrast and pivot, temperature, tint, saturation, colour boost (strengthens only weak colours), shadows, highlights, midtone detail, hue, keep brightness. *Auto* sets black, white and a neutral middle, *White point* makes a grey or white thing neutral |
| **Log** | Shadow, midtone and highlight wheels that touch only their own range; the borders can be moved |
| **HDR** | Six ranges from black to specular, in stops from middle grey, each with exposure, colour and saturation |
| **Curves** | Luma, red, green, blue; hue vs hue, saturation and luminance; luminance vs saturation; saturation vs saturation and luminance. *Mark a colour* puts points around a colour you tap. Soft clip |
| **Warper** | A net over all colours, turned like the vectorscope. **Move**: pull a handle and the colours around it follow (double tap: back); *Rotate around the centre* turns the chosen handles, or all of them when you drag empty space. **Select**: tap handles or drag a box, then move them together. **Push**: a soft brush, full strength in the middle, fading to its edge. A handle can turn its hue by 162° at most. The white dots are the colours of your picture |
| **Mixer** | Builds each output colour from the three input colours; black and white with a chosen mix |
| **Qualifier** | Selects by hue, saturation and luminance. Pick, add, take away; clean black and white, blur; ready-made skin and sky |
| **Masks** | A part of the picture by place (Power Windows in Resolve). Up to eight per node: circle, rectangle, gradient, polygon, curve. Softness, opacity, invert, subtract |
| **Tracking** | Lets a mask follow something through a video |
| **Blur** | Blur, sharpen, mist; luma and chroma noise reduction |
| **Film & lens** | Film grain, halation, glow, vignette, colour fringing, dehaze |
| **LUT** | Your own `.cube`, `.3dl` and HaldCLUT files, also from a `.zip`, shown on your clip, with strength. Hold one to delete it |
| **Nodes** | The tree of all nodes and their connections, strength, name, reset |
| **Input** | See above |
| **Crop** | Shape, turning, mirroring, straightening |
| **Looks** | Versions of the clip, saved looks, and eight ready-made looks. A look is added as ordinary nodes, so you can see how it is made and change it |

**Qualifier and masks** select where the node works. If both are used, only what both select is changed. *Show selection* turns the rest grey, a second tap shows it in black and white.

## Nodes

<img src="images/tree.png" width="270" alt="Node tree">

A node is one step of the work, like a layer with a task. The row above the tools shows them in the order they are calculated. Parallel nodes and layers are a **stack** there: tap it to spread it out, **›‹** to stack it again, hold it for a list. **Nodes** in the bar at the bottom opens the tree: the picture runs from the clip on the left to the output on the right.

| Add as | Use it for |
|---|---|
| **Serial** | most things: works on the result of the node before |
| **Parallel** | two corrections that shouldn't influence each other: both changes are added in a *parallel mixer* |
| **Layer** | effects with a blend mode, e.g. a copy in *Soft light*; they meet in a *layer mixer* |
| **Outside** | everything the node before has *not* selected |
| **Matte** | a black and white picture from a file as a mask: the open node works where it is white |
| **Key mixer** | putting several selections together: any of them, only where all are, or the first without the others |

**The points of a node.** Green is the picture, blue is a selection (a *key*). Triangles on the left take in, squares on the right give out.

**Connect**

- *New line*: drag from a square to a triangle of the same colour, or the other way round. Points that fit get bigger.
- *Disconnect*: drag the line away and let it go on an empty place.
- *Lead it elsewhere*: drag the line, or its triangle, to another triangle.
- *Mix*: drop a new green line onto another line, or on the free triangle of a mixer.
- *Mask a node*: drag from a blue square to its blue triangle. It then works only where the other node has selected something. Tap the blue line for the opposite.
- *Put a node in between*: drop it onto a line, or tap the line.
- Tap a mixer or matte for its menu: blend mode, order, black or white selected.

**Grab** only moves nodes, so no line is changed by accident. Tap to pick several and move them together.
**Select** draws a frame around nodes. Then move them together, turn them off, or delete them.

The open node has a red outline, picked nodes a white one. Dark nodes aren't connected to the output and do nothing. Pinch to zoom, drag an empty place to move, *Tidy up* arranges everything again, *Larger* gives more room.

Hold a node to switch it off, copy, paste (also into other clips), duplicate, move or delete it.

A good order: 1 correction · 2 look · 3 and more: sky, skin, masks · last: grain, vignette.

## Points

Tap the picture to place a point on something you care about, for example skin, sky or a white wall. Up to four, each with its own number and colour. **Hold a point to remove it.** A tap counts after a short moment, so a double tap still magnifies.

The same number shows where that spot lies in every graph, and follows while you change settings and while a video plays:

- **Scopes**: a ring at its level. Waveform and parade place it where it is from left to right; the histogram draws a line for red, green and blue.
- **Curves**: an upright line and a ring on the curve, at the place that changes this colour (its brightness, channel, hue or saturation).
- **Warper**: a ring at its hue and saturation.

Curves and warper show the colour as it *enters* the open node, the scopes show the finished picture. A point stays at its place in the frame: it does not follow a moving thing. Points are kept with the clip and are removed when you crop or turn it.

## Scopes

The eye gets used to a wrong picture within seconds. Scopes don't.

- **Waveform**: brightness from left to right as in the picture. Black should come near 0, white near 100, without a flat line at either end.
- **Waveform RGB**: the three colours on top of each other; white where they agree.
- **Parade RGB**: the three side by side. A grey thing has the same height in all three. This is the best scope for white balance.
- **Parade Y CB CR**: brightness and the two colour differences.
- **Vectorscope**: only colour. Direction = hue, distance = strength. The boxes mark pure colours at 75 %; skin of every tone lies near the diagonal line.
- **Histogram**: how much of the picture has each brightness.
- **CIE chromaticity**: which real colours there are, with the triangles of Rec.709 and Rec.2020.

**Clipping.** The two triangles in the *histogram* fill with colour when at least one spot in a thousand has no detail left: blue on the left for black, red on the right for white. Tap one to see these places striped in the picture, tap again to end it.

## Video

**Keyframes.** The diamond at the end of a slider sets one. Move to another moment and change the value: the app changes it evenly in between. Wheels follow the same rule once one of their values has a keyframe. A yellow mark in the time line shows each keyframe.

**Tracking.** In *Masks*, put a mask around something with visible structure, open *Tracking*, tap **Track forward**, and **Track back** for the part before. It follows position, size and turning. If the thing leaves the picture or is covered, the track ends there; go to where it is visible again and track on from there, or backwards.

**Proxies.** 4K and 8K are hard work while scrubbing. **⋮ → Make a proxy** creates a small stand-in, only for looking; exports always use the original. In the settings the app can do it by itself for large videos.

**Preview quality** (⋮) is automatic: only when a video plays too slowly, it is calculated smaller.

## Many clips

<img src="images/library.png" width="270" alt="List of clips">

Hold a clip in the list to select several: export them together, make proxies, or give all of them the same grade (first **⋮ → Copy the whole grade** in the clip that has it).
**⋮ → Match another clip** brings colours and brightness near those of another clip.

## Export

<img src="images/export.png" width="270" alt="Export window">

| | |
|---|---|
| **Video** | H.264 plays everywhere. H.265 is smaller. H.265 10-bit keeps skies smooth and is needed for HDR. AV1 is the smallest, if your phone can write it |
| **Photo** | JPEG, PNG, TIFF with 16 bits for further editing, WebP |
| **LUT** | the whole grade as a `.cube` file for other programs, without masks, blur and effects, which can't be part of a LUT |
| **Size, frames per second, quality** | original or smaller; quality as a level or in Mbit/s |
| **Folder** | the gallery folders *Movies* and *Pictures*, or any folder you choose, also on a memory card or in a cloud app |

Exports go on when you leave the app; the notification shows the progress. Sound is copied unchanged where possible. One frame of a video: **⋮ → Save this frame as a photo**.

### DaVinci Resolve

**Export → What → DaVinci Resolve** writes one `.zip` into *Documents / GradeIt* (or your chosen folder). Pick several clips in the library to get them all on one timeline. Copy it to a computer and unzip it.

| In the package | |
|---|---|
| `media` | your original files |
| `luts` | the grade of each clip as a 33-point LUT |
| `timeline.fcpxml` | the clips in order, with their In and Out points |
| `build_project.lua` | makes the project: in Resolve open **Workspace → Console**, press **Lua**, drag the file in |
| `README.txt` | the same steps, and how to do it by hand if the script does not run |

The nodes arrive merged into the LUT. Masks, blur, sharpening, noise reduction, grain, glow, halation, animation, crop and rotation do not come across.

## Settings

Preview quality, use of proxies, their size and automatic making, deleting them · output folder, keeping photo details · theme colour, corners, vibration · help for every tool · error log · what your phone can encode.

## Recipes

**Log video, natural.** Input → your format. Wheels → Auto. Contrast 110, saturation 105. Check skin on the vectorscope.

**Teal and orange.** New node → Log: shadows a little towards blue-green, highlights towards orange. Then a node with Qualifier → *Skin* → Invert, so the skin stays out.

**Deeper sky.** New node → Qualifier → *Sky* or pick it, show the selection, clean black until the ground is black, blur 10. Then Wheels: gain down, saturation up.

**Attention to a face.** New node → Masks → circle, very soft → Tracking. Gain a little up. Add an *Outside* node: gain a little down.

**Black and white.** Mixer → Black and white. More red: bright skin, dark sky.

**Film.** Last node → Film & lens: grain 25, halation 20, vignette −15. Before it, a node with your film LUT at 60 %.

## When something is wrong

| | |
|---|---|
| The video is grey and flat | it was recorded in log: Input → Recorded as |
| "This phone can't play this video" | often 10-bit or 4:2:2 material. Try an export from the camera's own app |
| Preview stutters | ⋮ → Make a proxy, or Preview quality → Half. Noise reduction and blur cost most |
| "File not found" | the original was moved or deleted; add it again |
| The export failed | tap *failed* for the reason. Try H.264 or a smaller size |
| Stripes in the sky | H.265 10-bit; for 8-bit files a little film grain hides them |
| Anything else | Settings → Error log → share it in an [issue](https://github.com/Daurennnn/GradeIt/issues/new/choose) |
