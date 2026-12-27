# Helping with GradeIt

Thank you! You don't need to write code to help.

## Without code

- **Try it on your phone** and tell how it went: which phone, which files (log format, 8 or 10 bits, size), whether the preview is smooth, which exports work. The app was only tested on an emulator so far.
- **Report what doesn't work** with the [form](https://github.com/Daurennnn/GradeIt/issues/new/choose).
- **Tell us which text you didn't understand.** The app should be clear to somebody who has never graded a video.

## With code

1. Fork the repository and clone your copy.
2. Build it: open the folder in Android Studio, or run `./gradlew :app:assembleRelease`, or `./build.sh` without Gradle.
   Use your own app id, so your version installs beside the official one: `APP_ID=org.example.mygrade ./build.sh`.
3. Find the place: [ARCHITECTURE](docs/ARCHITECTURE.md) says which file does what, [HOW_TO](docs/HOW_TO.md) has recipes for common changes (a slider, a tool, a log format, a scope),
   [REFERENCE](docs/REFERENCE.md) lists every function, and [HOW_IT_WAS_MADE](docs/HOW_IT_WAS_MADE.md) explains the ideas.
4. Test: `tools/tests/run.sh` for the colour maths and the shaders, `python3 tools/check_compat.py` after `./build.sh`, and please a real phone if you can.
5. Run `python3 tools/make_reference.py`, then open a pull request. GitHub builds and checks it by itself.

Open points and ideas are in [LIMITATIONS](docs/LIMITATIONS.md).

## What the app wants to be

- **Easy to understand.** Short messages in plain words, but with the terms colourists use. Harder settings have a question mark with an explanation.
- **Reachable with one hand.** Everything that is dragged lies in the lower half.
- **Honest.** If a phone can't do something, the app says so instead of pretending.
- **Independent.** No libraries, no internet permission, no tracking. Please don't add any.
- **Exact.** Preview and export go through the same code. A node with nothing set changes nothing, not by one level; a test checks that.
- Originals are never changed.

## Style

- A comment above a function says what it is for, in one sentence. The code reference is made from these comments.
- Compact code is fine; clever code needs a comment that says why.
- Fields that another thread reads are `@Volatile`.
- One change per commit, with a message that says what changes for the person using the app.

By contributing you agree that your code is published under the [MIT licence](LICENSE). LUTs and other data need a licence that allows sharing, and a line in [CREDITS.md](CREDITS.md).

Be kind. Everybody here does this in their free time.
