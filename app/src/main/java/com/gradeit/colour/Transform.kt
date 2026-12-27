package com.gradeit

import kotlin.math.abs
import kotlin.math.cbrt
import kotlin.math.exp
import kotlin.math.ln
import kotlin.math.log10
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.sign
import kotlin.math.sqrt

/**
 * A transfer curve: how a camera or screen writes light as numbers from 0 to 1.
 *
 * All camera logs have the same shape, so one formula with different constants covers them: above [cut] a logarithm, below it a short toe
 * that is a straight line, a square root or a cube root. The same formula runs in the shader (cst.glsl); decode and encode here are used for
 * tests and for finding the slope of a log.
 */
enum class Curve(val label: String, val kind: Int, vararg k: Double) {
    // kind 1 = log: a, b, c, d of  v = c · log2(a · x + b) + d;  cut (as v), toe kind (0 line, 1 square, 2 cube), e, f
    LINEAR("Linear", 0),
    SRGB("sRGB", 2),
    G24("Gamma 2.4", 3, 2.4), G22("Gamma 2.2", 3, 2.2), G26("Gamma 2.6", 3, 2.6),
    HLG("HLG", 4), PQ("PQ (ST 2084)", 5),
    APPLE_LOG("Apple Log", 1, 1.0, 0.00964052, 0.08550479, 0.69336945, 47.28711236 * (0.01 + 0.05641088) * (0.01 + 0.05641088), 1.0, 1 / 47.28711236, -0.05641088),
    O_LOG("OPPO O-Log", 1, 1.0, 0.019, 0.139 * LN2, 0.614, 0.0, 0.0, 1.0, 0.0),
    O_LOG2("OPPO O-Log2", 1, 1.0, 0.00964052, 0.08550479, 0.69336945, 47.28711236 * (0.006 + 0.05641088) * (0.006 + 0.05641088), 1.0, 1 / 47.28711236, -0.05641088),
    MI_LOG("Xiaomi Mi-Log", 1, 1.0, 0.01384578, 0.09271529, 0.67291850, 18.10531998 * (0.01974185 + 0.09023729) * (0.01974185 + 0.09023729), 1.0, 1 / 18.10531998, -0.09023729),
    S_LOG3("Sony S-Log3", 1, 1 / 0.19, 0.01 / 0.19, 261.5 / 1023 / LB10, 420.0 / 1023, 171.2102946929 / 1023, 0.0, 0.01125 * 1023 / (171.2102946929 - 95), 95.0 / 1023),
    V_LOG("Panasonic V-Log", 1, 1.0, 0.00873, 0.241514 / LB10, 0.598206, 0.181, 0.0, 1 / 5.6, 0.125),
    C_LOG2("Canon Log 2", 1, 87.099375 / 0.9, 1.0, 0.24136077 / LB10, 0.092864125, 0.092864125, 0.0, 0.9 / (87.099375 * 0.24136077 / 2.302585093), 0.092864125),
    C_LOG3("Canon Log 3", 1, 14.98325 / 0.9, 1.0, 0.36726845 / LB10, 0.12240537, 0.15277891, 0.0, 0.9 / 1.9754798, 0.12512219),
    LOGC3("ARRI LogC3 (EI 800)", 1, 5.555556, 0.052272, 0.247190 / LB10, 0.385537, 5.367655 * 0.010591 + 0.092809, 0.0, 1 / 5.367655, 0.092809),
    LOGC4("ARRI LogC4", 1, C4A, 64.0, (928.0 / 1023) / 14, 95.0 / 1023 - 6 * (928.0 / 1023) / 14, 0.0, 0.0, C4S, -C4T / C4S),
    N_LOG("Nikon N-Log", 1, 1.0, 0.0, 150.0 / 1023 * LN2, 619.0 / 1023, 452.0 / 1023, 2.0, 1023.0 / 650, 0.0075),
    F_LOG("Fujifilm F-Log", 1, 0.555556, 0.009468, 0.344676 / LB10, 0.790453, 0.100537775223865, 0.0, 1 / 8.735631, 0.092864),
    F_LOG2("Fujifilm F-Log2", 1, 5.555556, 0.064829, 0.245281 / LB10, 0.384316, 0.100686685370811, 0.0, 1 / 8.799461, 0.092864),
    D_LOG("DJI D-Log", 1, 0.9892, 0.0108, 1 / 3.89616 / LB10, 2.27752 / 3.89616, 0.14, 0.0, 1 / 6.025, 0.0929),
    LOG3G10("RED Log3G10", 1, 155.975327, 155.975327 * 0.01 + 1, 0.224282 / LB10, 0.0, 0.0, 0.0, 1 / 15.1927, 0.01 * 15.1927),
    BMD5("Blackmagic Film Gen 5", 1, 1.0, 0.005494072432257808, 0.08692876065491224 * LN2, 0.5300133392291939, 8.283605932402494 * 0.005 + 0.09246575342465753, 0.0, 1 / 8.283605932402494, 0.09246575342465753),
    DI("DaVinci Intermediate", 1, 1.0, 0.0075, 0.07329248, 7 * 0.07329248, 0.02740668, 0.0, 1 / 10.44426855, 0.0);

    val k = DoubleArray(8) { k.getOrElse(it) { 0.0 } }
    /** Camera log: the picture looks flat until it is transformed. */
    val isLog: Boolean get() = kind == 1

    /** Written value to light; 0.18 is middle grey, 1 a white sheet of paper (HLG and PQ: scaled the same way). */
    fun decode(v: Double): Double = when (kind) {
        0 -> v
        1 -> if (v >= k[4]) (2.0.pow((v - k[3]) / k[2]) - k[1]) / k[0] else when (k[5].toInt()) { 0 -> (v - k[7]) * k[6]; 1 -> k[7] + sqrt(max(0.0, v) * k[6]); else -> (v * k[6]).pow(3) - k[7] }
        2 -> { val a = abs(v); sign(v) * if (a <= 0.04045) a / 12.92 else ((a + 0.055) / 1.055).pow(2.4) }
        3 -> sign(v) * abs(v).pow(k[0])
        4 -> (if (v <= 0.5) v * v / 3 else (exp((v - HC) / HA) + HB) / 12) / HLG_GREY
        else -> { val p = max(v, 0.0).pow(1 / P2); (max(p - Q1, 0.0) / (Q2 - Q3 * p)).pow(1 / P1) * 10000 / PQ_NITS }
    }
    /** Light to written value; the reverse of [decode]. */
    fun encode(x: Double): Double = when (kind) {
        0 -> x
        1 -> { val low = decode(k[4]); if (x >= low && k[0] * x + k[1] > 0) k[2] * ln(k[0] * x + k[1]) / LN2 + k[3] else when (k[5].toInt()) { 0 -> x / k[6] + k[7]; 1 -> max(0.0, x - k[7]).pow(2) / k[6]; else -> cbrt(x + k[7]) / k[6] } }
        2 -> { val a = abs(x); sign(x) * if (a <= 0.0031308) 12.92 * a else 1.055 * a.pow(1 / 2.4) - 0.055 }
        3 -> sign(x) * abs(x).pow(1 / k[0])
        4 -> { val e = max(0.0, x * HLG_GREY); if (e <= 1.0 / 12) sqrt(3 * e) else HA * ln(12 * e - HB) + HC }
        else -> { val y = max(0.0, x * PQ_NITS / 10000).pow(P1); ((Q1 + Q2 * y) / (1 + Q3 * y)).pow(P2) }
    }

    companion object {
        /** Curves a clip can come in. */
        val INPUTS = values().filter { it != LINEAR && it != G26 }
        const val HA = 0.17883277; const val HB = 0.28466892; const val HC = 0.55991073
        const val P1 = 0.1593017578125; const val P2 = 78.84375; const val Q1 = 0.8359375; const val Q2 = 18.8515625; const val Q3 = 18.6875
        /** Where middle grey goes: 38 % of an HLG signal and 26 nits in PQ, the levels of ITU-R BT.2408. */
        const val HLG_GREY = 0.38 * 0.38 / 3 / 0.18; const val PQ_NITS = 26 / 0.18
    }
}
private const val LN2 = 0.6931471805599453
/** log2 of 10. */
private const val LB10 = 3.321928094887362
private const val C4A = (262144.0 - 16) / 117.45
private val C4S = (7 * LN2 * 2.0.pow(7 - 14 * 95.0 / 928)) / (C4A * (928.0 / 1023))
private val C4T = (2.0.pow(14 * (-95.0 / 928) + 6) - 64) / C4A

/** The colours a camera or screen can write: where its red, green and blue lie (CIE xy). White is D65 for all of them. */
enum class Gamut(val label: String, vararg val xy: Double) {
    REC709("Rec.709 / sRGB", .64, .33, .30, .60, .15, .06), P3("P3 (D65)", .68, .32, .265, .69, .15, .06), REC2020("Rec.2020", .708, .292, .17, .797, .131, .046),
    ADOBE("Adobe RGB", .64, .33, .21, .71, .15, .06), APPLE_WIDE("Apple Wide Gamut", .725, .301, .221, .814, .068, -.076),
    SGAMUT3("S-Gamut3", .73, .28, .14, .855, .10, -.05), SGAMUT3C("S-Gamut3.Cine", .766, .275, .225, .80, .089, -.087), VGAMUT("V-Gamut", .73, .28, .165, .84, .10, -.03),
    CINEMA("Canon Cinema Gamut", .74, .27, .17, 1.14, .08, -.10), AWG3("ARRI Wide Gamut 3", .684, .313, .221, .848, .0861, -.102), AWG4("ARRI Wide Gamut 4", .7347, .2653, .1424, .8576, .0991, -.0308),
    DGAMUT("DJI D-Gamut", .71, .31, .21, .88, .09, -.08), FGAMUTC("Fujifilm F-Gamut C", .7347, .2653, .0263, .9737, .1173, -.0224), RWG("REDWideGamutRGB", .780308, .304253, .121595, 1.493994, .095612, -.084589),
    BWG("Blackmagic Wide Gamut", .7177215, .3171181, .228041, .861569, .1005841, -.0820452), DWG("DaVinci Wide Gamut", .80, .313, .1682, .9877, .079, -.1155);

    /** RGB of this gamut to CIE XYZ, row by row. */
    val toXyz: DoubleArray by lazy {
        val m = DoubleArray(9) { i -> val c = i % 3; val x = xy[2 * c]; val y = xy[2 * c + 1]; when (i / 3) { 0 -> x / y; 1 -> 1.0; else -> (1 - x - y) / y } }
        val w = doubleArrayOf(WX / WY, 1.0, (1 - WX - WY) / WY); val v = Mat.inv(m); val s = DoubleArray(3) { r -> (0..2).sumOf { v[r * 3 + it] * w[it] } }
        DoubleArray(9) { m[it] * s[it % 3] }
    }
    /** Matrix from this gamut to another one. */
    fun to(o: Gamut): DoubleArray = if (o == this) doubleArrayOf(1.0, 0.0, 0.0, 0.0, 1.0, 0.0, 0.0, 0.0, 1.0) else Mat.mul(Mat.inv(o.toXyz), toXyz)
    companion object { const val WX = 0.3127; const val WY = 0.3290 }
}

/** 3 × 3 matrices, row by row. */
object Mat {
    /** Two matrices after each other. */
    fun mul(a: DoubleArray, b: DoubleArray) = DoubleArray(9) { k -> (0..2).sumOf { a[k / 3 * 3 + it] * b[it * 3 + k % 3] } }
    /** The matrix that undoes another. */
    fun inv(m: DoubleArray): DoubleArray { val c = { a: Int, b: Int, d: Int, e: Int -> m[a] * m[e] - m[b] * m[d] }
        val x = c(4, 5, 7, 8); val y = c(5, 3, 8, 6); val z = c(3, 4, 6, 7); val d = m[0] * x + m[1] * y + m[2] * z
        return doubleArrayOf(x, c(2, 1, 8, 7), c(1, 2, 4, 5), y, c(0, 2, 6, 8), c(2, 0, 5, 3), z, c(1, 0, 7, 6), c(0, 1, 3, 4)).map { it / d }.toDoubleArray() }
}

/** What a clip was recorded as. The first ones are phones. */
enum class Source(val label: String, val curve: Curve, val gamut: Gamut) {
    SDR("Normal video or photo (Rec.709, sRGB)", Curve.G24, Gamut.REC709),
    P3_PHOTO("Display P3 photo", Curve.SRGB, Gamut.P3),
    APPLE_LOG("Apple Log", Curve.APPLE_LOG, Gamut.REC2020), APPLE_LOG2("Apple Log 2", Curve.APPLE_LOG, Gamut.APPLE_WIDE),
    /** Samsung publishes no formula that could be used here, so its own free LUT does the work (see Input.lut). */
    SAMSUNG_LOG("Samsung Log (needs Samsung's LUT)", Curve.G24, Gamut.REC709),
    O_LOG("OPPO / OnePlus O-Log", Curve.O_LOG, Gamut.REC2020), O_LOG2("OPPO / OnePlus O-Log2", Curve.O_LOG2, Gamut.REC2020), MI_LOG("Xiaomi Mi-Log", Curve.MI_LOG, Gamut.REC2020),
    HLG("HDR: HLG", Curve.HLG, Gamut.REC2020), PQ("HDR: HDR10, HDR10+ (PQ)", Curve.PQ, Gamut.REC2020),
    S_LOG3C("Sony S-Log3, S-Gamut3.Cine", Curve.S_LOG3, Gamut.SGAMUT3C), S_LOG3("Sony S-Log3, S-Gamut3", Curve.S_LOG3, Gamut.SGAMUT3), V_LOG("Panasonic V-Log", Curve.V_LOG, Gamut.VGAMUT),
    C_LOG2("Canon Log 2", Curve.C_LOG2, Gamut.CINEMA), C_LOG3("Canon Log 3", Curve.C_LOG3, Gamut.CINEMA), N_LOG("Nikon N-Log", Curve.N_LOG, Gamut.REC2020),
    F_LOG("Fujifilm F-Log", Curve.F_LOG, Gamut.REC2020), F_LOG2("Fujifilm F-Log2", Curve.F_LOG2, Gamut.REC2020), F_LOG2C("Fujifilm F-Log2 C", Curve.F_LOG2, Gamut.FGAMUTC),
    D_LOG("DJI D-Log", Curve.D_LOG, Gamut.DGAMUT), LOGC3("ARRI LogC3", Curve.LOGC3, Gamut.AWG3), LOGC4("ARRI LogC4", Curve.LOGC4, Gamut.AWG4),
    RED("RED Log3G10", Curve.LOG3G10, Gamut.RWG), BMD("Blackmagic Film Gen 5", Curve.BMD5, Gamut.BWG), DAVINCI("DaVinci Wide Gamut, Intermediate", Curve.DI, Gamut.DWG),
    /** RAW files after reading: light itself, in Rec.2020. */
    RAW("RAW photo", Curve.LINEAR, Gamut.REC2020);

    /** Needs a transform before it looks normal on a screen. */
    val flat: Boolean get() = curve.isLog || curve == Curve.HLG || curve == Curve.PQ || this == RAW || this == SAMSUNG_LOG
}

/** What the finished picture is made for. */
enum class Target(val label: String, val curve: Curve, val gamut: Gamut, val hdr: Boolean = false) {
    REC709("Rec.709, gamma 2.4 (video)", Curve.G24, Gamut.REC709), SRGB("sRGB (photos, web)", Curve.SRGB, Gamut.REC709), P3("Display P3", Curve.SRGB, Gamut.P3),
    HLG("HDR: HLG, Rec.2020", Curve.HLG, Gamut.REC2020, true), PQ("HDR: PQ, Rec.2020, 1000 nits", Curve.PQ, Gamut.REC2020, true)
}

/** Everything the shader needs to turn one kind of picture into another. */
class Cst(val inCurve: Curve, val outCurve: Curve, val matrix: DoubleArray, /** 0 none, 1 for normal screens, 2 HLG, 3 PQ */ val tone: Int, val exposure: Double = 1.0) {
    companion object {
        /** From the clip's own encoding to the target. */
        fun of(s: Source, t: Target, exposure: Double = 1.0, tone: Boolean = true) =
            Cst(s.curve, t.curve, s.gamut.to(t.gamut), if (!tone || !s.flat && !t.hdr) 0 else when (t) { Target.HLG -> 2; Target.PQ -> 3; else -> 1 }, exposure)
        /** RAW photos are graded as a log picture, like video: light to DaVinci Intermediate, still in Rec.2020. */
        fun rawToLog(exposure: Double) = Cst(Curve.LINEAR, Curve.DI, Gamut.REC709.to(Gamut.REC709), 0, exposure)

        /**
         * Tone curve for normal screens: light from 0 to about 16 (6½ stops above grey) fits between 0 and 1, middle grey lands at 0.135 of full light
         * (43 % of the signal), highlights bend gently. y = scale · (x / (x + s))^p
         */
        const val TONE_P = 1.25; val TONE_S: Double; val TONE_K: Double
        init { var lo = 0.01; var hi = 5.0; repeat(60) { val s = (lo + hi) / 2; val y = (0.18 / (0.18 + s)).pow(TONE_P) / (16 / (16 + s)).pow(TONE_P); if (y > 0.135) lo = s else hi = s }; TONE_S = lo; TONE_K = 1 / (16 / (16 + lo)).pow(TONE_P) }
        fun tone(x: Double) = min(1.0, TONE_K * (max(0.0, x) / (max(0.0, x) + TONE_S)).pow(TONE_P))
    }
}
