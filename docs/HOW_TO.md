# Recipes for common changes

**A new slider.** 1. Add a line to `enum class P` (`Params.kt`) with name, smallest, largest and neutral value. The shader gets `P_NAME` by itself. 2. Use it in `node.glsl`; with the neutral value the result must stay exactly the same. 3. Show it with `slide(P.NAME)` in `Tools.kt`. Saving, undo, keyframes, copy and paste work without further code. 4. If the effect depends on the place in the picture, add it to `LOCAL` in `Pipeline.kt`, so it is left out of LUTs.

**A new tool.** Add it to `enum class Tool` with its help text, and a function to `Panels` (`Tools.kt`).

**A new log format.** 1. Curve: if it has the form of a known one, add an entry with other numbers to `enum class Curve` (`Transform.kt`); otherwise add its formula there *and* in `cst.glsl`. 2. Colour space: a `Gamut` with its primaries. 3. A line in `Source`. 4. A check in `tools/tests/ColourTests.kt` with numbers from the maker's paper.

**A new scope.** Add it to `enum class Scope`, count in `ScopeMath.make` (runs on a background thread), draw its lines in `ScopeView.scale`.

**A new window shape.** `enum class Shape`, its distance function in `key.glsl` or a path in `Pipeline.path`, handles in `Overlay`.

**A new export format.** Video: `VCodec`. Photo: `PFormat` and a branch in `Exporter.photo`.

**A new setting.** A property in `Prefs.kt` and a line in `SettingsActivity.build`.

After any change to functions: `python3 tools/make_reference.py`.

# Releasing

1. Write what changed in `CHANGELOG.md`; bring `docs/LIMITATIONS.md` and the user guide up to date.
2. `VERSION_CODE=n VERSION_NAME=0.n ./build.sh` with the official key; it must end with `OK`. Run `tools/tests/run.sh`.
3. Install over the previous version, open a video, a photo and a RAW file, export each.
4. Copy the APK to `apk/GradeIt-0.n.apk`, commit, push. Tags such as `v0.1` can build a GitHub release by themselves, see `.github/workflows/release.yml`.
