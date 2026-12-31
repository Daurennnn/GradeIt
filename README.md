# GradeIt

[![Build and test](https://github.com/Daurennnn/GradeIt/actions/workflows/build.yml/badge.svg)](https://github.com/Daurennnn/GradeIt/actions/workflows/build.yml)
[![Code: MIT](https://img.shields.io/badge/code-MIT-blue.svg)](LICENSE)
[![Android 10+](https://img.shields.io/badge/Android-10%2B-brightgreen.svg)](docs/USER_GUIDE.md#install)

Colour grading for **video, photos and RAW** on Android, with the tools of a professional colour page: nodes, wheels, curves, scopes, qualifiers, tracked masks.
Under 1 MB, no ads, no internet permission.

| | | | |
|---|---|---|---|
| ![Wheels](docs/images/wheels.png) | ![Selection by colour and place](docs/images/selection.png) | ![Node tree](docs/images/tree.png) | ![Ready-made looks](docs/images/looks.png) |

## What it does

- **One way of working for everything**: a log video, a phone photo and a RAW file go through the same nodes, on the same engine
- **Primaries**: lift, gamma, gain and offset as wheels or bars, log wheels, HDR wheels with six ranges, automatic balance, white point
- **Curves**: luma, red, green, blue, and hue, luminance and saturation against each other; colour warper; RGB mixer
- **Selections**: qualifier by colour, masks by place (circle, rectangle, gradient, polygon, curve), tracking through a video, keyframes
- **Node tree** like in DaVinci Resolve: connect and disconnect by dragging, parallel, layer and key mixers, masks from other nodes or from picture files; copy, paste, versions, saved and ready-made looks, matching one clip to another
- **Scopes**: waveform, RGB waveform, RGB and YCbCr parade, vectorscope, histogram, CIE chart; false colour and clipping warning
- **Points**: tap the picture to mark up to four spots and follow them on the scopes, curves and warper, also during playback
- **Reads log**: Apple Log, O-Log, Mi-Log, S-Log3, V-Log, Canon Log, N-Log, F-Log, D-Log, LogC, HLG, HDR10 and more; Samsung Log with Samsung's free LUT
- **Noise reduction, sharpening, grain, halation, glow, vignette, dehaze**, and your own LUTs (`.cube`, `.3dl`, HaldCLUT)
- **Exports** H.264, H.265, 10-bit HDR, AV1, JPEG, PNG, 16-bit TIFF, WebP and `.cube` LUTs, to a folder you choose, many clips at once, in the background
- **Stays quick**: preview at the size of the screen, automatic quality while playing, proxies for large videos

Your files are never changed. A grade is a list of settings; an export makes a new file.

It is new and was tested on an emulator only. Please read the [limitations](docs/LIMITATIONS.md), and [tell how it runs on your phone](CONTRIBUTING.md).

## Install

Download the newest APK from the [`apk`](apk) folder, or build it yourself. Then read the [user guide](docs/USER_GUIDE.md).

## Build

Any of these:

    ./gradlew :app:assembleRelease                     # needs a JDK 17 and the Android SDK
    VERSION_CODE=14 VERSION_NAME=0.9.7 ./build.sh          # without Gradle; also needs kotlinc 2.1.21

or open the folder in Android Studio. `build.sh` finds the tools through `ANDROID_HOME` and `KOTLIN_HOME`.

**Signing.** The official key is not in this repository. Without one, the build uses a throwaway key: that APK runs, but can't be installed over an official one. For your own key set
`SIGNING=/path/to/signing.env`, a file with the lines `KEYSTORE=…`, `KEY_ALIAS=…` and `KEY_PASS=…`. For your own version of the app, set your own `APP_ID` too.

## Documentation

| I want to … | Read |
|---|---|
| use the app | [User guide](docs/USER_GUIDE.md) |
| get an older version | [`apk` folder](apk), [what changed](CHANGELOG.md) |
| understand it, or build it again | [How it was made](docs/HOW_IT_WAS_MADE.md) |
| build a screen | [Design system](docs/DESIGN.md) |
| find a file or function | [Architecture](docs/ARCHITECTURE.md), [code reference](docs/REFERENCE.md) |
| change something | [Contributing](CONTRIBUTING.md), [recipes and releasing](docs/HOW_TO.md) |
| know what is missing, or find something to do | [Limitations](docs/LIMITATIONS.md) |
| compare it with DaVinci Resolve | [What Resolve has and GradeIt doesn't](docs/RESOLVE.md) |
| know about my data | [Privacy](PRIVACY.md), [security](SECURITY.md) |

## What is where

    apk/          ready-made versions to install
    app/          the Android app; the colour work is in app/src/main/assets/shaders
    docs/         everything written about it
    tools/        checks, tests and the script that writes the code reference
    build.sh      builds the app without Gradle

## Licence

[MIT](LICENSE). GradeIt is an independent project. DaVinci Resolve is a trademark of Blackmagic Design, which has nothing to do with it; the names of log formats belong to their makers.
