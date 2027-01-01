# Limitations, and what to work on next

An honest list. If you want to help, start here. **State: version 0.9.8.**

Difficulty: 🟢 a good first task · 🟡 needs some time · 🔴 hard · ⛔ can't be solved by an app

## Not tested

The app was only run on an Android 10 emulator without a real graphics chip, hardware encoder or 10-bit decoder. **Never tried on a phone:** 10-bit log and HDR playback, H.265 10-bit and AV1 export, 4K and 8K speed, HDR metadata, folders of cloud apps, RAW files of many phone models. Reports from real phones are the most useful help.

## Colour

| Limitation | Where | Difficulty |
|---|---|---|
| Samsung Log needs Samsung's own LUT; exposure and tone curve before it can't be exact | `Source.SAMSUNG_LOG`; Samsung publishes no formula with free terms | 🟢 as soon as there is one |
| vivo Log and Huawei's formats are missing | makers don't publish the numbers | 🟢 as soon as there are any |
| Log isn't recognised by itself; the app only gives a hint | few files carry a mark | 🟡 read Apple's and Samsung's metadata |
| The primaries of Apple Wide Gamut (Apple Log 2) weren't checked against Apple's paper | `Gamut.APPLE_WIDE` | 🟢 |
| 10-bit video goes through Android's own conversion to RGB, which rounds to 8 or 10 bits depending on the phone | `Stage`, `Exporter`: `SurfaceTexture` | 🔴 decode to `ImageReader` with P010 |

## Tools

| Limitation | Where | Difficulty |
|---|---|---|
| No groups of nodes (compound nodes) | `Graph` | 🟡 |
| The small pictures in the time line show the film without the grade, and only some of its frames | `TimeLine.fetch` | 🟢 |
| Mattes are still pictures only, no videos, and are stretched to the cropped picture | `Mattes`, `Pipeline.matte` | 🟡 |
| Noise reduction looks at one frame only | `nr.glsl` | 🔴 temporal, with motion |
| No keyframes for curves, masks, effects switches | `Node.keys` | 🟡 |
| Tracking follows texture, not objects; no recognition of people or sky | `Tracking` | 🔴 |
| No stabiliser, no lens correction | – | 🟡 the tracker already measures the motion |

## Files

| Limitation | Where | Difficulty |
|---|---|---|
| RAW: DNG only. CR3, NEF, ARW and others show Android's built-in preview | `RawPhoto`, `Media.photo` | 🔴 |
| DNG packed with JPEG XL or lossy JPEG (newest iPhones, some Adobe files) | `RawPhoto.samples` | 🔴 |
| RAW is developed with a simple recipe: no lens correction, no highlight repair | `RawPhoto.light` | 🟡 |
| Exported videos hold no HDR10+ or Dolby Vision data | `Exporter` | ⛔ licensed |
| ProRes and APV can be read only if the phone has a decoder, and not written | Android | ⛔ mostly |
| Clips can't be joined or cut into parts | by design | 🔴 |

## Preview

| Limitation | Where | Difficulty |
|---|---|---|
| HDR is shown as a normal picture | `Egl`: needs a 10-bit surface with an HDR dataspace | 🟡 |
| RAW photos are shown with half their pixels, others with at most 4096, so sharpening and noise can't be judged at 100 % on larger ones | `Stage.STILL`, `RawPhoto.light` | 🟡 load the visible part in full size |
- Points on the picture stay at their place in the frame; they do not follow a moving object.
- The DaVinci Resolve export is not a `.drp` project file (its format is not published). It has not been tried in Resolve itself: the script was only run against a stand-in. Nodes, masks, effects, animation and framing do not come across as such.
