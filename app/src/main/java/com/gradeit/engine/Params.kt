package com.gradeit

/**
 * Every number a node can have. The order is the order in the shader: the array uP[] holds them all, and [header] writes a name for each one
 * into the shader (P_LIFT_R and so on), so a new control needs one line here and its use in node.glsl.
 * [def] = no effect.
 */
enum class P(val label: String, val min: Float, val max: Float, val def: Float = 0f) {
    // Primaries: wheels and bars. Y moves all three colours together.
    LIFT_R("Lift R", -.5f, .5f), LIFT_G("Lift G", -.5f, .5f), LIFT_B("Lift B", -.5f, .5f), LIFT_Y("Lift", -.5f, .5f),
    GAMMA_R("Gamma R", -.7f, .7f), GAMMA_G("Gamma G", -.7f, .7f), GAMMA_B("Gamma B", -.7f, .7f), GAMMA_Y("Gamma", -.7f, .7f),
    GAIN_R("Gain R", 0f, 3f, 1f), GAIN_G("Gain G", 0f, 3f, 1f), GAIN_B("Gain B", 0f, 3f, 1f), GAIN_Y("Gain", 0f, 3f, 1f),
    OFF_R("Offset R", -.5f, .5f), OFF_G("Offset G", -.5f, .5f), OFF_B("Offset B", -.5f, .5f), OFF_Y("Offset", -.5f, .5f),
    TEMP("Temperature", -1f, 1f), TINT("Tint", -1f, 1f), CONTRAST("Contrast", 0f, 2f, 1f), PIVOT("Pivot", 0f, 1f, .435f),
    DETAIL("Midtone detail", -1f, 1f), BOOST("Colour boost", -1f, 1f), SHADOWS("Shadows", -1f, 1f), HIGHLIGHTS("Highlights", -1f, 1f),
    SAT("Saturation", 0f, 2f, 1f), HUE("Hue", -180f, 180f), LUMMIX("Keep brightness", 0f, 1f, 1f), EXPOSURE("Exposure", -4f, 4f),
    // Log wheels: each one touches only its own range
    LS_R("Shadow R", -.3f, .3f), LS_G("Shadow G", -.3f, .3f), LS_B("Shadow B", -.3f, .3f), LS_Y("Shadow", -.3f, .3f),
    LM_R("Midtone R", -.3f, .3f), LM_G("Midtone G", -.3f, .3f), LM_B("Midtone B", -.3f, .3f), LM_Y("Midtone", -.3f, .3f),
    LH_R("Highlight R", -.3f, .3f), LH_G("Highlight G", -.3f, .3f), LH_B("Highlight B", -.3f, .3f), LH_Y("Highlight", -.3f, .3f),
    LOW_RANGE("Low range", 0f, 1f, .333f), HIGH_RANGE("High range", 0f, 1f, .55f),
    // HDR wheels: six zones measured in stops from middle grey. X and Y = where the ball lies on the wheel.
    BLACK_E("Black", -3f, 3f), BLACK_X("Black x", -1f, 1f), BLACK_Y("Black y", -1f, 1f), BLACK_S("Black saturation", 0f, 2f, 1f),
    DARK_E("Dark", -3f, 3f), DARK_X("Dark x", -1f, 1f), DARK_Y("Dark y", -1f, 1f), DARK_S("Dark saturation", 0f, 2f, 1f),
    SHADOW_E("Shadow", -3f, 3f), SHADOW_X("Shadow x", -1f, 1f), SHADOW_Y("Shadow y", -1f, 1f), SHADOW_S("Shadow saturation", 0f, 2f, 1f),
    LIGHT_E("Light", -3f, 3f), LIGHT_X("Light x", -1f, 1f), LIGHT_Y("Light y", -1f, 1f), LIGHT_S("Light saturation", 0f, 2f, 1f),
    HIGH_E("Highlight", -3f, 3f), HIGH_X("Highlight x", -1f, 1f), HIGH_Y("Highlight y", -1f, 1f), HIGH_S("Highlight saturation", 0f, 2f, 1f),
    SPEC_E("Specular", -3f, 3f), SPEC_X("Specular x", -1f, 1f), SPEC_Y("Specular y", -1f, 1f), SPEC_S("Specular saturation", 0f, 2f, 1f),
    // RGB mixer: how much of each input colour goes into each output colour
    MIX_RR("Red from red", -2f, 2f, 1f), MIX_RG("Red from green", -2f, 2f), MIX_RB("Red from blue", -2f, 2f),
    MIX_GR("Green from red", -2f, 2f), MIX_GG("Green from green", -2f, 2f, 1f), MIX_GB("Green from blue", -2f, 2f),
    MIX_BR("Blue from red", -2f, 2f), MIX_BG("Blue from green", -2f, 2f), MIX_BB("Blue from blue", -2f, 2f, 1f),
    MONO("Black and white", 0f, 1f), MIX_KEEP("Preserve luminance", 0f, 1f),
    // Soft clip
    CLIP_LOW("Low soft clip", 0f, .5f), CLIP_HIGH("High soft clip", 0f, .5f),
    // Qualifier: a selection by hue, saturation and brightness
    Q_ON("Qualifier", 0f, 1f), Q_HUE("Hue centre", 0f, 360f, 30f), Q_HUEW("Hue width", 0f, 360f, 360f), Q_HUES("Hue softness", 0f, 90f, 10f),
    Q_SATL("Saturation low", 0f, 1f), Q_SATH("Saturation high", 0f, 1f, 1f), Q_SATS("Saturation softness", 0f, .5f, .05f),
    Q_LUML("Luminance low", 0f, 1f), Q_LUMH("Luminance high", 0f, 1f, 1f), Q_LUMS("Luminance softness", 0f, .5f, .05f),
    Q_BLACK("Clean black", 0f, 1f), Q_WHITE("Clean white", 0f, 1f), Q_BLUR("Blur radius", 0f, 1f), Q_INV("Invert", 0f, 1f),
    // Blur, sharpen, noise reduction
    BLUR("Blur", 0f, 1f), SHARPEN("Sharpen", 0f, 2f), SHARP_R("Sharpen radius", 0f, 1f, .2f), MIST("Mist", 0f, 1f),
    NR_LUM("Luma noise reduction", 0f, 1f), NR_CHROMA("Chroma noise reduction", 0f, 1f), NR_RADIUS("Noise size", 0f, 1f, .4f),
    // Effects
    GRAIN("Film grain", 0f, 1f), GRAIN_SIZE("Grain size", 0f, 1f, .3f), HALATION("Halation", 0f, 1f), GLOW("Glow", 0f, 1f),
    VIG("Vignette", -1f, 1f), VIG_SIZE("Vignette size", 0f, 1f, .5f), VIG_SOFT("Vignette softness", 0f, 1f, .6f), FRINGE("Colour fringing", -1f, 1f), DEHAZE("Dehaze", -1f, 1f),
    // The LUT and the whole node
    LUT_MIX("LUT strength", 0f, 1f, 1f), KEY_GAIN("Key output", 0f, 1f, 1f);

    companion object {
        val ALL = values()
        /** Names for the shader. */
        fun header() = ALL.joinToString("") { "#define P_${it.name} uP[${it.ordinal}]\n" } + "uniform float uP[${ALL.size}];\n"
    }
}

/** Curves a node can have. Each is a list of points; [flat] = no effect is a line at one half instead of a diagonal. */
enum class Cv(val label: String, val flat: Boolean, val cyclic: Boolean = false) {
    Y("Luma", false), R("Red", false), G("Green", false), B("Blue", false),
    HUE_HUE("Hue vs hue", true, true), HUE_SAT("Hue vs saturation", true, true), HUE_LUM("Hue vs luminance", true, true),
    LUM_SAT("Luminance vs saturation", true), SAT_SAT("Saturation vs saturation", true), SAT_LUM("Saturation vs luminance", true);
    companion object { val ALL = values() }
}

/** What a node is: an ordinary one, a mixer for pictures, a mixer for selections, or a matte (a selection from a picture file). [picture]: gives a picture; [many]: takes several connections. */
enum class Kind(val label: String, val picture: Boolean, val many: Boolean) { NODE("Node", true, false), PARALLEL("Parallel mixer", true, true), LAYER("Layer mixer", true, true), KEYS("Key mixer", false, true), MATTE("Matte", false, false) }

/** How the keys going into a key mixer are put together. */
enum class KeyMix(val label: String) { ADD("Add: selected by any of them"), BOTH("Overlap: selected by all of them"), TAKE("Subtract: the first without the others") }

/** How a new node is added. */
enum class Join(val label: String, val hint: String) {
    SERIAL("Serial", "Works on the result of the node before"),
    PARALLEL("Parallel", "Gets the same picture as the node before; both changes are added together"),
    LAYER("Layer", "Gets the same picture as the node before and lies on top of it, with a blend mode"),
    OUTSIDE("Outside", "Works on everything the node before has not selected")
}

/** Blend modes of a layer node. */
enum class Mix(val label: String) { NORMAL("Normal"), ADD("Add"), SUBTRACT("Subtract"), MULTIPLY("Multiply"), SCREEN("Screen"), OVERLAY("Overlay"), SOFT("Soft light"), DARKEN("Darken"), LIGHTEN("Lighten"), DIFFERENCE("Difference"), COLOR("Colour"), LUMA("Luminosity") }

/** Shape of a power window. */
enum class Shape(val label: String) { CIRCLE("Circle"), BOX("Rectangle"), GRADIENT("Gradient"), POLYGON("Polygon"), CURVE("Curve") }
