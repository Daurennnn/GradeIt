# Architecture

Kotlin, OpenGL ES 3 and Android's own classes; no libraries. Shaders do the colour work, Kotlin does everything around it.

    clip (video frame, photo, RAW)
       │  Media, RawPhoto                              files → texture
       ▼
    input.glsl     crop and turning, exposure, log → normal when "Transform first"
       ▼
    node.glsl  ×n  one pass per node; before it, only if needed: nr.glsl (noise), key.glsl (selection), blur.glsl, mix.glsl (mixers and keys), matte.glsl (mask from a file)
       ▼
    final.glsl     log → normal when "Transform last", gamut, tone curve, view aids, dither
       ▼
    screen (Stage) · encoder (Exporter) · file (strips) · LUT (bake)

All of this is in one class, [`Pipeline`](../app/src/main/java/com/gradeit/engine/Pipeline.kt). Preview and exports call the same functions, so they can't differ.

## Folders

`app/src/main/java/com/gradeit/`

| Folder | Files | Task |
|---|---|---|
| `screen` | `EditorActivity`, `Tools`, `ExportSheet` | the editor: layout, undo, menus; the panel of each tool; the export window |
| `pages` | `LibraryActivity`, `Crash` | the clip list; error reports |
| `settings` | `Prefs`, `SettingsActivity` | what is remembered |
| `ui` | `Ui` (design system, see [DESIGN.md](DESIGN.md)), `Kit`, `Controls`, `TreeView`, `TimeLine`, `ScopeView`, `Overlay` | theme, menus, dialogs; sliders, wheels, curves, warper; the node tree; the time line; scopes; everything drawn over the picture |
| `engine` | `Params`, `Grade`, `Graph`, `Pipeline`, `Stage`, `Gl`, `Egl`, `ScopeData`, `Auto`, `Looks`, `Tracking`, `Par` | the numbers of a node; a grade as data; the connections between nodes; the graphics passes; the live preview; helpers for OpenGL; scopes; automatic balance and matching; ready-made looks; tracking |
| `colour` | `Transform`, `Luts` | log curves, colour spaces, tone curve; reading and writing LUTs |
| `media` | `Clip`, `Media`, `Mattes`, `Exporter`, `ExportService`, `Thumbs` | clips and the library; facts about files; pictures used as masks; writing files, sound and proxies; the queue in the background; small pictures |
| `files` | `RawPhoto`, `Ljpg`, `Tiff`, `Output` | reading DNG; its compression; writing 16-bit TIFF; where files go |

`app/src/main/assets/shaders/`: the shaders. `cst.glsl` holds the colour space formulas and is put in front of `input` and `final`.

## Data

A `Clip` has an `Input` (what it was recorded as), a `Geo` (crop) and one or more versions of a `Grade`. A grade is a list of `Node`s. A node holds one array with all its numbers (`P`), its curves, warper points, windows, LUT name and keyframes. Everything can become JSON and back; unknown names are skipped, so older and newer versions can read each other's files. `Library` writes `clips.json` first under another name and keeps the last good copy.

## Threads

| Thread | Does |
|---|---|
| main | the screen; only copies settings to the graphics thread |
| `gradeit-gl` | owns the OpenGL context of the preview; at most one drawing waits |
| `gradeit-scopes` | counts the pixels |
| `gradeit-export` | decoder → shader → encoder, with its own context |
| `gradeit-track`, `gradeit-thumbs` | tracking, small pictures |

## Rules

- A picture inside the pipeline is a `Tex` from `Pool`: 16-bit floats, given back after use. Whoever gets one gives it back.
- Row 0 is the top of the picture, everywhere. Only `final.glsl` turns it over for screens and encoders (`uFlip`).
- Sizes in shaders are shares of the picture, never pixels, so preview and export look the same.
