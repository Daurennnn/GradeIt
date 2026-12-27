package com.gradeit

/** Ready-made looks: one node each, made only of ordinary controls, so everything can be seen and changed. Gentle enough for log and normal pictures. */
object Looks {
    /** A node from a list of values. */
    private fun node(name: String, vararg v: Pair<P, Float>, more: Node.() -> Unit = {}) = Node(name).apply { for ((p, x) in v) this[p] = x; more() }
    val ALL: List<Node> by lazy { listOf(
        node("Clean", P.CONTRAST to 1.1f, P.BOOST to .35f, P.DETAIL to .2f),
        node("Warm film", P.CONTRAST to 1.12f, P.SAT to .92f, P.TEMP to .1f, P.LS_R to -.012f, P.LS_B to .012f, P.LH_R to .015f, P.LH_B to -.02f, P.HALATION to .15f, P.GRAIN to .15f),
        node("Teal orange", P.CONTRAST to 1.08f, P.SAT to 1.06f, P.LS_R to -.03f, P.LS_G to .006f, P.LS_B to .025f, P.LH_R to .025f, P.LH_G to .003f, P.LH_B to -.035f),
        node("Golden", P.TEMP to .22f, P.SAT to 1.08f, P.GLOW to .18f, P.LH_R to .015f, P.LH_B to -.02f),
        node("Bleach", P.SAT to .45f, P.CONTRAST to 1.35f, P.DETAIL to .15f),
        node("Faded", P.SAT to .82f) { curves[Cv.Y.ordinal].addAll(listOf(floatArrayOf(0f, .07f), floatArrayOf(.25f, .275f), floatArrayOf(.75f, .74f), floatArrayOf(1f, .95f))) },
        node("Night", P.EXPOSURE to -.7f, P.TEMP to -.28f, P.SAT to .75f, P.VIG to -.3f),
        node("Mono", P.MONO to 1f, P.MIX_RR to .4f, P.MIX_RG to .45f, P.MIX_RB to .15f, P.CONTRAST to 1.18f, P.GRAIN to .2f)
    ) }
}
