package com.gradeit

import android.content.Context
import android.graphics.*
import android.graphics.drawable.Drawable
import android.view.HapticFeedbackConstants
import android.view.View
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

// Look and feel shared by all screens: theme, menus, dialogs, short messages. Taken from PhotoCam Ultra, so both apps feel the same.

/** Screen units (dp) to pixels. */
fun Context.dp(v: Float): Float = v * resources.displayMetrics.density
/** Screen units (dp) to pixels. */
fun View.dp(v: Float): Float = context.dp(v)

/** All vibration goes through here (Settings → Vibration). */
object Haptics { @JvmStatic var on = true }
/** A short vibration, unless it is switched off. */
fun View.buzz(c: Int): Boolean = if (Haptics.on) performHapticFeedback(c) else false

/** Shortens text with "…" to fit a width. */
fun fitText(t: String, p: Paint, maxW: Float): String {
    if (maxW <= 0f) return ""
    if (p.measureText(t) <= maxW) return t
    var e = t.length; while (e > 1 && p.measureText(t, 0, e) + p.measureText("…") > maxW) e--
    return t.substring(0, e).trimEnd() + "…"
}

/** Gentle press feedback: scales the view down a little while pressed. */
fun View.squishy(scale: Float = 0.92f) {
    val sla = android.animation.StateListAnimator()
    /** Shrinks or grows the button smoothly. */
    fun anim(s: Float, d: Long) = android.animation.ObjectAnimator.ofPropertyValuesHolder(this,
        android.animation.PropertyValuesHolder.ofFloat(View.SCALE_X, s),
        android.animation.PropertyValuesHolder.ofFloat(View.SCALE_Y, s)).setDuration(d)
    sla.addState(intArrayOf(android.R.attr.state_pressed), anim(scale, 70))
    sla.addState(intArrayOf(), anim(1f, 140))
    stateListAnimator = sla
}

/** One row of a themed menu. sub = a small side menu that opens next to this row. */
class Mi(val text: String, val selected: Boolean = false, val sub: List<Mi>? = null,
         val divider: Boolean = false, val color: Int? = null, val help: String? = null, val onPick: (() -> Unit)? = null)

/** "●  Name" with the dot and the text in [color] (theme colour picker). */
fun colorDotText(name: String, color: Int, dotSize: Float = 1.25f): CharSequence = android.text.SpannableStringBuilder().apply {
    append("●"); setSpan(android.text.style.RelativeSizeSpan(dotSize), 0, 1, 0)
    append("  ").append(name)
    setSpan(android.text.style.ForegroundColorSpan(color), 0, length, 0)
}

/** App accent colour (settings → Theme colour). Read once per screen; screens recreate when it changes. */
object Theme {
    val NAMES = listOf("Amber", "White", "Red", "Orange", "Green", "Teal", "Blue", "Violet", "Pink")
    val COLORS = intArrayOf(0xFFFFD54F.toInt(), 0xFFF5F5F5.toInt(), 0xFFFF5252.toInt(), 0xFFFF9E40.toInt(), 0xFF69F0AE.toInt(),
        0xFF4DD0E1.toInt(), 0xFF64B5F6.toInt(), 0xFFB39DDB.toInt(), 0xFFF48FB1.toInt())
    @JvmStatic var accent = COLORS[0]
    val CORNER_NAMES = listOf("Rounded", "Slightly rounded", "Straight")
    private val CORNER_F = floatArrayOf(1f, 0.4f, 0f)
    /** Style used until another one is picked: straight. */
    const val CORNER_DEFAULT = 2
    /** Corner style factor: 1 rounded, 0.4 slightly rounded, 0 straight. */
    @JvmStatic var corner = CORNER_F[CORNER_DEFAULT]
    /** Goes up when colour or corners have changed, so that open screens know they have to be built again. */
    var stamp = 0; private set
    /** Reads colour and corners from the settings. */
    fun load(ctx: Context) {
        val sp = settingsFile(ctx); val a = accent; val c = corner
        accent = COLORS.getOrElse(sp.getInt("themeColor", 0)) { COLORS[0] }
        corner = CORNER_F.getOrElse(sp.getInt("corners", CORNER_DEFAULT)) { CORNER_F[CORNER_DEFAULT] }; if (a != accent || c != corner) stamp++
    }
    /** How far on-screen text is turned to stay upright with the phone: 0, 90, 180 or 270 (camera screen). */
    @JvmStatic var uiRot = 0; set(v) { if (field != v) { field = v; rotListeners.toList().forEach { it(v) } } }
    /** Open menus etc. that turn live with the phone. */
    val rotListeners = java.util.concurrent.CopyOnWriteArrayList<(Int) -> Unit>()
    /** A corner radius after the corner style. */
    fun r(px: Float) = px * corner
    /** Colour between two colours. */
    private fun mix(a: Int, b: Int, t: Float): Int {
        fun ch(s: Int) = (((a shr s) and 255) * (1 - t) + ((b shr s) and 255) * t).toInt().coerceIn(0, 255)
        return (0xFF shl 24) or (ch(16) shl 16) or (ch(8) shl 8) or ch(0)
    }
    /** Dark surfaces with a hint of the theme colour: cards, menus, dialogs. */
    val surface get() = mix(0xFF121212.toInt(), accent, 0.06f)
    /** A step lighter: chips and values on cards. */
    val surface2 get() = mix(0xFF1E1E1E.toInt(), accent, 0.12f)
    /** Softer accent for secondary labels (wheel titles, notes). */
    val soft get() = mix(0xFFFFFFFF.toInt(), accent, 0.45f)
    /** Same colour with alpha. */
    fun alpha(c: Int, a: Int) = (c and 0x00FFFFFF) or (a shl 24)
    /** Accent with a given alpha (0–255). */
    fun a(alpha: Int) = (accent and 0x00FFFFFF) or (alpha shl 24)
}
val ACCENT: Int get() = Theme.accent

/** Background of menus: colour, border, corners. */
private fun menuCardBase(ctx: Context): android.graphics.drawable.GradientDrawable =
    android.graphics.drawable.GradientDrawable().apply {
        setColor(Theme.surface); cornerRadius = Theme.r(ctx.dp(16f)); setStroke(ctx.dp(1f).toInt(), Theme.a(0x40))
    }
/** Menu card background; with bar = a bold theme-coloured line down the left side. */
private fun menuCard(ctx: Context, bar: Boolean = false): android.graphics.drawable.Drawable {
    val base = menuCardBase(ctx)
    if (!bar) return base
    val line = android.graphics.drawable.GradientDrawable().apply { setColor(Theme.accent); cornerRadius = Theme.r(ctx.dp(2f)) }
    return android.graphics.drawable.LayerDrawable(arrayOf(base, line)).apply {
        setLayerGravity(1, android.view.Gravity.LEFT or android.view.Gravity.FILL_VERTICAL)
        setLayerWidth(1, ctx.dp(4f).toInt())
        val inset = maxOf(ctx.dp(6f), Theme.r(ctx.dp(16f)) * 0.7f).toInt()
        setLayerInset(1, ctx.dp(5f).toInt(), inset, 0, inset)
    }
}


/**
 * Menu in the app's own style: dark rounded card, white rows, the selected row in the accent colour, no bullets.
 * A row with a sub-menu opens it beside the row (straight away if that row is already selected).
 * Both cards live in one full-screen transparent window; tapping outside closes everything.
 */
fun themedMenu(anchor: View, items: List<Mi>, title: String? = null, keepClear: View? = null): android.widget.PopupWindow {
    val ctx = anchor.context
    val root = android.widget.FrameLayout(ctx)
    val pw = android.widget.PopupWindow(root, android.view.ViewGroup.LayoutParams.MATCH_PARENT, android.view.ViewGroup.LayoutParams.MATCH_PARENT, true)
    pw.setBackgroundDrawable(android.graphics.drawable.ColorDrawable(0)); pw.isClippingEnabled = false
    pw.animationStyle = 0
    root.setOnClickListener { pw.dismiss() }
    var rot = Theme.uiRot
    val gap = ctx.dp(6f).toInt(); val edge = ctx.dp(8f).toInt()

    val col = android.widget.LinearLayout(ctx).apply {
        orientation = android.widget.LinearLayout.VERTICAL
        val v = ctx.dp(6f).toInt(); setPadding(0, v, 0, v)
    }
    val card = android.widget.ScrollView(ctx).apply {
        background = menuCard(ctx, bar = true); addView(col); isVerticalScrollBarEnabled = false; elevation = ctx.dp(10f); clipToOutline = true
        isClickable = true
    }
    if (title != null) col.addView(android.widget.TextView(ctx).apply {
        text = title.uppercase(); textSize = Tok.CAPTION; letterSpacing = 0.12f; setTextColor(0x99FFFFFF.toInt())
        setPadding(ctx.dp(20f).toInt(), ctx.dp(8f).toInt(), ctx.dp(20f).toInt(), ctx.dp(6f).toInt())
    })
    // Card and side menu sit side by side in one box: the side menu always to the right of the card,
    // its top never above the card's top.
    val box = android.widget.LinearLayout(ctx).apply { orientation = android.widget.LinearLayout.HORIZONTAL; clipChildren = false; clipToPadding = false }
    var subCard: View? = null
    var boxX = 0; var boxY = 0; var cardW = 0; var cardH = 0
    val rows = ArrayList<android.widget.TextView>()
    var placeFn: () -> Unit = {}

    /** Opens a submenu to the right of its row. */
    fun openSub(row: View, sub: List<Mi>) {
        subCard?.let { box.removeView(it) }
        val sc = android.widget.LinearLayout(ctx).apply {
            orientation = android.widget.LinearLayout.VERTICAL; background = menuCard(ctx, bar = true); elevation = ctx.dp(14f); clipToOutline = true
            val v = ctx.dp(6f).toInt(); setPadding(0, v, 0, v); isClickable = true
        }
        sub.forEachIndexed { n, m ->
            if (m.divider || n == 1 && splitFirst(sub)) sc.addView(divider(ctx), dividerLp(ctx))
            sc.addView(menuRow(ctx, m).apply { minWidth = ctx.dp(120f).toInt(); setOnClickListener { pw.dismiss(); m.onPick?.invoke() } })
        }
        sc.measure(View.MeasureSpec.UNSPECIFIED, View.MeasureSpec.UNSPECIFIED)
        val top = (row.top - card.scrollY - ctx.dp(6f).toInt()).coerceAtLeast(0)
        val lp = android.widget.LinearLayout.LayoutParams(sc.measuredWidth, sc.measuredHeight).apply { topMargin = top }
        // Always to the right of the card. The card moves left to make room; if both together are wider than the screen, they overlap a little.
        val over = if (rot % 180 != 0) 0 else cardW + gap + sc.measuredWidth - (root.width - 2 * edge)
        lp.leftMargin = gap - over.coerceAtLeast(0); box.addView(sc, lp)
        val before = boxX
        subCard = sc
        placeFn()
        if (rot == 0 && box.visibility == View.VISIBLE && before != boxX) { box.translationX = (before - boxX).toFloat(); box.animate().translationX(0f).setDuration(140).start() }
    }
    items.forEachIndexed { n, m ->
        if (m.divider || n == 1 && splitFirst(items)) col.addView(divider(ctx), dividerLp(ctx))
        val tv = menuRow(ctx, m)
        tv.setOnClickListener { v ->
            if (m.sub != null) {
                m.onPick?.invoke()
                rows.forEach { r -> r.setTextColor(Color.WHITE); r.typeface = Typeface.DEFAULT }
                tv.setTextColor(ACCENT); tv.typeface = Typeface.DEFAULT_BOLD
                openSub(v, m.sub)
            } else { pw.dismiss(); m.onPick?.invoke() }
        }
        rows += tv; col.addView(tv)
    }
    box.addView(card)
    root.addView(box, android.widget.FrameLayout.LayoutParams(-2, -2))
    /**
     * Next to the button in any orientation: the turned menu's on-screen rectangle (width and height swap at
     * 90°/270°) goes below the button, or above it when there's no room, kept inside the screen.
     */
    fun place() {
        if (cardW == 0) return
        box.measure(View.MeasureSpec.UNSPECIFIED, View.MeasureSpec.UNSPECIFIED)
        val bw = box.measuredWidth; val bh = box.measuredHeight
        val vw = if (rot % 180 != 0) bh else bw; val vh = if (rot % 180 != 0) bw else bh
        val rootLoc = IntArray(2); root.getLocationOnScreen(rootLoc)
        val a = IntArray(2); anchor.getLocationOnScreen(a)
        val ax = a[0] - rootLoc[0]; val ay = a[1] - rootLoc[1]
        val below = ay + anchor.height + ctx.dp(4f).toInt()
        val vy = if (below + vh <= root.height - edge) below else (ay - ctx.dp(4f).toInt() - vh).coerceAtLeast(edge)
        val vx = (ax + anchor.width / 2 - (if (rot == 0) cardW else vw) / 2).coerceIn(edge, (root.width - vw - edge).coerceAtLeast(edge))
        boxX = vx + vw / 2 - bw / 2; boxY = vy + vh / 2 - bh / 2
        box.rotation = rot.toFloat()
        box.layoutParams = android.widget.FrameLayout.LayoutParams(bw, bh).apply { leftMargin = boxX; topMargin = boxY }
    }
    placeFn = { place() }
    // Turn with the phone while open.
    val onRot: (Int) -> Unit = { r -> root.post { rot = r; place() } }
    Theme.rotListeners.add(onRot)
    pw.setOnDismissListener { Theme.rotListeners.remove(onRot) }
    box.visibility = View.INVISIBLE
    pw.showAtLocation(anchor.rootView, android.view.Gravity.NO_GRAVITY, 0, 0)
    root.post {
        val rootLoc = IntArray(2); root.getLocationOnScreen(rootLoc)
        val maxH = (root.height * (if (rot % 180 != 0) 0.45f else 0.6f)).toInt()
        card.measure(View.MeasureSpec.UNSPECIFIED, View.MeasureSpec.UNSPECIFIED)
        cardH = minOf(card.measuredHeight, maxH); cardW = card.measuredWidth
        // Stay above [keepClear] (the lens numbers): a long list scrolls instead of covering them.
        if (keepClear != null && keepClear.isShown) {
            val k = IntArray(2); keepClear.getLocationOnScreen(k); val a = IntArray(2); anchor.getLocationOnScreen(a)
            val room = k[1] - a[1] - anchor.height - ctx.dp(10f).toInt()
            if (room > ctx.dp(96f)) { if (rot % 180 == 0) cardH = minOf(cardH, room) else cardW = minOf(cardW, room) }
        }
        // Fixed width: rows/dividers are match-parent and would otherwise stretch the card across the screen.
        card.layoutParams = android.widget.LinearLayout.LayoutParams(cardW, cardH)
        place()
        box.visibility = View.VISIBLE
        items.indexOfFirst { it.selected && it.sub != null }.takeIf { it >= 0 }?.let { i ->
            val r = rows[i]; card.postDelayed({ if (pw.isShowing) openSub(r, items[i].sub!!) }, 60)
        }
    }
    return pw
}

/** The neutral choice at the top of a list (off, automatic, standard …) is set apart from the real options by a line. */
private val NEUTRAL = Regex("(off|none|never|auto|automatic|standard|single|timer off|as metered|not? .*)([ –(:].*)?", RegexOption.IGNORE_CASE)
/** Puts a dividing line after a neutral first choice (Off, None, Auto, Standard …). */
private fun splitFirst(items: List<Mi>) = items.size > 2 && NEUTRAL.matches(items[0].text) && !items[1].divider

/** Thin line between menu entries. */
private fun divider(ctx: Context) = View(ctx).apply { setBackgroundColor(Theme.a(0x30)) }
/** Size and margins of that line. */
private fun dividerLp(ctx: Context) = android.widget.LinearLayout.LayoutParams(-1, ctx.dp(1f).toInt()).apply {
    val m = ctx.dp(14f).toInt(); setMargins(m, ctx.dp(4f).toInt(), m, ctx.dp(4f).toInt()) }

/** One line of a menu, with icon, text and mark. */
private fun menuRow(ctx: Context, m: Mi) = android.widget.TextView(ctx).apply {
    text = if (m.color != null) (if (m.selected) android.text.SpannableStringBuilder(colorDotText(m.text, m.color)).append("   ✓") else colorDotText(m.text, m.color))
           else if (m.sub != null) m.text + "  ›" else m.text
    textSize = Tok.ACTION; setTextColor(if (m.color != null) m.color else if (m.selected) ACCENT else Color.WHITE)
    typeface = if (m.selected) Typeface.DEFAULT_BOLD else Typeface.DEFAULT
    minWidth = ctx.dp(150f).toInt(); minHeight = ctx.dp(Tok.TOUCH).toInt(); gravity = android.view.Gravity.CENTER_VERTICAL; isSelected = m.selected; isFocusable = true; foreground = Skin(ctx, Variant.ICON)
    setPadding(ctx.dp(20f).toInt(), ctx.dp(11f).toInt(), ctx.dp(24f).toInt(), ctx.dp(11f).toInt())
    background = android.graphics.drawable.RippleDrawable(android.content.res.ColorStateList.valueOf(Theme.a(0x33)), null,
        android.graphics.drawable.ColorDrawable(Color.WHITE))
    if (m.help != null) {
        setCompoundDrawablesWithIntrinsicBounds(null, null, HelpMark(ctx), null)
        compoundDrawablePadding = ctx.dp(13f).toInt()
        setPadding(ctx.dp(16f).toInt(), ctx.dp(11f).toInt(), ctx.dp(14f).toInt(), ctx.dp(11f).toInt())
    }
    // The question mark has its own touch area at the end of the row.
    if (m.help != null) { var down = false; setOnTouchListener { v, e ->
        val on = e.x > v.width - ctx.dp(46f)
        when (e.actionMasked) {
            android.view.MotionEvent.ACTION_DOWN -> { down = on; on }
            android.view.MotionEvent.ACTION_UP -> { if (down && on) helpDialog(ctx, m.text, m.help); down.also { down = false } }
            else -> down
        } } }
}

/** Simple list in the themed style. checked = the selected row (-1 = none). */
fun dropdown(anchor: View, items: List<String>, checked: Int = -1, title: String? = null, keepClear: View? = null, onPick: (Int) -> Unit) {
    themedMenu(anchor, items.mapIndexed { i, s -> Mi(s, i == checked) { onPick(i) } }, title, keepClear)
}

/** Short message in the app's style: a dark pill with a thin accent edge, near the top. Replaces Android toasts. */
fun android.app.Activity.pill(text: String, long: Boolean = false) {
    val decor = window.decorView as? android.view.ViewGroup ?: return
    (decor.findViewWithTag<View>("gradeit-pill"))?.let { decor.removeView(it) }
    val t = android.widget.TextView(this).apply {
        tag = "gradeit-pill"; this.text = text; textSize = Tok.LABEL; setTextColor(Color.WHITE); gravity = android.view.Gravity.CENTER
        maxWidth = (resources.displayMetrics.widthPixels * 0.86f).toInt()
        background = android.graphics.drawable.GradientDrawable().apply { setColor(Theme.alpha(Theme.surface, 0xF2)); cornerRadius = Theme.r(dp(20f)); setStroke(dp(1f).toInt(), Theme.a(0x66)) }
        setPadding(dp(16f).toInt(), dp(10f).toInt(), dp(16f).toInt(), dp(10f).toInt()); elevation = dp(8f); alpha = 0f; accessibilityLiveRegion = View.ACCESSIBILITY_LIVE_REGION_POLITE
    }
    val turned = Theme.uiRot != 0
    if (turned) t.maxWidth = (resources.displayMetrics.heightPixels * 0.6f).toInt()
    decor.addView(t, if (turned) android.widget.FrameLayout.LayoutParams(-2, -2, android.view.Gravity.CENTER)
        else android.widget.FrameLayout.LayoutParams(-2, -2, android.view.Gravity.TOP or android.view.Gravity.CENTER_HORIZONTAL).apply {
        topMargin = (resources.displayMetrics.heightPixels * 0.2f).toInt() })
    if (turned) t.rotation = Theme.uiRot.toFloat()
    t.animate().alpha(1f).setDuration(140).start()
    t.postDelayed({ t.animate().alpha(0f).setDuration(220).withEndAction { decor.removeView(t) }.start() }, if (long || text.length > 70) 3600L else 2200L)
}

/** Text field styled for the dark dialogs. */
fun themedEdit(ctx: Context, value: String = "", hint: String? = null): UiInput = UiInput(ctx).apply { setText(value); this.hint = hint }

/** Dialog in the app's style: dark rounded card, white title, accent (or red) action and a plain Cancel. */
fun themedDialog(ctx: Context, title: String, message: String? = null, content: View? = null, ok: String = "OK",
                 danger: Boolean = false, cancel: Boolean = true, onOk: () -> Unit) {
    val d = android.app.Dialog(ctx)
    val col = android.widget.LinearLayout(ctx).apply {
        orientation = android.widget.LinearLayout.VERTICAL
        background = android.graphics.drawable.GradientDrawable().apply { setColor(Theme.surface); cornerRadius = Theme.r(ctx.dp(22f)); setStroke(ctx.dp(1f).toInt(), Theme.a(0x40)) }
        val p = ctx.dp(22f).toInt(); setPadding(p, p, p, ctx.dp(10f).toInt())
    }
    col.addView(android.widget.TextView(ctx).apply { text = title; textSize = Tok.TITLE; setTextColor(Color.WHITE); typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL) })
    message?.let { m -> col.addView(android.widget.TextView(ctx).apply { text = m; textSize = Tok.BODY; setTextColor(Tok.MUTED); setPadding(0, ctx.dp(10f).toInt(), 0, 0) }) }
    content?.let { col.addView(it, android.widget.LinearLayout.LayoutParams(-1, if (it is android.widget.ScrollView) 0 else -2, if (it is android.widget.ScrollView) 1f else 0f).apply { topMargin = ctx.dp(12f).toInt() }) }
    val row = android.widget.LinearLayout(ctx).apply { orientation = android.widget.LinearLayout.HORIZONTAL; gravity = android.view.Gravity.END }
    // A text field says below it what is wrong with the text; the window stays open until it is right.
    (content as? UiInput)?.let { f -> val why = android.widget.TextView(ctx).apply { textSize = Tok.CAPTION; setTextColor(Tok.DANGER); visibility = View.GONE; setPadding(0, ctx.dp(Tok.XS).toInt(), 0, 0) }; f.onProblem = { w -> why.text = w ?: ""; why.visibility = if (w == null) View.GONE else View.VISIBLE }; col.addView(why) }
    if (cancel) row.addView(uiButton(ctx, "Cancel", Variant.GHOST) { d.dismiss() }.apply { setTextColor(Tok.TEXT) })
    row.addView(uiButton(ctx, ok, if (danger) Variant.DANGER else Variant.PRIMARY) { if ((content as? UiInput)?.valid() != false) { d.dismiss(); onOk() } }.apply { if (!danger) { val h = ctx.dp(20f).toInt(); setPadding(h, 0, h, 0) } }, android.widget.LinearLayout.LayoutParams(-2, -2).apply { leftMargin = ctx.dp(Tok.XS).toInt() })
    col.addView(row, android.widget.LinearLayout.LayoutParams(-1, -2).apply { topMargin = ctx.dp(10f).toInt() })
    d.requestWindowFeature(android.view.Window.FEATURE_NO_TITLE)
    if (Theme.uiRot != 0) col.rotation = Theme.uiRot.toFloat()
    d.setContentView(col); d.setCanceledOnTouchOutside(true)
    d.window?.setBackgroundDrawable(android.graphics.drawable.ColorDrawable(0))
    d.window?.setLayout((ctx.resources.displayMetrics.widthPixels * 0.88f).toInt(), android.view.ViewGroup.LayoutParams.WRAP_CONTENT)
    d.show()
}

/** Screen header used by every secondary screen: back arrow and title (same as Settings). */
fun android.app.Activity.screenHeader(title: String, sub: String? = null): View {
    val col = android.widget.LinearLayout(this).apply { orientation = android.widget.LinearLayout.VERTICAL; setPadding(dp(4f).toInt(), dp(12f).toInt(), dp(14f).toInt(), dp(6f).toInt()) }
    val bar = android.widget.LinearLayout(this).apply { orientation = android.widget.LinearLayout.HORIZONTAL; gravity = android.view.Gravity.CENTER_VERTICAL }
    bar.addView(android.widget.TextView(this).apply { text = "‹"; textSize = 30f; look(Variant.ICON); contentDescription = "Back"; setOnClickListener { finish() } })
    bar.addView(android.widget.TextView(this).apply { text = title; textSize = Tok.HEADLINE; setTextColor(Color.WHITE); typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL) })
    col.addView(bar)
    sub?.let { s -> col.addView(android.widget.TextView(this).apply { text = s; textSize = Tok.LABEL; setTextColor(Tok.FAINT); setPadding(dp(14f).toInt(), 0, dp(14f).toInt(), dp(4f).toInt()) }) }
    return col
}

/** Explanation window: closes with Okay or a tap anywhere outside it. */
fun helpDialog(ctx: Context, title: String, text: String) {
    val scroll = android.widget.ScrollView(ctx).apply {
        isVerticalScrollBarEnabled = false
        addView(android.widget.TextView(ctx).apply { this.text = text; textSize = Tok.BODY; setTextColor(Tok.MUTED); setLineSpacing(0f, 1.12f) })
    }
    themedDialog(ctx, title, content = scroll, ok = "Okay", cancel = false) {}
}

/** Small round question mark. */
class HelpMark(ctx: Context) : Drawable() {
    private val s = ctx.dp(20f)
    private val ring = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE; strokeWidth = ctx.dp(1.2f); color = 0x80FFFFFF.toInt() }
    private val t = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0xB3FFFFFF.toInt(); textSize = ctx.dp(12f); textAlign = Paint.Align.CENTER; typeface = Typeface.DEFAULT_BOLD }
    override fun getIntrinsicWidth() = s.toInt()
    override fun getIntrinsicHeight() = s.toInt()
    override fun draw(c: Canvas) { val x = bounds.exactCenterX(); val y = bounds.exactCenterY()
        c.drawCircle(x, y, s / 2 - ring.strokeWidth, ring); c.drawText("?", x, y - (t.ascent() + t.descent()) / 2, t) }
    override fun setAlpha(a: Int) {}
    override fun setColorFilter(f: ColorFilter?) {}
    @Deprecated("Deprecated in Java") override fun getOpacity() = PixelFormat.TRANSLUCENT
}

