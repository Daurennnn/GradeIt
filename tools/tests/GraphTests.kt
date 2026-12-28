import com.gradeit.*
import org.json.JSONObject

/** Checks the connections between nodes without a phone: old grades, adding, cutting, deleting, and that no order of steps damages a tree. */
fun main() {
    var bad = 0; fun check(n: String, a: Any?, b: Any?) { println((if (a == b) "ok   " else "FAIL ") + n + if (a == b) "" else ": $a instead of $b"); if (a != b) bad++ }
    fun Grade.say() = nodes.joinToString(" ") { n -> "${n.id}<${n.src.joinToString("+")}" + (if (n.src.size > 1) (if (n.join == Join.LAYER) "L" else "P") else "") + (if (n.keyFrom > 0) "k${n.keyFrom}" else "") } + " | " + out.src.joinToString("+") + (if (out.src.size > 1) (if (out.join == Join.LAYER) "L" else "P") else "")
    check("a new grade", Grade().say(), "1<0 | 1")
    fun old(vararg j: Join) = Grade(ArrayList(j.map { Node(join = it) })).say()
    check("old row", old(Join.SERIAL, Join.SERIAL, Join.SERIAL), "1<0 2<1 3<2 | 3")
    check("old parallel", old(Join.SERIAL, Join.SERIAL, Join.PARALLEL, Join.SERIAL), "1<0 2<1 3<1 4<2+3P | 4")
    check("old parallel at the end", old(Join.SERIAL, Join.PARALLEL, Join.PARALLEL), "1<0 2<0 3<0 | 1+2+3P")
    check("old layer over parallel", old(Join.SERIAL, Join.PARALLEL, Join.LAYER), "1<0 2<0 3<0 4<1+2P | 4+3L")
    check("old outside", old(Join.SERIAL, Join.OUTSIDE), "1<0 2<1k1 | 2")
    val g = Grade(); val a = g.nodes[0]; val b = Node(); g.addBeside(a, b, Join.PARALLEL); check("beside", g.say(), "1<0 2<0 | 1+2P"); val c = Node(); g.addAfter(b, c); check("behind a branch", g.say(), "1<0 2<0 3<2 | 1+3P"); check("shared picture", g.common(listOf(1, 3)), 0)
    check("circle refused", g.connect(3, b, null), false); check("connect", g.connect(1, c, Join.LAYER), true); check("after it", g.say(), "1<0 2<0 3<2+1L | 1+3P"); check("last line stays", Grade().let { it.cut(1, it.out) }, false)
    g.drop(c); check("delete", g.nodes.size to g.out.src.size, 2 to 2)
    val s = Grade(); val x = s.nodes[0]; val y = Node(); s.addAfter(x, y); s.move(y, true); check("one step earlier", s.nodes[0] === y && s.nodes[1] === x && s.out.src == listOf(x.id) && x.src == listOf(y.id), true)
    s.append(Grade(arrayListOf(Node(), Node(join = Join.PARALLEL)))); check("another grade behind it", s.say(), "1<0 2<1 3<2 4<2 | 3+4P"); check("written and read", Grade.from(JSONObject(s.toJson().toString())).say(), s.say()); check("copy", s.copy().say(), s.say())
    // Random steps: afterwards everything must still be in order, connected to something, and free of circles.
    val r = java.util.Random(7); var wrong = 0
    repeat(3000) { val t = Grade(); repeat(25) { val n = t.nodes[r.nextInt(t.nodes.size)]; val m = t.nodes[r.nextInt(t.nodes.size)]
            when (r.nextInt(9)) { 0 -> if (t.nodes.size < 12) t.addAfter(n, Node(), r.nextBoolean()); 1 -> if (t.nodes.size < 12) t.addBeside(n, Node(), if (r.nextBoolean()) Join.LAYER else Join.PARALLEL); 2 -> t.drop(n); 3 -> t.connect(m.id, n, listOf(null, Join.LAYER, Join.PARALLEL)[r.nextInt(3)]); 4 -> t.connect(m.id, t.out, Join.PARALLEL); 5 -> n.src.firstOrNull()?.let { t.cut(it, n) }; 6 -> t.move(n, r.nextBoolean()); 7 -> n.src.firstOrNull()?.let { if (t.nodes.size < 12) t.insert(it, n, Node()) }; 8 -> t.cut(t.out.src[0], t.out) }
            val done = hashSetOf(0); for (q in t.nodes) { if (q.src.any { it !in done } || q.keyFrom != 0 && q.keyFrom !in done || q.src.distinct().size != q.src.size) wrong++; if (!done.add(q.id)) wrong++ }; if (t.out.src.isEmpty() || t.out.src.any { it !in done } || t.out.id != OUT) wrong++; if (t.copy().say() != t.say()) wrong++ } }
    check("75000 random steps", wrong, 0); if (bad > 0) System.exit(1)
}
