# GradeIt and DaVinci Resolve

GradeIt follows the way Resolve's *Colour* page works, so knowledge carries over in both directions. It is not a copy, shares no code and can't open Resolve projects. A `.cube` LUT carries a grade from one to the other.

| Resolve | GradeIt |
|---|---|
| Primaries: wheels, bars, log wheels | ✔ Wheels, Log |
| Temperature, tint, contrast, pivot, midtone detail, colour boost, shadows, highlights, saturation, hue, lum mix | ✔ in Wheels |
| HDR palette | ✔ six fixed ranges; zones can't be added or moved |
| Curves: custom and six "vs" curves, soft clip | ✔ |
| Colour warper: hue–saturation, chroma–luma | ✔ hue–saturation only |
| RGB mixer, monochrome, preserve luminance | ✔ |
| Qualifier: HSL, RGB, LUM, 3D | ✔ HSL |
| Power windows (here: Masks): circle, linear, polygon, curve, gradient | ✔ |
| Tracker: windows, stabiliser, FX | ✔ windows |
| Magic Mask, depth map, face refinement, relight, SuperScale | ✘ need Resolve's neural engine |
| Nodes: serial, parallel, layer, outside, splitter/combiner, compound, free graph | ✔ a free tree with serial, parallel, layer and outside nodes, separate parallel, layer and key mixers, key inputs, matte pictures, lines by drag and drop. ✘ compound nodes, matte videos, splitting into red, green and blue |
| Blur, sharpen, mist | ✔ |
| Noise reduction: spatial, temporal | ✔ spatial; ✘ temporal |
| Resolve FX (about 100) | ✔ grain, halation, glow, vignette, dehaze, fringing |
| Keyframes | ✔ even changes for sliders and wheels; ✘ easing, for curves and windows |
| Stills, versions, groups, shared nodes | ✔ looks and versions; ✘ groups |
| Automatic balance, white point, shot match | ✔ |
| Colour space transform, colour management | ✔ per clip |
| LUTs, LUT export | ✔ |
| Camera RAW palette | ✔ exposure and white balance through the nodes; DNG only |
| Scopes: parade, waveform, vectorscope, histogram, CIE | ✔ |
| Edit, Fusion, Fairlight | ✘ GradeIt grades clips, it doesn't cut them together |
