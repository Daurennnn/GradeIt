# Code reference

Every class and function, with the explanation from the code and a link to it. Made by `python3 tools/make_reference.py`: don't edit
this file, improve the comment in the code instead. For the ideas behind it, read [HOW_IT_WAS_MADE.md](HOW_IT_WAS_MADE.md).

- **Screens (screen/, pages/, settings/)**: [EditorActivity](#editoractivitykt) · [Tools](#toolskt) · [ExportSheet](#exportsheetkt) · [LibraryActivity](#libraryactivitykt) · [SettingsActivity](#settingsactivitykt) · [Prefs](#prefskt) · [Crash](#crashkt)
- **Building blocks of the screens (ui/)**: [Ui](#uikt) · [Kit](#kitkt) · [Controls](#controlskt) · [TreeView](#treeviewkt) · [TimeLine](#timelinekt) · [ScopeView](#scopeviewkt) · [Overlay](#overlaykt)
- **Grading engine (engine/)**: [Params](#paramskt) · [Grade](#gradekt) · [Graph](#graphkt) · [Pipeline](#pipelinekt) · [Stage](#stagekt) · [Gl](#glkt) · [Egl](#eglkt) · [ScopeData](#scopedatakt) · [Auto](#autokt) · [Looks](#lookskt) · [Tracking](#trackingkt) · [Par](#parkt)
- **Colour (colour/)**: [Transform](#transformkt) · [Luts](#lutskt)
- **Clips and exports (media/)**: [Clip](#clipkt) · [Media](#mediakt) · [Mattes](#matteskt) · [Exporter](#exporterkt) · [ExportService](#exportservicekt) · [Thumbs](#thumbskt)
- **Files (files/)**: [RawPhoto](#rawphotokt) · [Ljpg](#ljpgkt) · [Tiff](#tiffkt) · [Output](#outputkt)
- **More**: [Mark](#markkt) · [Resolve](#resolvekt)

# Screens (screen/, pages/, settings/)

## EditorActivity.kt

- [`class EditorActivity : Activity(), Stage.Listener, Desk`](../app/src/main/java/com/gradeit/screen/EditorActivity.kt#L24): The grading desk. From top to bottom: bar, picture, time line (videos), scopes, nodes, tools, controls. Held sideways, the picture is on the left and the controls on the right. This class holds the clip and the undo steps; pictures come from [Stage], controls from [Panels].
  - [`onResume()`](../app/src/main/java/com/gradeit/screen/EditorActivity.kt#L45): Back from the settings: a new app style shows at once.
  - [`txt(t: String, s: Float, f: ((View) -> Unit)? = null)`](../app/src/main/java/com/gradeit/screen/EditorActivity.kt#L53): A text button or label of the editor.
  - [`sign(t: String, s: Float, what: String, f: (View) -> Unit)`](../app/src/main/java/com/gradeit/screen/EditorActivity.kt#L55): Signs of the bar at the top: five of them have to leave room for the name.
  - [`build()`](../app/src/main/java/com/gradeit/screen/EditorActivity.kt#L59): Builds the screen for the way the phone is held.
  - [`setFull(on: Boolean)`](../app/src/main/java/com/gradeit/screen/EditorActivity.kt#L91): Only the picture, on the whole screen: everything else and the system bars are hidden. A tap shows or hides the two buttons, Back returns.
  - [`systemBars(show: Boolean)`](../app/src/main/java/com/gradeit/screen/EditorActivity.kt#L110): Shows or hides the status and navigation bars; a swipe from the edge brings hidden ones back for a moment.
  - [`timeLine()`](../app/src/main/java/com/gradeit/screen/EditorActivity.kt#L115): A time line of this clip that moves the video and sets the In and Out points.
  - [`showControls(playing: Boolean = stage.playing)`](../app/src/main/java/com/gradeit/screen/EditorActivity.kt#L121): Shows the full screen controls. Like in video players they fade away after a few seconds, but stay while a video is paused.
  - [`fullStrip(bar: FrameLayout)`](../app/src/main/java/com/gradeit/screen/EditorActivity.kt#L123): Play, time line and time along the lower edge.
  - [`playPause()`](../app/src/main/java/com/gradeit/screen/EditorActivity.kt#L132): Starts or stops the video; at the end it starts again from the In point.
  - [`grip(sheet: View, home: Int): View`](../app/src/main/java/com/gradeit/screen/EditorActivity.kt#L136): The handle on the top edge of the sheet: drag it to make the controls taller or lower (the picture stays as it is), double tap to set it back.
  - [`tell()`](../app/src/main/java/com/gradeit/screen/EditorActivity.kt#L153): Shows loading only when it takes longer than a blink; errors at once, with the way back.
  - [`kinds()`](../app/src/main/java/com/gradeit/screen/EditorActivity.kt#L155): The scopes that are shown, from the settings.
  - [`fit()`](../app/src/main/java/com/gradeit/screen/EditorActivity.kt#L157): Gives the picture the largest area with the right shape.
  - [`cropFull(): Pair<Int, Int>`](../app/src/main/java/com/gradeit/screen/EditorActivity.kt#L159): While cropping, the whole turned picture is shown.
  - [`wire()`](../app/src/main/java/com/gradeit/screen/EditorActivity.kt#L162): Connects gestures on the picture with what they do.
  - [`look(): Look2`](../app/src/main/java/com/gradeit/screen/EditorActivity.kt#L167): How the picture is shown now: view, comparison, magnified part.
  - [`over0()`](../app/src/main/java/com/gradeit/screen/EditorActivity.kt#L169): The overlay, or null while the screen is being built.
  - [`shownGeo(): Geo`](../app/src/main/java/com/gradeit/screen/EditorActivity.kt#L171): While cropping, the whole picture is shown; otherwise the cropped one.
  - [`sign()`](../app/src/main/java/com/gradeit/screen/EditorActivity.kt#L177): Says what is special about the picture that is shown, so nobody wonders about odd colours; a tap goes back to normal.
  - [`plain()`](../app/src/main/java/com/gradeit/screen/EditorActivity.kt#L179): Back to the normal view, one thing at a time.
  - [`push()`](../app/src/main/java/com/gradeit/screen/EditorActivity.kt#L181): Hands the present settings to the preview.
  - [`addMark(x: Float, y: Float)`](../app/src/main/java/com/gradeit/screen/EditorActivity.kt#L190): A new point on the picture.
  - [`marked()`](../app/src/main/java/com/gradeit/screen/EditorActivity.kt#L196): The points changed: show and keep them.
  - [`showMarks()`](../app/src/main/java/com/gradeit/screen/EditorActivity.kt#L198): Gives the picture and the graphs the chosen points with their present colours.
  - [`rows(): List<HorizontalScrollView>`](../app/src/main/java/com/gradeit/screen/EditorActivity.kt#L208): Rows of buttons in the panel that can be scrolled sideways.
  - [`endPick()`](../app/src/main/java/com/gradeit/screen/EditorActivity.kt#L211): Ends picking a colour.
  - [`progress(t: String, stop: () -> Unit): Pair<android.app.Dialog, (Float) -> Unit>`](../app/src/main/java/com/gradeit/screen/EditorActivity.kt#L223): Small window with progress and a stop button.
  - [`track()`](../app/src/main/java/com/gradeit/screen/EditorActivity.kt#L226): The window's outline follows its track.
  - [`fillNodes()`](../app/src/main/java/com/gradeit/screen/EditorActivity.kt#L231): Draws the row of nodes.
  - [`sign(t: String)`](../app/src/main/java/com/gradeit/screen/EditorActivity.kt#L242): Small sign between two nodes of the row.
  - [`choose(g: Grade, n: Node)`](../app/src/main/java/com/gradeit/screen/EditorActivity.kt#L244): Opens a node by the row.
  - [`card(on: Boolean, col: Int = Theme.surface2)`](../app/src/main/java/com/gradeit/screen/EditorActivity.kt#L246): Background of a node in the row. Nodes always look the same, whatever the app style.
  - [`chip(g: Grade, n: Node, open: Node)`](../app/src/main/java/com/gradeit/screen/EditorActivity.kt#L248): One node of the row.
  - [`stack(g: Grade, m: Node, l: List<Node>, open: Node): View`](../app/src/main/java/com/gradeit/screen/EditorActivity.kt#L250): Nodes side by side as a stack of cards: the open one on top, or how many there are. A tap spreads them out, holding shows them as a list.
  - [`opened(g: Grade, m: Node, b: List<List<Node>>, open: Node)`](../app/src/main/java/com/gradeit/screen/EditorActivity.kt#L255): The same nodes spread out in a frame, branch by branch, with a button to stack them again.
  - [`addNode(j: Join)`](../app/src/main/java/com/gradeit/screen/EditorActivity.kt#L259): Adds a node after the open one.
  - [`putMatte(u: android.net.Uri)`](../app/src/main/java/com/gradeit/screen/EditorActivity.kt#L263): Puts a picture in as a matte and connects it with the open node.
  - [`nodeMenu(v: View, i: Int)`](../app/src/main/java/com/gradeit/screen/EditorActivity.kt#L267): Menu of a node: on and off, copy, move, delete.
  - [`tab(name: String, on: Boolean, f: () -> Unit)`](../app/src/main/java/com/gradeit/screen/EditorActivity.kt#L277): One word in the bar of tools; the open one is underlined.
  - [`fillTabs()`](../app/src/main/java/com/gradeit/screen/EditorActivity.kt#L279): Draws the bar of groups at the bottom and, above the controls, the tools of the open group.
  - [`state()`](../app/src/main/java/com/gradeit/screen/EditorActivity.kt#L296): Everything undo can bring back, as text.
  - [`remember()`](../app/src/main/java/com/gradeit/screen/EditorActivity.kt#L298): Adds an undo step if something has changed.
  - [`marks()`](../app/src/main/java/com/gradeit/screen/EditorActivity.kt#L300): Greys undo and redo when there is nothing to do.
  - [`undo()`](../app/src/main/java/com/gradeit/screen/EditorActivity.kt#L302): One step back.
  - [`redo()`](../app/src/main/java/com/gradeit/screen/EditorActivity.kt#L304): One step forward again.
  - [`apply()`](../app/src/main/java/com/gradeit/screen/EditorActivity.kt#L306): Puts the state of the present undo step back.
  - [`compareMenu(v: View)`](../app/src/main/java/com/gradeit/screen/EditorActivity.kt#L311): Menu for comparing and for the view aids.
  - [`refMenu(v: View)`](../app/src/main/java/com/gradeit/screen/EditorActivity.kt#L315): Chooses the clip to compare with.
  - [`showScopes(on: Boolean)`](../app/src/main/java/com/gradeit/screen/EditorActivity.kt#L319): Shows the scopes, or in their place a line that brings them back.
  - [`setScopes(l: List<Scope>)`](../app/src/main/java/com/gradeit/screen/EditorActivity.kt#L321): Another set of scopes, remembered.
  - [`addScope(v: View)`](../app/src/main/java/com/gradeit/screen/EditorActivity.kt#L323): Chooses a scope to add.
  - [`scopeMenu(v: View, i: Int)`](../app/src/main/java/com/gradeit/screen/EditorActivity.kt#L325): Menu of a scope.
  - [`more(v: View)`](../app/src/main/java/com/gradeit/screen/EditorActivity.kt#L328): The menu behind the three dots.
  - [`matchMenu(v: View)`](../app/src/main/java/com/gradeit/screen/EditorActivity.kt#L332): List of clips whose colours can be taken over.
  - [`match(b: android.graphics.Bitmap)`](../app/src/main/java/com/gradeit/screen/EditorActivity.kt#L334): Brings the colours of this clip near those of another one, in the node that is open.
  - [`frameMenu(v: View)`](../app/src/main/java/com/gradeit/screen/EditorActivity.kt#L336): Menu of the time: single frames, in and out point, keyframes.
  - [`keys(): List<Long>`](../app/src/main/java/com/gradeit/screen/EditorActivity.kt#L338): Times of all keyframes of the open node.
  - [`refreshKeys()`](../app/src/main/java/com/gradeit/screen/EditorActivity.kt#L340): Shows the keyframes in the time line.
  - [`reopen()`](../app/src/main/java/com/gradeit/screen/EditorActivity.kt#L342): Opens the clip again, with or without its proxy.
  - [`facts()`](../app/src/main/java/com/gradeit/screen/EditorActivity.kt#L349): Size, frame rate and kind of the clip in one line.
  - [`tick()`](../app/src/main/java/com/gradeit/screen/EditorActivity.kt#L353): Shows the present moment.
  - [`refreshSlides()`](../app/src/main/java/com/gradeit/screen/EditorActivity.kt#L355): Sliders with keyframes show the value of the new moment.

## Tools.kt

- [`class Tool(val label: String, val help: String)`](../app/src/main/java/com/gradeit/screen/Tools.kt#L11): Tools of the editor, in the order of the tabs.
- [`class Group(val label: String, val whole: Boolean, val tools: List<Tool>)`](../app/src/main/java/com/gradeit/screen/Tools.kt#L31): The groups at the bottom of the screen, each with its tools. The first ones work on the open node, the others ([whole]) on the whole clip.
- [`interface Desk`](../app/src/main/java/com/gradeit/screen/Tools.kt#L38): What the panels need from the editor.
  - [`sample(node: Int, f: (Sample) -> Unit); fun setView(v: Int); val viewKind: Int; fun nowMs(): Long; fun addLut(); fun track(back: Boolean); fun addNode(j: Join); fun a …`](../app/src/main/java/com/gradeit/screen/Tools.kt#L44): The next tap in the picture picks a colour. */ fun pick(hint: String, live: Boolean = false, f: (FloatArray, Float, Float) -> Unit)
- [`class Panels(private val d: Desk)`](../app/src/main/java/com/gradeit/screen/Tools.kt#L50): Builds the controls below the picture, one function per tool.
  - [`build(t: Tool): View`](../app/src/main/java/com/gradeit/screen/Tools.kt#L55): The panel of a tool, built new each time.
  - [`add(v: View, h: Int = -2, top: Float = 0f)`](../app/src/main/java/com/gradeit/screen/Tools.kt#L60): Puts a view below the others.
  - [`button(t: String, on: Boolean = false, f: (View) -> Unit)`](../app/src/main/java/com/gradeit/screen/Tools.kt#L62): A button; [on] = highlighted.
  - [`row(vararg v: View, even: Boolean = false, top: Float = 0f)`](../app/src/main/java/com/gradeit/screen/Tools.kt#L64): Several views side by side; can be scrolled when they don't fit.
  - [`class Tile(val name: String, val on: Boolean, val grade: Grade)`](../app/src/main/java/com/gradeit/screen/Tools.kt#L66): One small picture of the row: name, chosen or not, and the grade it shows.
  - [`tiles(l: List<Tile>, tap: (Int, View) -> Unit, hold: ((Int) -> Unit)? = null)`](../app/src/main/java/com/gradeit/screen/Tools.kt#L68): A row of small pictures: this clip with different grades.
  - [`note(t: String)`](../app/src/main/java/com/gradeit/screen/Tools.kt#L73): Small explaining text.
  - [`head(t: String)`](../app/src/main/java/com/gradeit/screen/Tools.kt#L75): Small heading.
  - [`slide(p: P, label: String = p.label, scale: Float = 100f, tint: Int? = null, fmt: ((Float) -> String)? = null)`](../app/src/main/java/com/gradeit/screen/Tools.kt#L77): A slider for a control of the node, with a keyframe mark for videos.
  - [`put(n: Node, p: P, v: Float)`](../app/src/main/java/com/gradeit/screen/Tools.kt#L81): Changes a value; on a control with keyframes this sets one at the current moment.
  - [`near(m: java.util.TreeMap<Long, FloatArray>, t: Long)`](../app/src/main/java/com/gradeit/screen/Tools.kt#L83): The keyframe at this moment, if there is one, otherwise the moment itself.
  - [`keyframe(n: Node, p: P)`](../app/src/main/java/com/gradeit/screen/Tools.kt#L85): Sets or removes a keyframe.
  - [`type(label: String, p: P, scale: Float)`](../app/src/main/java/com/gradeit/screen/Tools.kt#L87): Typing a value by hand.
  - [`wheel(name: String, r: P, g: P, b: P, y: P, k: Float): Wheel`](../app/src/main/java/com/gradeit/screen/Tools.kt#L91): A wheel for four controls: red, green, blue and all together. [k] = how far the rim is.
  - [`wheelRow(vararg w: Wheel)`](../app/src/main/java/com/gradeit/screen/Tools.kt#L98): Wheels side by side.
  - [`bars(name: String, r: P, g: P, b: P, y: P)`](../app/src/main/java/com/gradeit/screen/Tools.kt#L100): The same four controls as sliders.
  - [`wheels()`](../app/src/main/java/com/gradeit/screen/Tools.kt#L103): Panel of the primaries.
  - [`reset(name: String, from: P, to: P)`](../app/src/main/java/com/gradeit/screen/Tools.kt#L109): Puts a group of controls back.
  - [`log()`](../app/src/main/java/com/gradeit/screen/Tools.kt#L112): Panel of the log wheels.
  - [`hdr()`](../app/src/main/java/com/gradeit/screen/Tools.kt#L115): Panel of the HDR wheels.
  - [`curves()`](../app/src/main/java/com/gradeit/screen/Tools.kt#L122): Panel of the curves.
  - [`warper()`](../app/src/main/java/com/gradeit/screen/Tools.kt#L128): Panel of the colour warper.
  - [`mixer()`](../app/src/main/java/com/gradeit/screen/Tools.kt#L140): Panel of the channel mixer.
  - [`showKey()`](../app/src/main/java/com/gradeit/screen/Tools.kt#L146): Button that shows what is selected.
  - [`qualifier()`](../app/src/main/java/com/gradeit/screen/Tools.kt#L148): Panel of the selection by colour.
  - [`learn(n: Node, c: FloatArray, how: Int = 0)`](../app/src/main/java/com/gradeit/screen/Tools.kt#L154): Sets the selection around a colour ([how] 0), widens it (1) or keeps the colour out (−1).
  - [`windows()`](../app/src/main/java/com/gradeit/screen/Tools.kt#L163): Panel of the masks.
  - [`tracking()`](../app/src/main/java/com/gradeit/screen/Tools.kt#L174): Panel for letting a mask follow something.
  - [`blur()`](../app/src/main/java/com/gradeit/screen/Tools.kt#L185): Panel for blur, sharpening and noise.
  - [`effects()`](../app/src/main/java/com/gradeit/screen/Tools.kt#L187): Panel of the effects.
  - [`lut()`](../app/src/main/java/com/gradeit/screen/Tools.kt#L189): Panel of the LUTs.
  - [`shoot(v: TreeView, g: Grade)`](../app/src/main/java/com/gradeit/screen/Tools.kt#L193): Makes the small pictures in the tree: what each node gives out.
  - [`nodes()`](../app/src/main/java/com/gradeit/screen/Tools.kt#L196): Panel of the node tree, and of what belongs to the open node as a whole.
    - [`fill()`](../app/src/main/java/com/gradeit/screen/Tools.kt#L203): What can be done with the picked nodes, below the tree.
  - [`full(): Boolean`](../app/src/main/java/com/gradeit/screen/Tools.kt#L228): False, with a message, when no more nodes fit.
  - [`partMenu(v: View, n: Node)`](../app/src/main/java/com/gradeit/screen/Tools.kt#L230): Menu of a mixer or matte.
  - [`input()`](../app/src/main/java/com/gradeit/screen/Tools.kt#L240): Panel for what a clip was recorded as.
  - [`samsung()`](../app/src/main/java/com/gradeit/screen/Tools.kt#L247): Explains where Samsung's LUT comes from.
  - [`web(u: String)`](../app/src/main/java/com/gradeit/screen/Tools.kt#L250): Opens a page in the browser. The app itself has no internet access.
  - [`crop()`](../app/src/main/java/com/gradeit/screen/Tools.kt#L253): Panel for cropping and turning.
  - [`stills()`](../app/src/main/java/com/gradeit/screen/Tools.kt#L259): Panel of versions and saved looks.
    - [`with(g: Grade, q: Node): Grade`](../app/src/main/java/com/gradeit/screen/Tools.kt#L265): The grade with look [q].

## ExportSheet.kt

- [`object ExportSheet`](../app/src/main/java/com/gradeit/screen/ExportSheet.kt#L13): The export window: format, size, quality, name and folder, for one clip or many. The choices are remembered.
  - [`result(a: Activity, q: Int, r: Int, i: Intent?): Boolean`](../app/src/main/java/com/gradeit/screen/ExportSheet.kt#L16): Answer of the folder picker. True when it was meant for this window.
  - [`show(a: Activity, clips: List<Clip>, frameMs: Long = 0, frame: Boolean = false)`](../app/src/main/java/com/gradeit/screen/ExportSheet.kt#L19): Opens the window for these clips. [frame] = one frame of a video at [frameMs] as a photo.
- [`object QueueSheet`](../app/src/main/java/com/gradeit/screen/ExportSheet.kt#L50): Shows the running exports; can be closed, the work goes on.
  - [`show(a: Activity)`](../app/src/main/java/com/gradeit/screen/ExportSheet.kt#L52): Opens the list of exports.
  - [`share(a: Activity, j: Job)`](../app/src/main/java/com/gradeit/screen/ExportSheet.kt#L61): Hands a finished file to another app.

## LibraryActivity.kt

- [`class LibraryActivity : Activity()`](../app/src/main/java/com/gradeit/pages/LibraryActivity.kt#L16): First screen: all clips. Tap opens one, holding selects several, for exporting or for giving all of them the same grade.
  - [`onResume()`](../app/src/main/java/com/gradeit/pages/LibraryActivity.kt#L35): Back in front, e.g. from the settings: a new style shows at once.
  - [`chosen()`](../app/src/main/java/com/gradeit/pages/LibraryActivity.kt#L40): The selected clips.
  - [`toggle(c: Clip)`](../app/src/main/java/com/gradeit/pages/LibraryActivity.kt#L42): Selects a clip or takes it out.
  - [`open(c: Clip)`](../app/src/main/java/com/gradeit/pages/LibraryActivity.kt#L44): Opens the editor, or says that the file is gone.
  - [`canRead(c: Clip)`](../app/src/main/java/com/gradeit/pages/LibraryActivity.kt#L46): Whether the file is still there and may be read.
  - [`refresh()`](../app/src/main/java/com/gradeit/pages/LibraryActivity.kt#L48): Shows the present list and selection.
  - [`queue()`](../app/src/main/java/com/gradeit/pages/LibraryActivity.kt#L50): Shows running and failed exports above the list.
  - [`add()`](../app/src/main/java/com/gradeit/pages/LibraryActivity.kt#L53): Opens the phone's file picker.
  - [`receive(i: Intent?)`](../app/src/main/java/com/gradeit/pages/LibraryActivity.kt#L56): Files sent from other apps ("Share", "Open with").
  - [`take(l: List<Uri>, keep: Boolean)`](../app/src/main/java/com/gradeit/pages/LibraryActivity.kt#L58): Adds files. [keep] = Android can remember the permission to read them.
  - [`paste()`](../app/src/main/java/com/gradeit/pages/LibraryActivity.kt#L65): Gives the copied grade to the selected clips.
  - [`proxies()`](../app/src/main/java/com/gradeit/pages/LibraryActivity.kt#L67): Makes proxies for the selected videos.
  - [`remove()`](../app/src/main/java/com/gradeit/pages/LibraryActivity.kt#L69): Takes the selected clips out of the list; the files stay.

## SettingsActivity.kt

- [`class SettingsActivity : Activity()`](../app/src/main/java/com/gradeit/settings/SettingsActivity.kt#L13): Settings and explanations.
  - [`build()`](../app/src/main/java/com/gradeit/settings/SettingsActivity.kt#L19): Builds the list of settings.
  - [`section(t: String)`](../app/src/main/java/com/gradeit/settings/SettingsActivity.kt#L40): Heading of a group.
  - [`card(t: String, sub: String?, end: View?, f: () -> Unit)`](../app/src/main/java/com/gradeit/settings/SettingsActivity.kt#L42): One line of the settings; [end] = what stands on the right.
  - [`action(t: String, sub: String?, f: () -> Unit)`](../app/src/main/java/com/gradeit/settings/SettingsActivity.kt#L44): A line that does something.
  - [`toggle(t: String, sub: String?, on: Boolean, f: (Boolean) -> Unit)`](../app/src/main/java/com/gradeit/settings/SettingsActivity.kt#L46): A line with a switch.
  - [`choice(t: String, sub: String?, l: List<String>, cur: Int, f: (Int) -> Unit)`](../app/src/main/java/com/gradeit/settings/SettingsActivity.kt#L48): A line with a choice of several.
- [`object ExportFolder`](../app/src/main/java/com/gradeit/settings/SettingsActivity.kt#L53): The folder picker, outside the export window.
  - [`pick(a: Activity)`](../app/src/main/java/com/gradeit/settings/SettingsActivity.kt#L55): Opens the picker.
  - [`result(a: Activity, q: Int, r: Int, i: Intent?)`](../app/src/main/java/com/gradeit/settings/SettingsActivity.kt#L57): Remembers the folder that was picked.

## Prefs.kt

- [`settingsFile(ctx: Context): SharedPreferences`](../app/src/main/java/com/gradeit/settings/Prefs.kt#L7): Where the settings are kept.
- [`class Prefs(ctx: Context)`](../app/src/main/java/com/gradeit/settings/Prefs.kt#L10): All settings of the app.
  - [`gi(k: String, d: Int)`](../app/src/main/java/com/gradeit/settings/Prefs.kt#L13): Reads a whole number.
  - [`gb(k: String, d: Boolean)`](../app/src/main/java/com/gradeit/settings/Prefs.kt#L15): Reads yes or no.
  - [`gs(k: String, d: String?)`](../app/src/main/java/com/gradeit/settings/Prefs.kt#L17): Reads a text.
  - [`gf(k: String, d: Float)`](../app/src/main/java/com/gradeit/settings/Prefs.kt#L19): Reads a number.
  - [`spec()`](../app/src/main/java/com/gradeit/settings/Prefs.kt#L59): The export settings used last.

## Crash.kt

- [`object Crash`](../app/src/main/java/com/gradeit/pages/Crash.kt#L21): Errors: a report is written and shown at once (CrashActivity runs in its own small process, so it works even when the app itself is gone). An error on a background thread doesn't end the app: the app stays open behind the report and starts again when the report is closed. Only an error on the screen's own thread has to restart the app.
  - [`file(ctx: Context)`](../app/src/main/java/com/gradeit/pages/Crash.kt#L25): The newest report.
  - [`install(ctx: Context)`](../app/src/main/java/com/gradeit/pages/Crash.kt#L28): Catches errors on every thread from now on.
  - [`dir(ctx: Context)`](../app/src/main/java/com/gradeit/pages/Crash.kt#L37): Folder of all reports.
  - [`history(ctx: Context): List<File>`](../app/src/main/java/com/gradeit/pages/Crash.kt#L39): Newest first. The file name is the time in milliseconds.
  - [`keep(ctx: Context, text: String)`](../app/src/main/java/com/gradeit/pages/Crash.kt#L41): Adds a report to the log and drops the oldest beyond 50.
  - [`note(what: String, e: Throwable)`](../app/src/main/java/com/gradeit/pages/Crash.kt#L43): A problem the app has dealt with itself (a file that couldn't be read …): only written to the log.
  - [`report(t: Thread, e: Throwable): Boolean`](../app/src/main/java/com/gradeit/pages/Crash.kt#L50): Writes the report and opens it. False when errors come too fast to go on.
  - [`thread(name: String): android.os.HandlerThread`](../app/src/main/java/com/gradeit/pages/Crash.kt#L64): A thread with a message queue that goes on after an error in one of its messages.
  - [`class Handler(val prev: Thread.UncaughtExceptionHandler?) : Thread.UncaughtExceptionHandler`](../app/src/main/java/com/gradeit/pages/Crash.kt#L71): Takes over when a thread dies: writes the report, then shows it from a process of its own.
- [`class CrashActivity : Activity()`](../app/src/main/java/com/gradeit/pages/Crash.kt#L81): Shows the error with buttons to go back, copy and share.
  - [`back()`](../app/src/main/java/com/gradeit/pages/Crash.kt#L105): Returns to the app.
- [`class ErrorLogActivity : Activity()`](../app/src/main/java/com/gradeit/pages/Crash.kt#L111): All error reports so far; tap one to read, share or delete it.
  - [`name(f: File)`](../app/src/main/java/com/gradeit/pages/Crash.kt#L115): Date and time of a report.
  - [`text(t: String, size: Float, color: Int)`](../app/src/main/java/com/gradeit/pages/Crash.kt#L117): A text for this screen.
  - [`card()`](../app/src/main/java/com/gradeit/pages/Crash.kt#L119): A box for this screen.
  - [`button(t: String, f: () -> Unit)`](../app/src/main/java/com/gradeit/pages/Crash.kt#L121): A button for this screen.
  - [`share(t: String)`](../app/src/main/java/com/gradeit/pages/Crash.kt#L123): Sends the report.
  - [`show()`](../app/src/main/java/com/gradeit/pages/Crash.kt#L126): Fills the list.

# Building blocks of the screens (ui/)

## Ui.kt

- [`object Tok`](../app/src/main/java/com/gradeit/ui/Ui.kt#L20): Design tokens: every colour, size and distance a part may use. Accent colour and corner style come from [Theme], which the person can change.
- [`class Variant`](../app/src/main/java/com/gradeit/ui/Ui.kt#L39): What a part is for. The look of each is in [Skin].
- [`class Skin(private val ctx: Context, private val v: Variant, private val tall: Float = Tok.CONTROL) : Drawable()`](../app/src/main/java/com/gradeit/ui/Ui.kt#L53): Background of all parts. Draws fill, press, hover, focus ring, error border, selection and the loading ring from the state of the view.
  - [`has(s: Int)`](../app/src/main/java/com/gradeit/ui/Ui.kt#L61): Whether the view is in this state now.
    - [`line(col: Int, w: Float, inside: Float = 0f)`](../app/src/main/java/com/gradeit/ui/Ui.kt#L73): A border inside the box.
- [`inks(v: Variant): ColorStateList`](../app/src/main/java/com/gradeit/ui/Ui.kt#L88): Text colours of a variant for all its states.
- [`class Role(private val name: String, private val kind: String?) : View.AccessibilityDelegate()`](../app/src/main/java/com/gradeit/ui/Ui.kt#L96): What the view is, for screen readers; "selected" and "disabled" they read from the view itself.
- [`T.look(v: Variant, on: Boolean = false, tall: Float = Tok.CONTROL): T`](../app/src/main/java/com/gradeit/ui/Ui.kt#L101): Gives any view the look, the states, the touch size and the role of a variant. Text and behaviour stay as they are.
- [`uiButton(ctx: Context, text: CharSequence, v: Variant = Variant.SECONDARY, on: Boolean = false, f: ((View) -> Unit)? = null): TextView`](../app/src/main/java/com/gradeit/ui/Ui.kt#L110): A button with a text.
- [`TextView.busy(on: Boolean)`](../app/src/main/java/com/gradeit/ui/Ui.kt#L115): Loading: the text makes way for a turning ring and taps do nothing until it is over.
- [`View.fault(why: String?)`](../app/src/main/java/com/gradeit/ui/Ui.kt#L118): Error: a red border; screen readers say why. null = all right again.
- [`class UiInput(ctx: Context) : EditText(ctx)`](../app/src/main/java/com/gradeit/ui/Ui.kt#L121): Text field. [check] says what is wrong with a text, or null; windows ask it before they close.
  - [`valid(): Boolean`](../app/src/main/java/com/gradeit/ui/Ui.kt#L127): Whether the text is all right; otherwise shows why not.
  - [`show(w: String?)`](../app/src/main/java/com/gradeit/ui/Ui.kt#L129): Shows or removes a message.
- [`class TileState(private val ctx: Context, private val broken: Boolean) : Drawable()`](../app/src/main/java/com/gradeit/ui/Ui.kt#L134): What a picture tile shows while there is no picture: a slow pulse while loading, a sign when it can't be read.
- [`class ScreenState(ctx: Context) : LinearLayout(ctx)`](../app/src/main/java/com/gradeit/ui/Ui.kt#L146): A whole area without content: loading, empty or an error, each with a title, a sentence and, if something can be done, a button.
  - [`put(t: String, s: String, spin: Boolean, action: String?, v: Variant, f: (() -> Unit)?)`](../app/src/main/java/com/gradeit/ui/Ui.kt#L151): Shows one state.
  - [`loading(t: String)`](../app/src/main/java/com/gradeit/ui/Ui.kt#L154): Something is on its way.
  - [`empty(t: String, s: String, action: String? = null, f: (() -> Unit)? = null)`](../app/src/main/java/com/gradeit/ui/Ui.kt#L156): Nothing here yet, and what to do about it.
  - [`error(t: String, s: String, action: String? = null, f: (() -> Unit)? = null)`](../app/src/main/java/com/gradeit/ui/Ui.kt#L158): It didn't work, why, and the way on.
  - [`hide()`](../app/src/main/java/com/gradeit/ui/Ui.kt#L160): There is content now.
- [`class UiSheetActivity : android.app.Activity()`](../app/src/main/java/com/gradeit/ui/Ui.kt#L164): Every part in every state on one page, for checking changes. Not in any menu: adb shell am start -n &lt;package>/.UiSheetActivity (as root).
    - [`hold(v: TextView, s: Int): TextView`](../app/src/main/java/com/gradeit/ui/Ui.kt#L167): A view held in one state, as the drawing sees it.

## Kit.kt

- [`Context.dp(v: Float): Float`](../app/src/main/java/com/gradeit/ui/Kit.kt#L16): Screen units (dp) to pixels.
- [`View.dp(v: Float): Float`](../app/src/main/java/com/gradeit/ui/Kit.kt#L18): Screen units (dp) to pixels.
- [`object Haptics`](../app/src/main/java/com/gradeit/ui/Kit.kt#L21): All vibration goes through here (Settings → Vibration).
- [`View.buzz(c: Int): Boolean`](../app/src/main/java/com/gradeit/ui/Kit.kt#L23): A short vibration, unless it is switched off.
- [`fitText(t: String, p: Paint, maxW: Float): String`](../app/src/main/java/com/gradeit/ui/Kit.kt#L26): Shortens text with "…" to fit a width.
- [`View.squishy(scale: Float = 0.92f)`](../app/src/main/java/com/gradeit/ui/Kit.kt#L34): Gentle press feedback: scales the view down a little while pressed.
  - [`anim(s: Float, d: Long)`](../app/src/main/java/com/gradeit/ui/Kit.kt#L37): Shrinks or grows the button smoothly.
- [`class Mi(val text: String, val selected: Boolean = false, val sub: List<Mi>? = null,`](../app/src/main/java/com/gradeit/ui/Kit.kt#L46): One row of a themed menu. sub = a small side menu that opens next to this row.
- [`colorDotText(name: String, color: Int, dotSize: Float = 1.25f): CharSequence`](../app/src/main/java/com/gradeit/ui/Kit.kt#L50): "● Name" with the dot and the text in [color] (theme colour picker).
- [`object Theme`](../app/src/main/java/com/gradeit/ui/Kit.kt#L57): App accent colour (settings → Theme colour). Read once per screen; screens recreate when it changes.
  - [`load(ctx: Context)`](../app/src/main/java/com/gradeit/ui/Kit.kt#L71): Reads colour and corners from the settings.
  - [`r(px: Float)`](../app/src/main/java/com/gradeit/ui/Kit.kt#L81): A corner radius after the corner style.
  - [`mix(a: Int, b: Int, t: Float): Int`](../app/src/main/java/com/gradeit/ui/Kit.kt#L83): Colour between two colours.
  - [`alpha(c: Int, a: Int)`](../app/src/main/java/com/gradeit/ui/Kit.kt#L94): Same colour with alpha.
  - [`a(alpha: Int)`](../app/src/main/java/com/gradeit/ui/Kit.kt#L96): Accent with a given alpha (0–255).
- [`menuCardBase(ctx: Context): android.graphics.drawable.GradientDrawable`](../app/src/main/java/com/gradeit/ui/Kit.kt#L101): Background of menus: colour, border, corners.
- [`menuCard(ctx: Context, bar: Boolean = false): android.graphics.drawable.Drawable`](../app/src/main/java/com/gradeit/ui/Kit.kt#L106): Menu card background; with bar = a bold theme-coloured line down the left side.
- [`themedMenu(anchor: View, items: List<Mi>, title: String? = null, keepClear: View? = null): android.widget.PopupWindow`](../app/src/main/java/com/gradeit/ui/Kit.kt#L124): Menu in the app's own style: dark rounded card, white rows, the selected row in the accent colour, no bullets. A row with a sub-menu opens it beside the row (straight away if that row is already selected). Both cards live in one full-screen transparent window; tapping outside closes everything.
  - [`openSub(row: View, sub: List<Mi>)`](../app/src/main/java/com/gradeit/ui/Kit.kt#L155): Opens a submenu to the right of its row.
  - [`place()`](../app/src/main/java/com/gradeit/ui/Kit.kt#L195): Next to the button in any orientation: the turned menu's on-screen rectangle (width and height swap at 90°/270°) goes below the button, or above it when there's no room, kept inside the screen.
- [`splitFirst(items: List<Mi>)`](../app/src/main/java/com/gradeit/ui/Kit.kt#L242): Puts a dividing line after a neutral first choice (Off, None, Auto, Standard …).
- [`divider(ctx: Context)`](../app/src/main/java/com/gradeit/ui/Kit.kt#L245): Thin line between menu entries.
- [`dividerLp(ctx: Context)`](../app/src/main/java/com/gradeit/ui/Kit.kt#L247): Size and margins of that line.
- [`menuRow(ctx: Context, m: Mi)`](../app/src/main/java/com/gradeit/ui/Kit.kt#L251): One line of a menu, with icon, text and mark.
- [`dropdown(anchor: View, items: List<String>, checked: Int = -1, title: String? = null, keepClear: View? = null, onPick: (Int) -> Unit)`](../app/src/main/java/com/gradeit/ui/Kit.kt#L276): Simple list in the themed style. checked = the selected row (-1 = none).
- [`android.app.Activity.pill(text: String, long: Boolean = false)`](../app/src/main/java/com/gradeit/ui/Kit.kt#L281): Short message in the app's style: a dark pill with a thin accent edge, near the top. Replaces Android toasts.
- [`themedEdit(ctx: Context, value: String = "", hint: String? = null): UiInput`](../app/src/main/java/com/gradeit/ui/Kit.kt#L301): Text field styled for the dark dialogs.
- [`themedDialog(ctx: Context, title: String, message: String? = null, content: View? = null, ok: String = "OK",`](../app/src/main/java/com/gradeit/ui/Kit.kt#L304): Dialog in the app's style: dark rounded card, white title, accent (or red) action and a plain Cancel.
- [`android.app.Activity.screenHeader(title: String, sub: String? = null): View`](../app/src/main/java/com/gradeit/ui/Kit.kt#L330): Screen header used by every secondary screen: back arrow and title (same as Settings).
- [`helpDialog(ctx: Context, title: String, text: String)`](../app/src/main/java/com/gradeit/ui/Kit.kt#L341): Explanation window: closes with Okay or a tap anywhere outside it.
- [`class HelpMark(ctx: Context) : Drawable()`](../app/src/main/java/com/gradeit/ui/Kit.kt#L350): Small round question mark.

## Controls.kt

- [`ink(c: Int, size: Float, bold: Boolean = false, align: Paint.Align = Paint.Align.LEFT)`](../app/src/main/java/com/gradeit/ui/Controls.kt#L16): A paint for text.
- [`class Taps`](../app/src/main/java/com/gradeit/ui/Controls.kt#L19): Tells double taps from drags for all controls.
  - [`up(e: MotionEvent, near: Float): Boolean`](../app/src/main/java/com/gradeit/ui/Controls.kt#L21): Call when a finger is lifted without having moved; true for the second tap in a row at the same place.
- [`class Slide(ctx: Context, val label: String, private val min: Float, private val max: Float, private val def: Float, private val get: () -> Float, private val fmt: (Float)  …`](../app/src/main/java/com/gradeit/ui/Controls.kt#L27): One line with a name, a track and a number. Drag anywhere on it, sideways: the value moves with the finger from where it was, so nothing jumps. Two fingers' width above or below the line it moves ten times finer. Double tap: back to the start. Hold: type a number.
  - [`onKeyDown(k: Int, e: android.view.KeyEvent): Boolean`](../app/src/main/java/com/gradeit/ui/Controls.kt#L38): Arrow keys left and right change the value, as with any slider.
- [`class Wheel(ctx: Context, private val title: String, /** Colour as blue and red difference, -1..1 */ private val getBall: () -> PointF, private val setBall: (Float, Float)  …`](../app/src/main/java/com/gradeit/ui/Controls.kt#L63): A colour wheel. The ball gives a tint (right = blue, up = red, as on the vectorscope), the dial below makes the range darker or brighter. Drags are relative and slow, like a trackball. Double tap on the wheel or the dial: back to the start.
  - [`col(x: Float, y: Float): Int`](../app/src/main/java/com/gradeit/ui/Controls.kt#L72): Colour of the ring at a direction.
- [`class CurveView(ctx: Context) : View(ctx)`](../app/src/main/java/com/gradeit/ui/Controls.kt#L96): Draws a curve and lets the person bend it. Tap: new point; drag: move; drag far out or double tap: remove. [flat] curves start as a line in the middle, the others as a diagonal. The picture's histogram lies behind the tone curves, the colours behind the hue curves.
  - [`along(q: Mark): Float`](../app/src/main/java/com/gradeit/ui/Controls.kt#L100): Where a colour lies along the bottom of the present curve.
  - [`show(k: Cv, l: ArrayList<FloatArray>)`](../app/src/main/java/com/gradeit/ui/Controls.kt#L106): Shows another curve.
  - [`colour()`](../app/src/main/java/com/gradeit/ui/Controls.kt#L109): Colour of the line.
  - [`ends()`](../app/src/main/java/com/gradeit/ui/Controls.kt#L122): A tone curve needs its ends before the first own point.
  - [`clean()`](../app/src/main/java/com/gradeit/ui/Controls.kt#L124): Removes all points when the curve changes nothing.
- [`class WarpView(ctx: Context) : View(ctx)`](../app/src/main/java/com/gradeit/ui/Controls.kt#L142): The colour warper: all colours on a disc with a net of handles, turned like the vectorscope (a hue sits at the same angle on both; saturation goes outwards). Moving a handle moves the colours around it; colours further away follow less. Tools: choose several handles, move or rotate them, or push them with a soft brush.
  - [`class Tool(val label: String)`](../app/src/main/java/com/gradeit/ui/Controls.kt#L144): What the finger does on the disc.
    - [`angle(h: Float): Double`](../app/src/main/java/com/gradeit/ui/Controls.kt#L157): Angle on the disc of a hue (0..1).
    - [`hue(angle: Double): Float`](../app/src/main/java/com/gradeit/ui/Controls.kt#L159): Hue (0..1) at an angle of the disc.
  - [`show(l: ArrayList<FloatArray>)`](../app/src/main/java/com/gradeit/ui/Controls.kt#L173): Shows the handles of a node.
  - [`pos(h: Float, s: Float): PointF`](../app/src/main/java/com/gradeit/ui/Controls.kt#L176): Place of a colour on the disc.
  - [`entry(h: FloatArray)`](../app/src/main/java/com/gradeit/ui/Controls.kt#L177)
  - [`now(h: FloatArray): PointF`](../app/src/main/java/com/gradeit/ui/Controls.kt#L179): Where a handle is now.
  - [`place(h: FloatArray, x: Float, y: Float)`](../app/src/main/java/com/gradeit/ui/Controls.kt#L181): Puts a handle at a place given in disc units.
  - [`nearest(x: Float, y: Float)`](../app/src/main/java/com/gradeit/ui/Controls.kt#L199)
  - [`unit(h: FloatArray): FloatArray`](../app/src/main/java/com/gradeit/ui/Controls.kt#L200)
  - [`grab(x: Float, y: Float)`](../app/src/main/java/com/gradeit/ui/Controls.kt#L202): Which handles a drag takes along.
  - [`drag(x: Float, y: Float)`](../app/src/main/java/com/gradeit/ui/Controls.kt#L212): Moves the held handles to follow the finger.
  - [`unselect()`](../app/src/main/java/com/gradeit/ui/Controls.kt#L236): Lets go of the chosen handles.
  - [`setTool(t: Tool)`](../app/src/main/java/com/gradeit/ui/Controls.kt#L238): The chosen handles are kept when the tool changes.

## TreeView.kt

- [`class TreeView(ctx: Context) : View(ctx)`](../app/src/main/java/com/gradeit/ui/TreeView.kt#L19): The node tree, laid out like the node editor of DaVinci Resolve: clip on the left, output on the right, a small picture in every node. Green = pictures, blue = selections ("keys"); a triangle takes something in, a square gives it out. Everything is done by dragging: from a square or triangle for a new line, a line itself to lead it elsewhere or, dropped on an empty place, to cut it, and a node to move it or to drop it into a line.
  - [`interface Host`](../app/src/main/java/com/gradeit/ui/TreeView.kt#L21): What the tree asks its owner to do.
    - [`message(s: String)`](../app/src/main/java/com/gradeit/ui/TreeView.kt#L26): A line was dropped onto another line: a mixer can go there. */ /** [first] = to be done before, if it is done. */ fun merge(from: Int, to: Int, other: Int, first: () -> Unit)
  - [`class Hand(val label: String, val hint: String)`](../app/src/main/java/com/gradeit/ui/TreeView.kt#L31): What a finger does: everything, only move nodes, or draw a frame that picks nodes.
  - [`show(grade: Grade, selected: Int)`](../app/src/main/java/com/gradeit/ui/TreeView.kt#L46): Shows a grade; [selected] = number of the open node.
  - [`size(n: Node): Pair<Float, Float>`](../app/src/main/java/com/gradeit/ui/TreeView.kt#L49): Size of a node: mixers grow with their connections.
  - [`arrange()`](../app/src/main/java/com/gradeit/ui/TreeView.kt#L51): Gives every node without a place of its own one: how far right depends on how many nodes come before it, how far down on where its pictures come from.
  - [`pin()`](../app/src/main/java/com/gradeit/ui/TreeView.kt#L69): Remembers where every node is now, so that moving one doesn't rearrange the others.
  - [`fit()`](../app/src/main/java/com/gradeit/ui/TreeView.kt#L71): Shows the whole tree, but never too small to read.
  - [`whole()`](../app/src/main/java/com/gradeit/ui/TreeView.kt#L73): Shows everything again.
  - [`class Port(val id: Int, val into: Boolean, val key: Boolean, val slot: Int, val x: Float, val y: Float)`](../app/src/main/java/com/gradeit/ui/TreeView.kt#L79): One triangle or square: of which node, taking in or giving out, picture or key, and which place in a mixer.
  - [`ports(): List<Port>`](../app/src/main/java/com/gradeit/ui/TreeView.kt#L81): All of them. A mixer always has a free one more than it uses.
  - [`class Line(val from: Int, val to: Int, val key: Boolean, val a: Port, val b: Port)`](../app/src/main/java/com/gradeit/ui/TreeView.kt#L87): One line.
  - [`lines(ps: List<Port> = ports()): List<Line>`](../app/src/main/java/com/gradeit/ui/TreeView.kt#L89): All lines.
  - [`mark(c: Canvas, q: Port, big: Boolean, used: Boolean)`](../app/src/main/java/com/gradeit/ui/TreeView.kt#L97): A triangle or square.
  - [`fitted(s: String, w: Float): String`](../app/src/main/java/com/gradeit/ui/TreeView.kt#L100): A name, shortened to fit.
  - [`node(c: Canvas, id: Int, r: RectF, live: Boolean)`](../app/src/main/java/com/gradeit/ui/TreeView.kt#L119): Draws one node.
  - [`icon(c: Canvas, n: Node, r: RectF)`](../app/src/main/java/com/gradeit/ui/TreeView.kt#L135): Sign of a mixer: two lines side by side (parallel), sheets (layers), two rings (keys).
  - [`class Held(val fixed: Port, val old: Line?)`](../app/src/main/java/com/gradeit/ui/TreeView.kt#L141): A line in the hand: its fixed end, and the connection it was before (null = a new one).
  - [`ok(h: Held, q: Port): Boolean`](../app/src/main/java/com/gradeit/ui/TreeView.kt#L147): Whether the line in the hand may end at [q].
  - [`near(x: Float, y: Float, reach: Float): Line?`](../app/src/main/java/com/gradeit/ui/TreeView.kt#L151): The nearest line to a point.
  - [`rest()`](../app/src/main/java/com/gradeit/ui/TreeView.kt#L180): Nothing is held any more.
  - [`edge(x: Float, y: Float)`](../app/src/main/java/com/gradeit/ui/TreeView.kt#L182): While something is carried to the border, the tree slides along.
  - [`fits(n: Node, l: Line): Boolean`](../app/src/main/java/com/gradeit/ui/TreeView.kt#L184): Whether a node can go into a line without a circle, once it is taken out of its old place.
  - [`drop()`](../app/src/main/java/com/gradeit/ui/TreeView.kt#L186): The line was let go: connect it, lead it elsewhere, or cut it.
  - [`cut(l: Line)`](../app/src/main/java/com/gradeit/ui/TreeView.kt#L192): Takes a line away.
- [`class GroupIcon(ctx: Context, private val g: Group, col: Int) : android.graphics.drawable.Drawable()`](../app/src/main/java/com/gradeit/ui/TreeView.kt#L197): Line pictures for the groups of tools: a colour wheel, a mask, sparks, a small tree, two pictures, a crop frame.
- [`class RoundHelp(ctx: Context) : android.graphics.drawable.Drawable()`](../app/src/main/java/com/gradeit/ui/TreeView.kt#L218): A question mark in a circle: tap for an explanation.

## TimeLine.kt

- [`class TimeLine(ctx: Context) : View(ctx)`](../app/src/main/java/com/gradeit/ui/TimeLine.kt#L27): Time line of a video. The white line stays in the middle and the film moves under it: drag or throw it, pinch for the scale, from the whole clip down to single frames, double tap for near and far. The yellow edges are the in and out point. All times inside are in milliseconds.
  - [`at(m: Double)`](../app/src/main/java/com/gradeit/ui/TimeLine.kt#L42): Where a time is on the screen, and the other way round.
  - [`time(x: Float)`](../app/src/main/java/com/gradeit/ui/TimeLine.kt#L44): The time at a place on the screen.
  - [`source(u: Uri, w: Int, h: Int)`](../app/src/main/java/com/gradeit/ui/TimeLine.kt#L52): Sets the video the small pictures come from, and its shape.
  - [`fetch()`](../app/src/main/java/com/gradeit/ui/TimeLine.kt#L54): Fetches missing pictures on a thread of its own, those needed now first.
  - [`go(m: Double)`](../app/src/main/java/com/gradeit/ui/TimeLine.kt#L78): Moves to a time and tells the picture, with a click per frame when frames are wide.
  - [`rest()`](../app/src/main/java/com/gradeit/ui/TimeLine.kt#L80): At rest the line stands on a whole frame, when frames can be told apart.
  - [`glide(m: Double)`](../app/src/main/java/com/gradeit/ui/TimeLine.kt#L91): Moves smoothly to a time.
  - [`trim(x: Float)`](../app/src/main/java/com/gradeit/ui/TimeLine.kt#L105): Moves the in or out point under the finger. The film stands still meanwhile; the picture shows the new edge.

## ScopeView.kt

- [`class ScopeView(ctx: Context) : View(ctx)`](../app/src/main/java/com/gradeit/ui/ScopeView.kt#L12): One to four scopes side by side. Tap a scope to choose another kind; the numbers are computed on a thread of their own, always from the newest picture.
  - [`box(i: Int): RectF`](../app/src/main/java/com/gradeit/ui/ScopeView.kt#L34): Area of scope number [i].
  - [`feed(px: IntArray, w: Int, h: Int)`](../app/src/main/java/com/gradeit/ui/ScopeView.kt#L41): Takes a new small copy of the picture.
  - [`again()`](../app/src/main/java/com/gradeit/ui/ScopeView.kt#L43): Counts again on the background thread; skips pictures while it is still busy.
  - [`corner(c: Canvas, b: RectF, dark: Boolean)`](../app/src/main/java/com/gradeit/ui/ScopeView.kt#L56): Triangle for clipping in a corner of the histogram: filled when something is clipped, framed while the picture shows where.
  - [`points(c: Canvas, k: Scope, b: RectF, pointsX: List<Float>)`](../app/src/main/java/com/gradeit/ui/ScopeView.kt#L60): Where the chosen points lie on scope [k] in [b].
  - [`scale(c: Canvas, k: Scope, b: RectF)`](../app/src/main/java/com/gradeit/ui/ScopeView.kt#L75): Lines and marks.

## Overlay.kt

- [`class Overlay(ctx: Context) : View(ctx)`](../app/src/main/java/com/gradeit/ui/Overlay.kt#L21): Lies over the picture: handles of the power window, the crop frame, the picker, the comparison line. Two fingers zoom and move the picture; holding one finger still shows the picture without the grade.
  - [`class Mode`](../app/src/main/java/com/gradeit/ui/Overlay.kt#L23): What touching the picture does.
  - [`least()`](../app/src/main/java/com/gradeit/ui/Overlay.kt#L46): Furthest the picture can be shrunk: as far as it takes to fit whole into a room lower than it is.
  - [`room(pw: Int, ph: Int, rw: Int, rh: Int)`](../app/src/main/java/com/gradeit/ui/Overlay.kt#L48): Sets the sizes; [size] then tells how large the picture's views have to be.
  - [`size(): Pair<Int, Int>`](../app/src/main/java/com/gradeit/ui/Overlay.kt#L50): Size of the picture on the screen at this magnification.
  - [`like(o: Overlay)`](../app/src/main/java/com/gradeit/ui/Overlay.kt#L52): Takes over how another overlay was magnified.
  - [`frame()`](../app/src/main/java/com/gradeit/ui/Overlay.kt#L54): Works out the visible part of the picture from the magnification and the middle.
  - [`sx(x: Float)`](../app/src/main/java/com/gradeit/ui/Overlay.kt#L56): Place on the screen of a point of the picture (0..1).
  - [`line(c: Canvas, q: Path, color: Int = Theme.accent)`](../app/src/main/java/com/gradeit/ui/Overlay.kt#L66): Draws a line with a dark edge, visible on any picture.
  - [`dot(c: Canvas, x: Float, y: Float, on: Boolean = false)`](../app/src/main/java/com/gradeit/ui/Overlay.kt#L68): Draws a handle.
  - [`handles(w: Win): List<PointF>`](../app/src/main/java/com/gradeit/ui/Overlay.kt#L70): Handles of a window on the screen: right, bottom, turn, softness.
  - [`window(c: Canvas, w: Win)`](../app/src/main/java/com/gradeit/ui/Overlay.kt#L73): Draws a window: outline, soft edge, handles.
  - [`crop(c: Canvas)`](../app/src/main/java/com/gradeit/ui/Overlay.kt#L79): Draws the crop frame.
  - [`markAt(x: Float, y: Float)`](../app/src/main/java/com/gradeit/ui/Overlay.kt#L85): The point under the finger, -1 = none.
  - [`tap(e: MotionEvent)`](../app/src/main/java/com/gradeit/ui/Overlay.kt#L100): A short touch.
  - [`grab(x: Float, y: Float): Int`](../app/src/main/java/com/gradeit/ui/Overlay.kt#L105): What lies under the finger: 0 nothing, 1 the whole thing, 10 + n = handle n, 2.. = crop edges.
  - [`drag(x: Float, y: Float)`](../app/src/main/java/com/gradeit/ui/Overlay.kt#L110): Moving a handle, a window or the crop frame.
  - [`fit(k: Int = 2)`](../app/src/main/java/com/gradeit/ui/Overlay.kt#L123): Keeps the chosen shape of the crop.

# Grading engine (engine/)

## Params.kt

- [`class P(val label: String, val min: Float, val max: Float, val def: Float = 0f)`](../app/src/main/java/com/gradeit/engine/Params.kt#L8): Every number a node can have. The order is the order in the shader: the array uP[] holds them all, and [header] writes a name for each one into the shader (P_LIFT_R and so on), so a new control needs one line here and its use in node.glsl. [def] = no effect.
    - [`header()`](../app/src/main/java/com/gradeit/engine/Params.kt#L53): Names for the shader.
- [`class Cv(val label: String, val flat: Boolean, val cyclic: Boolean = false)`](../app/src/main/java/com/gradeit/engine/Params.kt#L58): Curves a node can have. Each is a list of points; [flat] = no effect is a line at one half instead of a diagonal.
- [`class Kind(val label: String, val picture: Boolean, val many: Boolean)`](../app/src/main/java/com/gradeit/engine/Params.kt#L66): What a node is: an ordinary one, a mixer for pictures, a mixer for selections, or a matte (a selection from a picture file). [picture]: gives a picture; [many]: takes several connections.
- [`class KeyMix(val label: String)`](../app/src/main/java/com/gradeit/engine/Params.kt#L69): How the keys going into a key mixer are put together.
- [`class Join(val label: String, val hint: String)`](../app/src/main/java/com/gradeit/engine/Params.kt#L72): How a new node is added.
- [`class Mix(val label: String)`](../app/src/main/java/com/gradeit/engine/Params.kt#L80): Blend modes of a layer node.
- [`class Shape(val label: String)`](../app/src/main/java/com/gradeit/engine/Params.kt#L83): Shape of a power window.

## Grade.kt

- [`class Win(var shape: Shape = Shape.CIRCLE, var x: Float = .5f, var y: Float = .5f, var w: Float = .25f, var h: Float = .25f, var rot: Float = 0f, var soft: Float = .15f,`](../app/src/main/java/com/gradeit/engine/Grade.kt#L12): A power window. Positions are shares of the picture, sizes shares of its height; [pts] = corners of a polygon or curve, relative to the middle.
  - [`copy()`](../app/src/main/java/com/gradeit/engine/Grade.kt#L17): A copy that can be changed on its own.
  - [`at(ms: Long): Win`](../app/src/main/java/com/gradeit/engine/Grade.kt#L19): The window at a time of the clip, moved by its tracked path.
  - [`toJson()`](../app/src/main/java/com/gradeit/engine/Grade.kt#L22): As text for the file.
- [`class Node(var name: String = "", var on: Boolean = true, var join: Join = Join.SERIAL, var mix: Mix = Mix.NORMAL, val v: FloatArray = defaults(), var lut: String = "",`](../app/src/main/java/com/gradeit/engine/Grade.kt#L31): One node: a set of corrections with its own selection.
  - [`wired(o: Node): Node`](../app/src/main/java/com/gradeit/engine/Grade.kt#L44): Takes over the connections of [o], but not its number.
  - [`has(vararg p: P)`](../app/src/main/java/com/gradeit/engine/Grade.kt#L48): Whether one of these controls does something.
  - [`at(ms: Long): FloatArray`](../app/src/main/java/com/gradeit/engine/Grade.kt#L50): All values at a time of the clip.
  - [`copy()`](../app/src/main/java/com/gradeit/engine/Grade.kt#L55): A copy the graphics thread can read while the person goes on changing this one.
  - [`toJson(): JSONObject`](../app/src/main/java/com/gradeit/engine/Grade.kt#L57): As text for the file; only what differs from the start.
    - [`from(o: JSONObject): Node`](../app/src/main/java/com/gradeit/engine/Grade.kt#L66): Unknown names (from a newer version) are left out instead of failing.
- [`class Grade(val nodes: ArrayList<Node> = arrayListOf(Node()), val out: Node = Node("Output"))`](../app/src/main/java/com/gradeit/engine/Grade.kt#L79): A whole grade: the nodes in the order they are calculated, and [out], the end where their pictures come together.
  - [`copy()`](../app/src/main/java/com/gradeit/engine/Grade.kt#L82): A copy that can be changed on its own.
  - [`toJson()`](../app/src/main/java/com/gradeit/engine/Grade.kt#L85): As text for the file.
- [`class Input(var source: Source = Source.SDR, /** true: made normal before the first node; false: graded as log and transformed at the end */ var first: Boolean = false, var …`](../app/src/main/java/com/gradeit/engine/Grade.kt#L92): How the clip comes in, before the first node.
  - [`copy()`](../app/src/main/java/com/gradeit/engine/Grade.kt#L95): A camera maker's LUT used instead of the formula. */ var lut: String = "") {
  - [`toJson()`](../app/src/main/java/com/gradeit/engine/Grade.kt#L97): As text for the file.
- [`points(l: List<FloatArray>)`](../app/src/main/java/com/gradeit/engine/Grade.kt#L102): Points as lists of numbers.
- [`points(a: JSONArray?): ArrayList<FloatArray>`](../app/src/main/java/com/gradeit/engine/Grade.kt#L104): Reads a list of points.
- [`JSONObject.f(k: String, d: Float = 0f)`](../app/src/main/java/com/gradeit/engine/Grade.kt#L106): A number from JSON.
- [`> pick(name: String, d: E): E`](../app/src/main/java/com/gradeit/engine/Grade.kt#L108): An enum value by name, or [d].
- [`lerp(m: java.util.TreeMap<Long, FloatArray>, t: Long): FloatArray`](../app/src/main/java/com/gradeit/engine/Grade.kt#L111): Value between two keyframes; before the first and after the last one it stays.
- [`class Spline(pts: List<FloatArray>, cyclic: Boolean = false)`](../app/src/main/java/com/gradeit/engine/Grade.kt#L118): Smooth line through points that never overshoots between them (monotone cubic, Fritsch and Carlson).
  - [`at(t: Float): Float`](../app/src/main/java/com/gradeit/engine/Grade.kt#L129): Height of the curve at [t].
- [`object Tables`](../app/src/main/java/com/gradeit/engine/Grade.kt#L137): Tables for the shader, made from what the person has drawn.
  - [`curves(n: Node): FloatArray`](../app/src/main/java/com/gradeit/engine/Grade.kt#L140): Row 0: luma, red, green, blue. Row 1: hue against hue, saturation, luminance, and luminance against saturation. Row 2: saturation against saturation and luminance.
  - [`curveBits(n: Node)`](../app/src/main/java/com/gradeit/engine/Grade.kt#L146): Which curves are in use, as bits.
  - [`warp(n: Node): FloatArray`](../app/src/main/java/com/gradeit/engine/Grade.kt#L151): The warper's points spread over all colours: each point pulls its neighbourhood, fading out with distance on the colour disc. The middle (grey) stays. Red = hue shift + 0.5, green = saturation factor / 2, blue = brightness shift + 0.5; across: hue, down: saturation.

## Graph.kt

- [`Grade.find(id: Int): Node?`](../app/src/main/java/com/gradeit/engine/Graph.kt#L14): The node with this number, also the end.
- [`Grade.free(): Int`](../app/src/main/java/com/gradeit/engine/Graph.kt#L16): An unused number.
- [`Grade.no(n: Node): Int`](../app/src/main/java/com/gradeit/engine/Graph.kt#L18): The number people see: only ordinary nodes are counted, in the order in which they were added, so that new connections don't change it.
- [`Grade.title(id: Int): String`](../app/src/main/java/com/gradeit/engine/Graph.kt#L20): What a node is called in lists and messages.
- [`Grade.users(id: Int): List<Node>`](../app/src/main/java/com/gradeit/engine/Graph.kt#L22): All nodes that get the picture (or, for key mixers, the key) of node [id].
- [`Grade.keyUsed(id: Int): Boolean`](../app/src/main/java/com/gradeit/engine/Graph.kt#L24): Whether the selection of this node is used somewhere else.
- [`Grade.before(n: Node): Set<Int>`](../app/src/main/java/com/gradeit/engine/Graph.kt#L26): Everything node [n] depends on, itself included.
- [`Grade.path(id: Int): Set<Int>`](../app/src/main/java/com/gradeit/engine/Graph.kt#L29): The nodes a picture has gone through, without those that only gave a key.
- [`Grade.common(ids: List<Int>): Int`](../app/src/main/java/com/gradeit/engine/Graph.kt#L31): The last picture that all these nodes share; the clip if there is no other.
- [`Grade.branches(m: Node): List<List<Node>>`](../app/src/main/java/com/gradeit/engine/Graph.kt#L34): The ordinary nodes of each branch that ends in mixer [m], from where the branches part.
- [`Grade.gives(id: Int, key: Boolean): Boolean`](../app/src/main/java/com/gradeit/engine/Graph.kt#L37): Whether node [id] has a picture to give, and whether it has a key.
- [`Grade.tidy()`](../app/src/main/java/com/gradeit/engine/Graph.kt#L40): Repairs numbers and connections and puts the nodes in order. Cheap, called after every change.
- [`Grade.chain()`](../app/src/main/java/com/gradeit/engine/Graph.kt#L56): Grades from versions up to 0.3 were a row, each node saying how it joins the ones before it. Turns that into connections.
  - [`class Wire(val from: List<Int>, val join: Join = Join.PARALLEL, val mix: Mix = Mix.NORMAL)`](../app/src/main/java/com/gradeit/engine/Graph.kt#L58): What the next node would be connected to.
  - [`take(n: Node, w: Wire)`](../app/src/main/java/com/gradeit/engine/Graph.kt#L61): Connects a node in the same way.
  - [`one(w: Wire): Wire`](../app/src/main/java/com/gradeit/engine/Graph.kt#L63): Several pictures become the one of a mixer.
- [`Grade.addAfter(n: Node, new: Node, outside: Boolean = false)`](../app/src/main/java/com/gradeit/engine/Graph.kt#L72): Puts [new] behind [n]: everything that came from [n] now comes from [new]. [outside]: works where [n] has selected nothing.
- [`Grade.addBeside(n: Node, new: Node, k: Kind)`](../app/src/main/java/com/gradeit/engine/Graph.kt#L74): Puts [new] beside [n]: it gets the same picture. If [n] doesn't lead into such a mixer yet, one is made behind it.
- [`Grade.insert(from: Int, to: Node, new: Node)`](../app/src/main/java/com/gradeit/engine/Graph.kt#L79): Puts [new] into the connection from [from] to [to]. Also moves a node that is in the tree already.
- [`Grade.merge(from: Int, to: Node, other: Int, k: Kind): Boolean`](../app/src/main/java/com/gradeit/engine/Graph.kt#L82): Puts a mixer into the connection from [from] to [to], where the picture of [other] joins.
- [`Grade.can(from: Int, to: Node, key: Boolean = to.kind == Kind.KEYS): Boolean`](../app/src/main/java/com/gradeit/engine/Graph.kt#L85): Whether node [to] can get its picture or key from [from]: the right kind, and not round in a circle.
- [`Grade.connect(from: Int, to: Node, at: Int = -1): Boolean`](../app/src/main/java/com/gradeit/engine/Graph.kt#L87): Gives [to] the picture of [from]. A mixer takes it in at place [at] (or last), any other node instead of the one it had.
- [`Grade.connectKey(from: Int, to: Node, inv: Boolean = false): Boolean`](../app/src/main/java/com/gradeit/engine/Graph.kt#L89): Gives [to] the selection of [from]; [inv] = the opposite of it.
- [`Grade.cut(from: Int, to: Node): Boolean`](../app/src/main/java/com/gradeit/engine/Graph.kt#L91): Takes a connection away. Without one, the output shows the clip as it is.
- [`Grade.lift(n: Node)`](../app/src/main/java/com/gradeit/engine/Graph.kt#L94): Closes the gap that node [n] leaves: whatever it fed gets its picture from the node before.
- [`Grade.drop(n: Node)`](../app/src/main/java/com/gradeit/engine/Graph.kt#L100): Takes a node out and closes the gap. Mixers with only one picture left go too. The last ordinary node stays.
- [`Grade.move(n: Node, back: Boolean): Boolean`](../app/src/main/java/com/gradeit/engine/Graph.kt#L106): Lets a node change places with the ordinary node before it ([back]) or after it.
- [`Grade.replace(i: Int, x: Node)`](../app/src/main/java/com/gradeit/engine/Graph.kt#L109): Puts [x] into the place of node number [i] in the list, with its connections.
- [`Grade.append(x: Node)`](../app/src/main/java/com/gradeit/engine/Graph.kt#L111): Adds a node at the very end.
- [`Grade.append(g: Grade)`](../app/src/main/java/com/gradeit/engine/Graph.kt#L113): Adds a whole other grade behind this one.

## Pipeline.kt

- [`class Frame(val tex: Int, val external: Boolean, val matrix: FloatArray, val w: Int, val h: Int, /** Time in the clip, for keyframes and tracked windows. */ val ms: Long =  …`](../app/src/main/java/com/gradeit/engine/Pipeline.kt#L22): A picture for the pipeline: a texture, how to find a point of the upright picture in it, and its upright size.
- [`class Look2(val view: Int = 0, val split: Int = 0, val at: Float = .5f, val dither: Float = 1f / 255, val crop: FloatArray = floatArrayOf(0f, 0f, 1f, 1f), val node: Int = - …`](../app/src/main/java/com/gradeit/engine/Pipeline.kt#L25): What to show besides the finished picture.
- [`class Pipeline(private val ctx: Context)`](../app/src/main/java/com/gradeit/engine/Pipeline.kt#L35): Turns a photo or video frame into the graded picture on the graphics chip. The preview, video export, photo export and LUT export all use this one class, so they can't differ. source → input.glsl → node.glsl (once per node, with key, blur and noise passes when needed) → final.glsl → screen, encoder or file Between the steps the picture is kept in 16-bit floats. All calls on the thread that owns the GL context.
  - [`asset(n: String)`](../app/src/main/java/com/gradeit/engine/Pipeline.kt#L38): Reads a shader file.
  - [`prog(name: String, external: Boolean = false): Prog`](../app/src/main/java/com/gradeit/engine/Pipeline.kt#L43): A shader program, made when it is first needed. [external] = reads video frames.
  - [`draw(w: Int, h: Int, fbo: Int)`](../app/src/main/java/com/gradeit/engine/Pipeline.kt#L52): Fills a target.
  - [`draw(t: Tex)`](../app/src/main/java/com/gradeit/engine/Pipeline.kt#L54): Fills a picture.
  - [`class Small(val id: Int, var stamp: Any?)`](../app/src/main/java/com/gradeit/engine/Pipeline.kt#L59): A small texture and what it was made from.
  - [`lut(name: String): Int`](../app/src/main/java/com/gradeit/engine/Pipeline.kt#L62): 3D texture of a LUT; 0 when it is missing.
  - [`table(key: String, w: Int, h: Int, stamp: Any, wrap: Int, make: () -> FloatArray): Int`](../app/src/main/java/com/gradeit/engine/Pipeline.kt#L70): A table as a texture; made again only when [stamp] has changed.
  - [`matte(name: String): Int`](../app/src/main/java/com/gradeit/engine/Pipeline.kt#L77): The picture of a matte as a texture; 0 when it is missing.
  - [`mask(slot: Int, wins: List<Win>, w: Int, h: Int): Int`](../app/src/main/java/com/gradeit/engine/Pipeline.kt#L80): Polygons and drawn curves become a small picture, one colour channel each, softened like the other windows.
  - [`full(t: Tex)`](../app/src/main/java/com/gradeit/engine/Pipeline.kt#L95): Size of the whole picture, also while only a strip of it is made.
  - [`cst(p: Prog, c: Cst)`](../app/src/main/java/com/gradeit/engine/Pipeline.kt#L98): Hands a colour space transform to the shader.
  - [`blur(t: Tex, sigma: Float): Tex`](../app/src/main/java/com/gradeit/engine/Pipeline.kt#L105): Blurred copy; [sigma] in pixels of [t]. Large blurs run on a smaller copy, which looks the same and is much faster.
  - [`key(n: Node, v: FloatArray, src: Tex, slot: Int, ms: Long): Tex?`](../app/src/main/java/com/gradeit/engine/Pipeline.kt#L114): Selection of a node, or null when it works on everything.
  - [`blank(): Int`](../app/src/main/java/com/gradeit/engine/Pipeline.kt#L127): An empty picture, for steps that aren't used.
  - [`blankLut(): Int`](../app/src/main/java/com/gradeit/engine/Pipeline.kt#L130): An empty LUT, for nodes without one.
  - [`working(i: Input): Curve`](../app/src/main/java/com/gradeit/engine/Pipeline.kt#L133): The curve the nodes see, which decides how much the signal changes per stop.
  - [`perStop(c: Curve): Float`](../app/src/main/java/com/gradeit/engine/Pipeline.kt#L135): How much the signal changes when the light doubles; 0 for normal pictures.
  - [`input(f: Frame, i: Input, w: Int, h: Int): Tex`](../app/src/main/java/com/gradeit/engine/Pipeline.kt#L138): First step: the clip as the nodes get it, w × h.
  - [`nodes(src: Tex, g: Grade, i: Input, ms: Long, number: Int, show: Int = -1, into: Int = -1): Pair<Tex, Tex?>`](../app/src/main/java/com/gradeit/engine/Pipeline.kt#L151): All nodes, following their connections (see Graph.kt). Returns the graded picture and, when asked for, the selection of node [show]. With [into], only the picture that goes into that node is made. The caller gives both back to [pool].
    - [`raw(n: Node): Boolean`](../app/src/main/java/com/gradeit/engine/Pipeline.kt#L159): Whether a node is only used as an upper layer: then its picture stays unmixed, and its selection is applied when the layers are put together.
    - [`two(a: Tex, b: Tex, c: Tex, how: Int, mix: Int = 0, inv: Boolean = false): Tex`](../app/src/main/java/com/gradeit/engine/Pipeline.kt#L161): Draws two pictures into a new one: 1 parallel, 2 layer, 3 to 5 keys (see [KeyMix]), 6 the selection of a node together with the key it gets.
    - [`gather(n: Node): Tex`](../app/src/main/java/com/gradeit/engine/Pipeline.kt#L163): The picture that goes into a node; in a mixer, all of them put together.
  - [`finish(pic: Tex, before: Tex?, key: Tex?, i: Input, look: Look2, fbo: Int, w: Int, h: Int, flip: Boolean, ref: Tex? = null)`](../app/src/main/java/com/gradeit/engine/Pipeline.kt#L194): Draws the finished picture into the target that is bound as [fbo].
  - [`render(f: Frame, g: Grade, i: Input, look: Look2, workW: Int, workH: Int, fbo: Int, w: Int, h: Int, flip: Boolean)`](../app/src/main/java/com/gradeit/engine/Pipeline.kt#L208): Everything at once: from the source to the target.
  - [`strip(f: Frame, g: Grade, i: Input, w: Int, h: Int, from: Int, n: Int, out: Tex, dither: Float)`](../app/src/main/java/com/gradeit/engine/Pipeline.kt#L214): Rows [from] to [from] + [n] of a picture of w × h, into [out] (w × n). Made with a margin above and below, so blurs have no seams.
  - [`read(t: Tex): ByteBuffer`](../app/src/main/java/com/gradeit/engine/Pipeline.kt#L221): Reads a target back. Row 0 is the top of the picture.
  - [`bake(g: Grade, i: Input, n: Int, ms: Long = 0): FloatArray`](../app/src/main/java/com/gradeit/engine/Pipeline.kt#L227): The whole grade as a LUT with [n] points per side: every colour once through the pipeline. Windows, blur, grain and other effects that depend on the place in the picture can't be part of a LUT and are left out.
  - [`close()`](../app/src/main/java/com/gradeit/engine/Pipeline.kt#L237): Frees everything on the chip.
    - [`path(win: Win, w: Float, h: Float): Path`](../app/src/main/java/com/gradeit/engine/Pipeline.kt#L244): Outline of a drawn window in a picture of w × h pixels.

## Stage.kt

- [`class Stage(private val ctx: Context, private val l: Listener)`](../app/src/main/java/com/gradeit/engine/Stage.kt#L27): The live preview. Owns the graphics thread, shows a photo or plays a video through the [Pipeline], and hands small copies of the result to the scopes. The screen thread only leaves copies of the settings here ([show]); drawing happens on the graphics thread, at most once per change, so dragging a wheel never waits for the picture.
  - [`interface Listener`](../app/src/main/java/com/gradeit/engine/Stage.kt#L29): What the editor is told.
    - [`onScope(px: IntArray, w: Int, h: Int)`](../app/src/main/java/com/gradeit/engine/Stage.kt#L31): A small copy of the finished picture, for the scopes: ARGB.
    - [`onSpeed(ms: Float, w: Int, h: Int)`](../app/src/main/java/com/gradeit/engine/Stage.kt#L34): How long a picture took and at which size it was made.
  - [`run(f: () -> Unit)`](../app/src/main/java/com/gradeit/engine/Stage.kt#L52): Runs something on the graphics thread; an error is shown, not fatal.
  - [`ready(): Pipeline`](../app/src/main/java/com/gradeit/engine/Stage.kt#L54): Makes the graphics context when it is first needed.
  - [`surface(s: SurfaceTexture?, w: Int, h: Int)`](../app/src/main/java/com/gradeit/engine/Stage.kt#L59): The place on the screen to draw to, or null.
  - [`surfaceGone()`](../app/src/main/java/com/gradeit/engine/Stage.kt#L61): The surface is about to go: waits until nothing draws to it any more.
  - [`show(g: Grade, i: Input, q: Geo, k: Look2 = look)`](../app/src/main/java/com/gradeit/engine/Stage.kt#L64): New settings: draws again as soon as the graphics thread is free, once for several changes in a row.
  - [`show(k: Look2)`](../app/src/main/java/com/gradeit/engine/Stage.kt#L66): Another view of the same picture.
  - [`request()`](../app/src/main/java/com/gradeit/engine/Stage.kt#L69): Asks for one drawing, however many changes there were.
  - [`open(c: Clip, proxy: Uri?)`](../app/src/main/java/com/gradeit/engine/Stage.kt#L72): Opens a clip. [proxy] = smaller stand-in for a video, used only for looking.
  - [`tex(): Int`](../app/src/main/java/com/gradeit/engine/Stage.kt#L79): A new texture.
  - [`upload(p: Light)`](../app/src/main/java/com/gradeit/engine/Stage.kt#L81): Puts a developed RAW photo on the graphics chip.
  - [`opened(w: Int, h: Int)`](../app/src/main/java/com/gradeit/engine/Stage.kt#L83): The first picture is there.
  - [`openVideo(c: Clip, uri: Uri, my: Int)`](../app/src/main/java/com/gradeit/engine/Stage.kt#L86): Starts the player that puts video frames into a texture.
  - [`closeSource()`](../app/src/main/java/com/gradeit/engine/Stage.kt#L99): Frees everything of the last clip.
  - [`seek(ms: Long)`](../app/src/main/java/com/gradeit/engine/Stage.kt#L105): Goes to a moment.
  - [`seekNow(ms: Long)`](../app/src/main/java/com/gradeit/engine/Stage.kt#L107): Tells the player; answers come in setOnSeekCompleteListener.
  - [`play(on: Boolean)`](../app/src/main/java/com/gradeit/engine/Stage.kt#L109): Plays or stops.
  - [`frame()`](../app/src/main/java/com/gradeit/engine/Stage.kt#L111): A new video frame has arrived.
  - [`workSize(w: Int, h: Int): Pair<Int, Int>`](../app/src/main/java/com/gradeit/engine/Stage.kt#L117): Size the nodes work at: as large as the preview needs, times the chosen quality.
  - [`source(): Frame?`](../app/src/main/java/com/gradeit/engine/Stage.kt#L120): The present picture with its turning and cropping.
  - [`draw()`](../app/src/main/java/com/gradeit/engine/Stage.kt#L127): Draws the picture and, not too often, the scopes.
  - [`adapt(ms: Float)`](../app/src/main/java/com/gradeit/engine/Stage.kt#L137): Automatic quality: smaller when frames come too late, larger again when there is time to spare.
  - [`scope(p: Pipeline, pic: Tex, i: Input, f: Frame)`](../app/src/main/java/com/gradeit/engine/Stage.kt#L140): The finished picture, small, without view aids, as numbers.
  - [`sample(node: Int, side: Int = 160, done: (Sample) -> Unit)`](../app/src/main/java/com/gradeit/engine/Stage.kt#L144): The picture as node [node] receives it, small, as numbers; the answer comes on the screen thread.
  - [`pick(x: Float, y: Float, node: Int, done: (FloatArray) -> Unit)`](../app/src/main/java/com/gradeit/engine/Stage.kt#L148): Colour around a point (0..1) as node [node] receives it.
  - [`snapshot(side: Int, graded: Boolean = true, done: (Bitmap) -> Unit)`](../app/src/main/java/com/gradeit/engine/Stage.kt#L151): The graded picture as a bitmap at most [side] long, for thumbnails, stills and matching.
  - [`reference(b: Bitmap?)`](../app/src/main/java/com/gradeit/engine/Stage.kt#L154): Picture of another clip to compare with, or null.
  - [`small(g: Grade, side: Int, done: (Bitmap) -> Unit)`](../app/src/main/java/com/gradeit/engine/Stage.kt#L156): The present picture with another grade, small: for choosing looks and LUTs.
  - [`withPipe(f: (Pipeline) -> Unit)`](../app/src/main/java/com/gradeit/engine/Stage.kt#L158): Runs something that needs the pipeline, on the graphics thread.
  - [`position()`](../app/src/main/java/com/gradeit/engine/Stage.kt#L161): The present moment in ms.
  - [`close()`](../app/src/main/java/com/gradeit/engine/Stage.kt#L163): Ends the thread and frees everything.
- [`object Shots`](../app/src/main/java/com/gradeit/engine/Stage.kt#L169): Graded pictures as bitmaps.
  - [`make(p: Pipeline, f: Frame, g: Grade, i: Input, side: Int): Bitmap`](../app/src/main/java/com/gradeit/engine/Stage.kt#L171): Draws a frame and reads it back as a bitmap.

## Gl.kt

- [`spare()`](../app/src/main/java/com/gradeit/engine/Gl.kt#L15): Filling a texture binds it to the place that is active, and would push out another one that is already set up for the shader. So all filling is done in a place no shader uses. (Up to version 0.3 the first picture after a change of a curve could be drawn with the wrong table.)
- [`class Prog(vert: String, frag: String, val name: String)`](../app/src/main/java/com/gradeit/engine/Gl.kt#L18): A compiled shader pair with its uniforms, looked up by name once.
  - [`use()`](../app/src/main/java/com/gradeit/engine/Gl.kt#L27): Makes this program the active one.
  - [`i(n: String, v: Int)`](../app/src/main/java/com/gradeit/engine/Gl.kt#L30): Sets a whole number of the shader.
  - [`f(n: String, v: Float)`](../app/src/main/java/com/gradeit/engine/Gl.kt#L32): Sets a number of the shader.
  - [`f(n: String, a: Float, b: Float)`](../app/src/main/java/com/gradeit/engine/Gl.kt#L34): Sets two numbers.
  - [`f(n: String, a: Float, b: Float, c: Float)`](../app/src/main/java/com/gradeit/engine/Gl.kt#L36): Sets three numbers.
  - [`f(n: String, a: Float, b: Float, c: Float, d: Float)`](../app/src/main/java/com/gradeit/engine/Gl.kt#L38): Sets four numbers.
  - [`tex(n: String, u: Int, t: Int, target: Int = GL_TEXTURE_2D)`](../app/src/main/java/com/gradeit/engine/Gl.kt#L40): Binds a texture to unit [u] for sampler [n].
- [`class Tex(val w: Int, val h: Int, val format: Int = GL_RGBA16F, target: Boolean = true)`](../app/src/main/java/com/gradeit/engine/Gl.kt#L44): A texture that can also be drawn into. 16-bit floats keep values above white and below black.
  - [`free()`](../app/src/main/java/com/gradeit/engine/Gl.kt#L53): Gives the memory back.
    - [`half(v: FloatArray): ByteBuffer`](../app/src/main/java/com/gradeit/engine/Gl.kt#L57): Numbers to 16-bit floats, which every ES 3 chip can filter.
    - [`external(): Int`](../app/src/main/java/com/gradeit/engine/Gl.kt#L59): The texture video frames arrive in.
- [`class Pool`](../app/src/main/java/com/gradeit/engine/Gl.kt#L65): Reuses targets of the same size, so nothing is allocated while a video plays.
  - [`get(w: Int, h: Int, format: Int = GL_RGBA16F): Tex`](../app/src/main/java/com/gradeit/engine/Gl.kt#L68): A picture of this size, used before or new.
  - [`give(t: Tex?)`](../app/src/main/java/com/gradeit/engine/Gl.kt#L70): Gives a picture back for the next use.
  - [`trim(w: Int, h: Int)`](../app/src/main/java/com/gradeit/engine/Gl.kt#L72): Throws away what isn't in use, for example after the preview changed its size.
  - [`clear()`](../app/src/main/java/com/gradeit/engine/Gl.kt#L74): Frees all of them.

## Egl.kt

- [`class Egl(ten: Boolean = false, share: EGLContext = EGL14.EGL_NO_CONTEXT)`](../app/src/main/java/com/gradeit/engine/Egl.kt#L12): An OpenGL ES 3 context without a screen, plus the surfaces it draws to: the preview or a video encoder. [ten] = 10 bits per colour.
  - [`window(s: Surface, hdr: Int = 0): EGLSurface`](../app/src/main/java/com/gradeit/engine/Egl.kt#L24): A target on a screen surface or encoder. [hdr] = 0 normal, 1 HLG, 2 PQ: tells the receiver what the numbers mean, where the phone knows how to.
  - [`plain(s: Surface): EGLSurface`](../app/src/main/java/com/gradeit/engine/Egl.kt#L29): The same without saying what the numbers mean.
  - [`use(s: EGLSurface)`](../app/src/main/java/com/gradeit/engine/Egl.kt#L31): Draws to this target from now on.
  - [`idle()`](../app/src/main/java/com/gradeit/engine/Egl.kt#L33): Keeps the context alive without a surface.
  - [`time(s: EGLSurface, ns: Long)`](../app/src/main/java/com/gradeit/engine/Egl.kt#L35): Time stamp of the next frame, for encoders.
  - [`show(s: EGLSurface)`](../app/src/main/java/com/gradeit/engine/Egl.kt#L37): Shows what was drawn, or hands it to the encoder.
  - [`drop(s: EGLSurface)`](../app/src/main/java/com/gradeit/engine/Egl.kt#L39): Gives a target up.
  - [`close()`](../app/src/main/java/com/gradeit/engine/Egl.kt#L41): Ends the context.

## ScopeData.kt

- [`class Scope(val label: String, val hint: String)`](../app/src/main/java/com/gradeit/engine/ScopeData.kt#L8): The measuring pictures.
- [`object ScopeMath`](../app/src/main/java/com/gradeit/engine/ScopeData.kt#L19): Counts of a scope as a picture of [w] × [h] points, ready to be drawn.
  - [`heat(n: Int, gain: Float)`](../app/src/main/java/com/gradeit/engine/ScopeData.kt#L21): Brightness of a dot that was hit [n] times.
  - [`make(kind: Scope, px: IntArray, w0: Int, h0: Int, w: Int, h: Int, zoom: Int = 1): IntArray`](../app/src/main/java/com/gradeit/engine/ScopeData.kt#L24): [px] = ARGB sample of w0 × h0. [zoom] = 2 magnifies the middle of the vectorscope.
  - [`cie(x: Double, y: Double, w: Int, h: Int): Pair<Int, Int>`](../app/src/main/java/com/gradeit/engine/ScopeData.kt#L47): Place of a chromaticity in the CIE picture.

## Auto.kt

- [`class Sample(val rgb: FloatArray, val w: Int, val h: Int)`](../app/src/main/java/com/gradeit/engine/Auto.kt#L9): A small sample of a picture as a node receives it: red, green, blue one after the other, w × h.
- [`object Auto`](../app/src/main/java/com/gradeit/engine/Auto.kt#L12): Automatic corrections: they only move the ordinary controls, so everything stays visible and can be changed.
  - [`parts(s: Sample, c: Int): FloatArray`](../app/src/main/java/com/gradeit/engine/Auto.kt#L14): All values of one colour, sorted.
  - [`at(a: FloatArray, q: Float)`](../app/src/main/java/com/gradeit/engine/Auto.kt#L16): The value below which the share [q] lies.
  - [`looksLog(s: Sample): Boolean`](../app/src/main/java/com/gradeit/engine/Auto.kt#L19): Whether a picture looks like untreated log: no real black, no real white, weak colours. Fog looks the same, so it is only a hint.
  - [`ends(i: Input, lut: CubeLut?): Pair<Float, Float>`](../app/src/main/java/com/gradeit/engine/Auto.kt#L25): Which values in the nodes become a good black and a good white in the finished picture. For log clips that are transformed last, this is far from 0 and 1: in Apple Log, screen white already lies near 0.75, and stretching the picture to 1 would burn it out.
  - [`balance(s: Sample, n: Node, dark: Float = .02f, bright: Float = .93f)`](../app/src/main/java/com/gradeit/engine/Auto.kt#L33): Black, white and a neutral middle: lift, gain and gamma from the darkest, brightest and middle values.
  - [`white(p: FloatArray, n: Node, log: Boolean)`](../app/src/main/java/com/gradeit/engine/Auto.kt#L45): Makes [p] (a point that should be grey) grey with temperature and tint.
  - [`match(s: Sample, ref: Sample, n: Node)`](../app/src/main/java/com/gradeit/engine/Auto.kt#L49): Brightness, contrast and colours of [s] brought towards those of [ref].

## Looks.kt

- [`object Looks`](../app/src/main/java/com/gradeit/engine/Looks.kt#L4): Ready-made looks: one node each, made only of ordinary controls, so everything can be seen and changed. Gentle enough for log and normal pictures.
  - [`node(name: String, vararg v: Pair<P, Float>, more: Node.() -> Unit = {})`](../app/src/main/java/com/gradeit/engine/Looks.kt#L6): A node from a list of values.

## Tracking.kt

- [`class Tracking(private val ctx: Context, private val clip: Clip, private val win: Win, private val fromMs: Long, private val back: Boolean)`](../app/src/main/java/com/gradeit/engine/Tracking.kt#L24): Follows what lies inside a power window through a video. Every frame is made small and grey; about sixty points inside the window are searched in the next frame, and the shift, size and turn that most of them agree on moves the window.
  - [`start(progress: (Float) -> Unit, done: (String?) -> Unit)`](../app/src/main/java/com/gradeit/engine/Tracking.kt#L27): Starts on its own thread; [done] gets null or what went wrong.
  - [`run(progress: (Float) -> Unit)`](../app/src/main/java/com/gradeit/engine/Tracking.kt#L30): Goes from frame to frame and adds up the movement.
  - [`lerpOrZero(ms: Long)`](../app/src/main/java/com/gradeit/engine/Tracking.kt#L36): Where an earlier track has left the window.
  - [`class Pose(val x: Float, val y: Float, val s: Float, val r: Float)`](../app/src/main/java/com/gradeit/engine/Tracking.kt#L38): Position, size and turning.
  - [`current(p: Pose): Win`](../app/src/main/java/com/gradeit/engine/Tracking.kt#L40): The window at a position.
    - [`move(a: Grey, b: Grey, w: Win): FloatArray?`](../app/src/main/java/com/gradeit/engine/Tracking.kt#L44): Shift x, y (shares of width and height), size factor, turn in degrees between two frames; null when too few points agree.
    - [`similar(l: List<FloatArray>): FloatArray`](../app/src/main/java/com/gradeit/engine/Tracking.kt#L59): Shift, size and turn that fit the point pairs best (least squares).
    - [`flow(a: Grey, b: Grey, x: Float, y: Float, gx: Float, gy: Float): FloatArray?`](../app/src/main/java/com/gradeit/engine/Tracking.kt#L61): Lucas and Kanade: where the 11 × 11 pixels around (x, y) of [a] lie in [b], starting from a guess.
- [`class Grey(val w: Int, val h: Int, val v: FloatArray)`](../app/src/main/java/com/gradeit/engine/Tracking.kt#L68): A small grey picture, 0..1.
  - [`at(x: Float, y: Float): Float`](../app/src/main/java/com/gradeit/engine/Tracking.kt#L70): Brightness between four points.
  - [`half(): Grey`](../app/src/main/java/com/gradeit/engine/Tracking.kt#L72): The picture at half size.
- [`class FrameWalker(private val ctx: Context, private val c: Clip)`](../app/src/main/java/com/gradeit/engine/Tracking.kt#L75): Goes through a video frame by frame without the screen, forwards or backwards, and hands out small grey pictures.
  - [`walk(fromMs: Long, back: Boolean, cancel: Cancel, f: (Grey, Long) -> Boolean)`](../app/src/main/java/com/gradeit/engine/Tracking.kt#L77): [f] gets the picture and its time in ms; false stops.

## Par.kt

- [`object Par`](../app/src/main/java/com/gradeit/engine/Par.kt#L15): Splits pixel work over all processor cores. `Par.rows(height) { from, to -> … }` runs the block for slices of rows and returns when every row is done. The calling thread works too and never waits for a helper that hasn't started, so calls may be nested or come from several threads at once without locking up. Slices must not write to the same array elements.
  - [`rows(count: Int, minRows: Int = 8, f: (Int, Int) -> Unit)`](../app/src/main/java/com/gradeit/engine/Par.kt#L20): Splits [count] rows over all processor cores and waits until they are done. Small jobs stay on the calling thread.

# Colour (colour/)

## Transform.kt

- [`class Curve(val label: String, val kind: Int, vararg k: Double)`](../app/src/main/java/com/gradeit/colour/Transform.kt#L21): A transfer curve: how a camera or screen writes light as numbers from 0 to 1. All camera logs have the same shape, so one formula with different constants covers them: above [cut] a logarithm, below it a short toe that is a straight line, a square root or a cube root. The same formula runs in the shader (cst.glsl); decode and encode here are used for tests and for finding the slope of a log.
  - [`decode(v: Double): Double`](../app/src/main/java/com/gradeit/colour/Transform.kt#L50): Written value to light; 0.18 is middle grey, 1 a white sheet of paper (HLG and PQ: scaled the same way).
  - [`encode(x: Double): Double`](../app/src/main/java/com/gradeit/colour/Transform.kt#L59): Light to written value; the reverse of [decode].
- [`class Gamut(val label: String, vararg val xy: Double)`](../app/src/main/java/com/gradeit/colour/Transform.kt#L85): The colours a camera or screen can write: where its red, green and blue lie (CIE xy). White is D65 for all of them.
  - [`to(o: Gamut): DoubleArray`](../app/src/main/java/com/gradeit/colour/Transform.kt#L100): Matrix from this gamut to another one.
- [`object Mat`](../app/src/main/java/com/gradeit/colour/Transform.kt#L105): 3 × 3 matrices, row by row.
  - [`mul(a: DoubleArray, b: DoubleArray)`](../app/src/main/java/com/gradeit/colour/Transform.kt#L107): Two matrices after each other.
  - [`inv(m: DoubleArray): DoubleArray`](../app/src/main/java/com/gradeit/colour/Transform.kt#L109): The matrix that undoes another.
- [`class Source(val label: String, val curve: Curve, val gamut: Gamut)`](../app/src/main/java/com/gradeit/colour/Transform.kt#L115): What a clip was recorded as. The first ones are phones.
- [`class Target(val label: String, val curve: Curve, val gamut: Gamut, val hdr: Boolean = false)`](../app/src/main/java/com/gradeit/colour/Transform.kt#L136): What the finished picture is made for.
- [`class Cst(val inCurve: Curve, val outCurve: Curve, val matrix: DoubleArray, /** 0 none, 1 for normal screens, 2 HLG, 3 PQ */ val tone: Int, val exposure: Double = 1.0)`](../app/src/main/java/com/gradeit/colour/Transform.kt#L142): Everything the shader needs to turn one kind of picture into another.
    - [`of(s: Source, t: Target, exposure: Double = 1.0, tone: Boolean = true)`](../app/src/main/java/com/gradeit/colour/Transform.kt#L145): From the clip's own encoding to the target.
    - [`rawToLog(exposure: Double)`](../app/src/main/java/com/gradeit/colour/Transform.kt#L148): RAW photos are graded as a log picture, like video: light to DaVinci Intermediate, still in Rec.2020.

## Luts.kt

- [`class CubeLut(val name: String, val n: Int, val data: FloatArray)`](../app/src/main/java/com/gradeit/colour/Luts.kt#L14): A 3D colour lookup table. Imported files of other kinds are turned into one (see read). Values are 0..1 RGB, red changing fastest.
  - [`apply(rgb: FloatArray)`](../app/src/main/java/com/gradeit/colour/Luts.kt#L17): Trilinear lookup; rgb in/out 0..1.
  - [`resized(max: Int): CubeLut`](../app/src/main/java/com/gradeit/colour/Luts.kt#L34): A copy at most [max] points per side (the live preview packs the table into one texture).
    - [`read(name: String, bytes: ByteArray): CubeLut`](../app/src/main/java/com/gradeit/colour/Luts.kt#L52): Reads a LUT of any common kind and turns it into a 3D table: 3D .cube of any size, 1D .cube (tone curves), 1D + 3D .cube, .3dl, and HaldCLUT pictures (PNG, JPG). Throws with a readable message when it isn't a LUT.
    - [`parse(name: String, text: String): CubeLut`](../app/src/main/java/com/gradeit/colour/Luts.kt#L61): .cube text, with a 1D table, a 3D table or both (the 1D one comes first).
    - [`threeDl(name: String, text: String): CubeLut`](../app/src/main/java/com/gradeit/colour/Luts.kt#L92): .3dl: a line of input steps, then whole numbers with blue changing fastest.
    - [`hald(name: String, bytes: ByteArray): CubeLut`](../app/src/main/java/com/gradeit/colour/Luts.kt#L103): HaldCLUT: a square picture holding every colour in a row, as used by RawTherapee, darktable and G'MIC.
- [`object Luts`](../app/src/main/java/com/gradeit/colour/Luts.kt#L121): The person's LUT collection, kept inside the app as .cube files, in folders by "/" in the name.
  - [`dir(ctx: Context)`](../app/src/main/java/com/gradeit/colour/Luts.kt#L124): Folder of the imported LUTs.
  - [`names(ctx: Context): List<String>`](../app/src/main/java/com/gradeit/colour/Luts.kt#L126): Their names in order.
  - [`load(ctx: Context, name: String): CubeLut?`](../app/src/main/java/com/gradeit/colour/Luts.kt#L128): A LUT by name, null when it is missing or damaged.
  - [`open(ctx: Context, uri: Uri): List<CubeLut>`](../app/src/main/java/com/gradeit/colour/Luts.kt#L130): Reads a picked file: a LUT, or a .zip with LUTs in it. Throws with a readable reason when there is none.
  - [`named(s: String)`](../app/src/main/java/com/gradeit/colour/Luts.kt#L136): A file name as the name of a LUT.
  - [`unzip(b: ByteArray): List<CubeLut>`](../app/src/main/java/com/gradeit/colour/Luts.kt#L138): All .cube and .3dl files of a .zip. At most 200 of them and 40 MB each, so that a damaged file can't fill the memory.
  - [`text(title: String, n: Int, d: FloatArray): String`](../app/src/main/java/com/gradeit/colour/Luts.kt#L142): .cube text of a table; [n] points per side, red changing fastest.
  - [`save(ctx: Context, l: CubeLut)`](../app/src/main/java/com/gradeit/colour/Luts.kt#L145): Keeps a LUT in the app.
  - [`delete(ctx: Context, name: String)`](../app/src/main/java/com/gradeit/colour/Luts.kt#L147): Deletes a LUT.

# Clips and exports (media/)

## Clip.kt

- [`class Geo(var turn: Int = 0, var mirror: Boolean = false, var angle: Float = 0f, var l: Float = 0f, var t: Float = 0f, var r: Float = 1f, var b: Float = 1f)`](../app/src/main/java/com/gradeit/media/Clip.kt#L10): Turning, mirroring, straightening and cropping. Crop values are shares of the turned picture.
  - [`toJson()`](../app/src/main/java/com/gradeit/media/Clip.kt#L13): As text for the file.
  - [`size(w: Int, h: Int): Pair<Int, Int>`](../app/src/main/java/com/gradeit/media/Clip.kt#L15): Size of the result for a picture of w × h.
  - [`matrix(w: Int, h: Int): FloatArray`](../app/src/main/java/com/gradeit/media/Clip.kt#L17): Matrix from the result (0..1, y down) to the upright source (0..1, y down).
- [`class Clip(val id: String, val uri: Uri, val name: String, val video: Boolean, val raw: Boolean, var w: Int, var h: Int, val us: Long, val fps: Float, val tenBit: Boolean,  …`](../app/src/main/java/com/gradeit/media/Clip.kt#L28): A photo or video in the library, with everything done to it. The file itself is never changed.
  - [`toJson()`](../app/src/main/java/com/gradeit/media/Clip.kt#L38): As text for the file.
    - [`open(ctx: Context, u: Uri): Clip`](../app/src/main/java/com/gradeit/media/Clip.kt#L45): Looks at a picked file. Slow; throws with a readable reason.
- [`object Library`](../app/src/main/java/com/gradeit/media/Clip.kt#L56): All clips and saved looks, in files inside the app. Written to a new file first, so nothing is lost when the phone dies while saving.
  - [`safe(f: File, text: String)`](../app/src/main/java/com/gradeit/media/Clip.kt#L59): Writes under another name first and keeps the last good copy, so a crash can't destroy the list.
  - [`load(f: File): String?`](../app/src/main/java/com/gradeit/media/Clip.kt#L61): Reads the file, or the last good copy if it is damaged.
  - [`file(ctx: Context)`](../app/src/main/java/com/gradeit/media/Clip.kt#L63): Where the list of clips is.
  - [`all(ctx: Context): ArrayList<Clip>`](../app/src/main/java/com/gradeit/media/Clip.kt#L65): All clips, read once.
  - [`save(ctx: Context)`](../app/src/main/java/com/gradeit/media/Clip.kt#L67): Writes the list.
  - [`find(ctx: Context, id: String?)`](../app/src/main/java/com/gradeit/media/Clip.kt#L69): The clip with this id.
  - [`remove(ctx: Context, c: Clip)`](../app/src/main/java/com/gradeit/media/Clip.kt#L71): Takes a clip out, with its small picture and proxy.
  - [`class Still(val name: String, val grade: Grade)`](../app/src/main/java/com/gradeit/media/Clip.kt#L75): A saved look.
  - [`looks(ctx: Context)`](../app/src/main/java/com/gradeit/media/Clip.kt#L77): Where the saved looks are.
  - [`stills(ctx: Context): List<Still>`](../app/src/main/java/com/gradeit/media/Clip.kt#L79): All saved looks.
  - [`put(ctx: Context, name: String, g: Grade?)`](../app/src/main/java/com/gradeit/media/Clip.kt#L81): Saves a look, or deletes it when [g] is null.

## Media.kt

- [`class VideoInfo(val w: Int, val h: Int, val turn: Int, val us: Long, val fps: Float, val mime: String, val tenBit: Boolean, val transfer: Int, val hasAudio: Boolean)`](../app/src/main/java/com/gradeit/media/Media.kt#L15): Facts about a video, read from its file.
- [`object Media`](../app/src/main/java/com/gradeit/media/Media.kt#L22): Reading files the person has picked.
  - [`name(ctx: Context, u: Uri): String?`](../app/src/main/java/com/gradeit/media/Media.kt#L24): Name of a file.
  - [`mime(ctx: Context, u: Uri): String`](../app/src/main/java/com/gradeit/media/Media.kt#L26): Kind of a file.
  - [`isRaw(name: String, mime: String)`](../app/src/main/java/com/gradeit/media/Media.kt#L29): Whether this may be a RAW file.
  - [`video(ctx: Context, u: Uri): VideoInfo`](../app/src/main/java/com/gradeit/media/Media.kt#L32): Size, length, codec and colour of a video. Throws when Android can't read it.
  - [`guess(name: String, raw: Boolean, v: VideoInfo?): Source`](../app/src/main/java/com/gradeit/media/Media.kt#L48): What the clip probably is, from its file and name. The person can change it.
  - [`wide(ctx: Context, u: Uri): Boolean`](../app/src/main/java/com/gradeit/media/Media.kt#L55): Whether a photo holds more colours than sRGB; it is then read as Display P3 (see [photo]).
  - [`photo(ctx: Context, u: Uri, maxSide: Int): Bitmap`](../app/src/main/java/com/gradeit/media/Media.kt#L58): A photo upright, at most [maxSide] long, in sRGB or Display P3.
  - [`photoSize(ctx: Context, u: Uri): Pair<Int, Int>`](../app/src/main/java/com/gradeit/media/Media.kt#L62): Upright size of a photo.

## Mattes.kt

- [`object Mattes`](../app/src/main/java/com/gradeit/media/Mattes.kt#L10): Mattes: black and white pictures that say where a node works. Kept as small grey pictures in the app, so the original isn't needed any more.
  - [`dir(ctx: Context)`](../app/src/main/java/com/gradeit/media/Mattes.kt#L12): Where they are.
  - [`add(ctx: Context, u: Uri): String`](../app/src/main/java/com/gradeit/media/Mattes.kt#L14): Brings a picture in and returns its file name. Transparent parts count as black.
  - [`load(ctx: Context, name: String): Bitmap?`](../app/src/main/java/com/gradeit/media/Mattes.kt#L20): The picture, or null when it is missing.

## Exporter.kt

- [`class VCodec(val label: String, val mime: String, val ten: Boolean = false)`](../app/src/main/java/com/gradeit/media/Exporter.kt#L29): Video formats offered.
- [`class PFormat(val label: String, val ext: String, val mime: String)`](../app/src/main/java/com/gradeit/media/Exporter.kt#L31): Photo formats offered.
- [`class Spec(var codec: VCodec = VCodec.H264, /** Shorter side in pixels */ var short: Int = 0, var fps: Float = 0f, /** Mbit/s */ var mbit: Float = 0f, var quality: Int = 1, …`](../app/src/main/java/com/gradeit/media/Exporter.kt#L34): Everything the export window decides. 0 = as the original or automatic.
- [`class Cancel`](../app/src/main/java/com/gradeit/media/Exporter.kt#L39): Stops a running export.
- [`object Exporter`](../app/src/main/java/com/gradeit/media/Exporter.kt#L45): Writes graded files. Videos run decoder → graphics chip → encoder without touching the processor's memory; sound is copied unchanged when the MP4 can hold it and turned into AAC otherwise. Slow: call off the screen thread.
  - [`encoder(c: VCodec, w: Int, h: Int): MediaCodecInfo?`](../app/src/main/java/com/gradeit/media/Exporter.kt#L47): The encoder that will be used, or null when the phone has none for this. Hardware first.
  - [`videoSize(c: Clip, s: Spec): Pair<Int, Int>`](../app/src/main/java/com/gradeit/media/Exporter.kt#L51): Size of the finished video: even numbers, never larger than asked.
  - [`mbit(w: Int, h: Int, fps: Float, s: Spec): Float`](../app/src/main/java/com/gradeit/media/Exporter.kt#L54): Bit rate for size, frame rate, format and quality.
  - [`run(ctx: Context, c: Clip, s: Spec, cancel: Cancel, progress: (Float) -> Unit): List<Uri>`](../app/src/main/java/com/gradeit/media/Exporter.kt#L57): Exports one clip. [progress] 0..1. Returns the files.
  - [`lut(ctx: Context, c: Clip, n: Int): FloatArray`](../app/src/main/java/com/gradeit/media/Exporter.kt#L67): The grade of a clip as a table, for .cube files.
  - [`photo(ctx: Context, c: Clip, s: Spec, base: String, out: Output, progress: (Float) -> Unit): Uri`](../app/src/main/java/com/gradeit/media/Exporter.kt#L72): Writes a photo, or one frame of a video, in strips.
  - [`frameAt(ctx: Context, c: Clip, ms: Long): Bitmap`](../app/src/main/java/com/gradeit/media/Exporter.kt#L94): Moment of a video that is saved as a photo, in ms. Set by the editor.
  - [`decoder(f: MediaFormat, to: Surface): MediaCodec`](../app/src/main/java/com/gradeit/media/Exporter.kt#L97): A running decoder that puts its frames on [to].
  - [`grab(ctx: Context, c: Clip, ms: Long, p: Pipeline): Tex`](../app/src/main/java/com/gradeit/media/Exporter.kt#L103): One frame of a video in full quality, upright, as a texture. The decoder's own frame is used, as in the preview; Android's ready-made way to get a frame would change the colours of HDR and log videos.
  - [`copyExif(ctx: Context, from: Uri, to: Uri)`](../app/src/main/java/com/gradeit/media/Exporter.kt#L116): Date, camera and place of the original photo go into the new file.
  - [`class Strips(val p: Pipeline, val f: Frame, val g: Grade, val i: Input, val w: Int, val h: Int, val ten: Boolean)`](../app/src/main/java/com/gradeit/media/Exporter.kt#L122): Renders a large picture strip by strip and hands out its rows.
    - [`load(y: Int)`](../app/src/main/java/com/gradeit/media/Exporter.kt#L125): Whole picture in one go when it fits; otherwise [f] is shown through a window and the shaders are told where they are.
  - [`video(ctx: Context, c: Clip, uri: Uri, s: Spec, mux: () -> MediaMuxer, cancel: Cancel, progress: (Float) -> Unit)`](../app/src/main/java/com/gradeit/media/Exporter.kt#L138): Decodes [uri], grades every frame and encodes it. Also makes proxies: then [c] has no grade and [s] asks for a small file.
  - [`hdr10(): ByteBuffer`](../app/src/main/java/com/gradeit/media/Exporter.kt#L175): HDR10 facts: Rec.2020 colours, 1000 nits.
- [`class Sound private constructor(private val ex: MediaExtractor, private val fd: android.os.ParcelFileDescriptor, private val from: Long, private val to: Long, val format: M …`](../app/src/main/java/com/gradeit/media/Exporter.kt#L179): The sound track of an export, as AAC packets in time order.
  - [`until(us: Long, out: (ByteBuffer, MediaCodec.BufferInfo) -> Unit)`](../app/src/main/java/com/gradeit/media/Exporter.kt#L182): Hands out everything up to [us].
  - [`close()`](../app/src/main/java/com/gradeit/media/Exporter.kt#L186): Frees the decoders.
    - [`toAac(ex: MediaExtractor, f: MediaFormat, from: Long, to: Long): Pair<MediaFormat, ArrayDeque<Pair<ByteArray, Long>>>`](../app/src/main/java/com/gradeit/media/Exporter.kt#L195): Other sound (PCM from cameras, Opus …) → AAC. Kept in memory: about 2 MB per minute.
- [`object Proxy`](../app/src/main/java/com/gradeit/media/Exporter.kt#L219): Proxies: small stand-ins for large videos, made once. Every frame is a key frame, so jumping to any moment is instant; the colours (log included) are the original's. They are only for looking: exports always use the original.
  - [`file(ctx: Context, c: Clip)`](../app/src/main/java/com/gradeit/media/Exporter.kt#L221): Where the proxy of a clip is.
  - [`uri(ctx: Context, c: Clip): Uri?`](../app/src/main/java/com/gradeit/media/Exporter.kt#L223): The finished proxy, or null.
  - [`make(ctx: Context, c: Clip, short: Int, cancel: Cancel, progress: (Float) -> Unit)`](../app/src/main/java/com/gradeit/media/Exporter.kt#L225): 720 lines are enough for a phone screen.
  - [`encoder10(short: Int, c: Clip): Boolean`](../app/src/main/java/com/gradeit/media/Exporter.kt#L230): Whether the phone can write 10-bit proxies.
  - [`size(ctx: Context): Long`](../app/src/main/java/com/gradeit/media/Exporter.kt#L232): Bytes used by all proxies.
  - [`clear(ctx: Context)`](../app/src/main/java/com/gradeit/media/Exporter.kt#L234): Deletes all proxies.

## ExportService.kt

- [`class Job(val clip: Clip, val spec: Spec, val proxy: Boolean)`](../app/src/main/java/com/gradeit/media/ExportService.kt#L18): One entry of the queue: an export, or a proxy when [proxy] is set.
- [`class ExportService : Service()`](../app/src/main/java/com/gradeit/media/ExportService.kt#L21): The export queue. Runs as a service with a notification, so exports go on while other apps are open or the screen is off.
  - [`onTimeout(startId: Int, type: Int)`](../app/src/main/java/com/gradeit/media/ExportService.kt#L38): Android 15 and later allow six hours a day in the background; then everything has to end at once.
  - [`work(j: Job, n: NotificationManager)`](../app/src/main/java/com/gradeit/media/ExportService.kt#L40): Does one job of the queue.
  - [`open()`](../app/src/main/java/com/gradeit/media/ExportService.kt#L48): What a tap on the notification opens.
  - [`note(t: String, p: Float): Notification`](../app/src/main/java/com/gradeit/media/ExportService.kt#L50): The notification with its progress.
    - [`add(ctx: Context, l: List<Clip>, s: Spec, proxy: Boolean = false)`](../app/src/main/java/com/gradeit/media/ExportService.kt#L59): Adds work. The clip is copied, so later changes don't touch a waiting export.

## Thumbs.kt

- [`object Thumbs`](../app/src/main/java/com/gradeit/media/Thumbs.kt#L12): Small pictures for the library: made once, replaced by the graded picture when the editor is closed.
  - [`file(ctx: Context, c: Clip)`](../app/src/main/java/com/gradeit/media/Thumbs.kt#L15): Where the small picture of a clip is.
  - [`save(ctx: Context, c: Clip, b: Bitmap)`](../app/src/main/java/com/gradeit/media/Thumbs.kt#L17): Keeps the graded picture from the editor.
  - [`get(ctx: Context, c: Clip, done: (Bitmap?) -> Unit): Bitmap?`](../app/src/main/java/com/gradeit/media/Thumbs.kt#L19): The picture at once if it is known, otherwise later through [done] on a background thread.
  - [`make(ctx: Context, c: Clip): Bitmap?`](../app/src/main/java/com/gradeit/media/Thumbs.kt#L22): Makes one from the original.

# Files (files/)

## RawPhoto.kt

- [`class Light(val w: Int, val h: Int, val px: ShortArray)`](../app/src/main/java/com/gradeit/files/RawPhoto.kt#L15): A picture made of light: linear Rec.2020, middle grey at 0.18, four 16-bit floats per pixel, upright.
- [`class RawPhoto private constructor(private val ch: FileChannel)`](../app/src/main/java/com/gradeit/files/RawPhoto.kt#L21): Reads DNG photos: Bayer data and finished RGB ("linear DNG", as Expert RAW and ProRAW use), plain, packed with lossless JPEG or deflate, in strips or tiles, 8 to 16 bits. What other makers write (CR3, NEF, ARW …) is closed; for those Android's own preview is used instead.
  - [`bytes(off: Long, n: Int): ByteBuffer`](../app/src/main/java/com/gradeit/files/RawPhoto.kt#L32): Reads a part of the file.
  - [`ifd(off: Long): Map<Int, Tag>`](../app/src/main/java/com/gradeit/files/RawPhoto.kt#L34): Reads a directory: field number → content.
  - [`samples(spp: Int): ShortArray`](../app/src/main/java/com/gradeit/files/RawPhoto.kt#L50): All samples as 16-bit values, [spp] per pixel.
  - [`class Shade(val rows: Int, val cols: Int, val v: FloatArray)`](../app/src/main/java/com/gradeit/files/RawPhoto.kt#L72): Lens shading tables (GainMap in OpcodeList2), one per Bayer position.
  - [`shading(): Array<Shade?>`](../app/src/main/java/com/gradeit/files/RawPhoto.kt#L75): Reads the lens shading tables.
  - [`matrix(neutral: DoubleArray): DoubleArray`](../app/src/main/java/com/gradeit/files/RawPhoto.kt#L80): Camera colours after white balance → linear Rec.2020, from the matrices in the file.
  - [`light(maxSide: Int): Light`](../app/src/main/java/com/gradeit/files/RawPhoto.kt#L93): Develops the photo. [maxSide] limits the longer side; half size and smaller are made from averaged pixels, which is fast and clean.
    - [`v(x: Int, y: Int): Float`](../app/src/main/java/com/gradeit/files/RawPhoto.kt#L113): One sensor value, ready for colour.
  - [`demosaic(v: (Int, Int) -> Float, cfa: IntArray, x0: Int, y0: Int, ow: Int, oh: Int, put: (Int, Int, Float, Float, Float) -> Unit)`](../app/src/main/java/com/gradeit/files/RawPhoto.kt#L120): Fills in the two missing colours of every pixel with the 5 × 5 filters of Malvar, He and Cutler, then calms coloured specks.
    - [`open(ctx: Context, uri: Uri, f: (RawPhoto) -> T): T`](../app/src/main/java/com/gradeit/files/RawPhoto.kt#L141): Runs [f] with an opened DNG.

## Ljpg.kt

- [`class Ljpg(private val d: ByteArray, private val from: Int, private val end: Int)`](../app/src/main/java/com/gradeit/files/Ljpg.kt#L4): Reads lossless JPEG (ITU T.81, process 14), the packing used inside most DNG files: 1 to 4 components, all seven predictors, 2 to 16 bits.
  - [`u16(i: Int)`](../app/src/main/java/com/gradeit/files/Ljpg.kt#L9): A 16-bit number of the header.
  - [`min(a: Int, b: Int)`](../app/src/main/java/com/gradeit/files/Ljpg.kt#L28): The smaller of two.
  - [`fill()`](../app/src/main/java/com/gradeit/files/Ljpg.kt#L32): Fetches more bits; a stuffed zero after FF is dropped.
  - [`diff(t: ShortArray): Int`](../app/src/main/java/com/gradeit/files/Ljpg.kt#L34): Reads one difference.
  - [`decode(): ShortArray`](../app/src/main/java/com/gradeit/files/Ljpg.kt#L37): All values, row by row, components side by side: w · comps values per row.

## Tiff.kt

- [`object Tiff`](../app/src/main/java/com/gradeit/files/Tiff.kt#L8): Writes 16-bit RGB TIFF files, plain, for further editing on a computer.
  - [`write(o: OutputStream, w: Int, h: Int, row: (Int, ShortArray) -> Unit)`](../app/src/main/java/com/gradeit/files/Tiff.kt#L10): [row] fills one line: three 16-bit values per pixel.

## Output.kt

- [`class Output(private val ctx: Context, private val prefs: Prefs)`](../app/src/main/java/com/gradeit/files/Output.kt#L11): Where finished files go: the folder the person has chosen, or Pictures and Movies / GradeIt. A file that fails is removed again.
  - [`file(name: String, mime: String, write: (ParcelFileDescriptor) -> T): Pair<Uri, T>`](../app/src/main/java/com/gradeit/files/Output.kt#L13): Creates [name] and lets [write] fill it.
  - [`label(): String`](../app/src/main/java/com/gradeit/files/Output.kt#L25): The folder in words.

# More

## Mark.kt

- [`class Mark(val n: Int, val r: Float, val g: Float, val b: Float)`](../app/src/main/java/com/gradeit/engine/Mark.kt#L7): A point chosen on the picture, as the graphs see it: its number and its colour (red, green, blue 0..1) at this moment.
- [`object Marks`](../app/src/main/java/com/gradeit/engine/Mark.kt#L10): Drawing and reading of the chosen points, the same everywhere so a point is recognised by its colour and number.
  - [`ring(c: Canvas, x: Float, y: Float, n: Int, r: Float)`](../app/src/main/java/com/gradeit/engine/Mark.kt#L17): A ring around a place, with the point's number beside it. [r] = radius in pixels.
  - [`read(n: Int, at: FloatArray, px: IntArray, w: Int, h: Int): Mark`](../app/src/main/java/com/gradeit/engine/Mark.kt#L23): Mean colour of the 3 × 3 pixels around a point of a small ARGB copy of the picture.
  - [`read(n: Int, at: FloatArray, s: Sample): Mark`](../app/src/main/java/com/gradeit/engine/Mark.kt#L29): The same for the numbers a node receives.

## Resolve.kt

- [`object Resolve`](../app/src/main/java/com/gradeit/media/Resolve.kt#L16): A package for DaVinci Resolve on a computer: the original clips, one 33-point LUT per clip holding its grade, a timeline (FCPXML) and a Lua script that builds the project. Resolve's own project files (.drp) have no published format, so the project is made inside Resolve instead. Lua, not Python, because the free Resolve stopped running Python scripts in 21.1.
  - [`class Item(val clip: Clip, val media: String, val lut: String, val rate: Pair<Long, Long>, val first: Long, val frames: Long)`](../app/src/main/java/com/gradeit/media/Resolve.kt#L18): A clip as it appears in the package.
  - [`run(ctx: Context, clips: List<Clip>, out: Output, cancel: Cancel, progress: (Float) -> Unit): Uri`](../app/src/main/java/com/gradeit/media/Resolve.kt#L21): Writes the package for [clips] into one .zip and returns it.
  - [`safe(s: String)`](../app/src/main/java/com/gradeit/media/Resolve.kt#L53): Only characters that are safe in file names on every computer and in the script.
  - [`rate(fps: Float): Pair<Long, Long>`](../app/src/main/java/com/gradeit/media/Resolve.kt#L56): Frame rate as frames per seconds: 29.97 becomes 30000/1001.
  - [`fcpxml(title: String, items: List<Item>): String`](../app/src/main/java/com/gradeit/media/Resolve.kt#L60)
  - [`lua(title: String, items: List<Item>): String`](../app/src/main/java/com/gradeit/media/Resolve.kt#L79)
  - [`readme(items: List<Item>): String`](../app/src/main/java/com/gradeit/media/Resolve.kt#L172)
