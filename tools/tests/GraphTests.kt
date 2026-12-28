import com.gradeit.*
import org.json.JSONObject

/** Checks the connections between nodes without a phone: old grades, adding, cutting, deleting, and that no order of steps damages a tree. */
fun main() {
    var bad = 0; fun check(n: String, a: Any?, b: Any?) { println((if (a == b) "ok   " else "FAIL ") + n + if (a == b) "" else ": $a instead of $b"); if (a != b) bad++ }
    // Each node as number<pictures it gets; behind that p, l or k = parallel, layer or key mixer, m = matte, kN = takes its key from node N.
    fun Grade.say() = nodes.joinToString(" ") { n -> "${n.id}<${n.src.joinToString("+")}" + when (n.kind) { Kind.PARALLEL -> "p"; Kind.LAYER -> "l"; Kind.KEYS -> "k"; Kind.MATTE -> "m"; else -> "" } + (if (n.keyFrom > 0) "k${n.keyFrom}" else "") } + " | " + out.src.joinToString("+")
    check("a new grade", Grade().say(), "1<0 | 1")
    fun old(vararg j: Join) = Grade(ArrayList(j.map { Node(join = it) })).say()
    check("old row", old(Join.SERIAL, Join.SERIAL, Join.SERIAL), "1<0 2<1 3<2 | 3")
    check("old parallel", old(Join.SERIAL, Join.SERIAL, Join.PARALLEL, Join.SERIAL), "1<0 2<1 3<1 5<2+3p 4<5 | 4")
    check("old parallel at the end", old(Join.SERIAL, Join.PARALLEL, Join.PARALLEL), "1<0 2<0 3<0 4<1+2+3p | 4")
    check("old layer over parallel", old(Join.SERIAL, Join.PARALLEL, Join.LAYER), "1<0 2<0 3<0 4<1+2p 5<4+3l | 5")
    check("old outside", old(Join.SERIAL, Join.OUTSIDE), "1<0 2<1k1 | 2")
    run { val q = Grade(); val z = Node(); z.id = 2; z.src.add(0); q.nodes.add(z); q.out.src.clear(); q.out.src.addAll(listOf(1, 2)); q.tidy(); check("0.4: several into the output get a mixer", q.say(), "1<0 2<0 3<1+2p | 3") }
    val g = Grade(); val a = g.nodes[0]; val b = Node(); g.addBeside(a, b, Kind.PARALLEL); check("beside: a mixer", g.say(), "1<0 2<0 3<1+2p | 3"); val c = Node(); g.addAfter(b, c); check("behind a branch", g.say(), "1<0 2<0 4<2 3<1+4p | 3")
    val d = Node(); g.addBeside(c, d, Kind.PARALLEL); check("one more branch, same mixer", g.find(3)!!.src.toList(), listOf(1, 4, 5)); check("shared picture", g.common(listOf(1, 4)), 0); check("circle refused", g.connect(3, b), false); check("ordinary node takes one", g.connect(1, c) && c.src == listOf(1), true)
    val m = Node(kind = Kind.MATTE); m.id = g.free(); g.nodes.add(m); g.tidy(); check("matte into a node", g.connectKey(m.id, a) && a.keyFrom == m.id && g.nodes.indexOf(m) < g.nodes.indexOf(a), true); check("a matte gives no picture", g.connect(m.id, a), false); check("no key into the output", g.can(a.id, g.out, true), false); g.drop(m); check("matte deleted", a.keyFrom, 0)
    val e = Grade(); val e1 = e.nodes[0]; e.addBeside(e1, Node(), Kind.LAYER); e.drop(e.find(2)!!); check("a mixer with one branch left goes", e.say(), "1<0 | 1"); e.cut(1, e.out); check("output disconnected", e.say(), "1<0 | "); check("stays so when saved", Grade.from(JSONObject(e.toJson().toString())).say(), "1<0 | "); e.connect(1, e.out); check("connected again", e.say(), "1<0 | 1")
    val f = Grade(); val f2 = Node(); f.addAfter(f.nodes[0], f2); val f3 = Node(); f3.id = 3; f3.src.add(0); f.nodes.add(f3); f.tidy(); check("a line dropped on a line", f.merge(1, f2, 3, Kind.LAYER) && f.say() == "1<0 3<0 4<1+3l 2<4 | 2", true)
    val s = Grade(); val x = s.nodes[0]; val y = Node(); s.addAfter(x, y); s.move(y, true); check("one step earlier", s.nodes[0] === y && s.nodes[1] === x && s.out.src == listOf(x.id) && x.src == listOf(y.id), true)
    s.append(Grade(arrayListOf(Node(), Node(join = Join.PARALLEL)))); check("another grade behind it", s.say(), "1<0 2<1 3<2 4<2 5<3+4p | 5"); check("written and read", Grade.from(JSONObject(s.toJson().toString())).say(), s.say()); check("copy", s.copy().say(), s.say())
    // Random steps: afterwards everything must still be in order, of the right kind, and free of circles.
    val r = java.util.Random(7); var wrong = 0
    repeat(3000) { val t = Grade(); repeat(25) { val n = t.nodes[r.nextInt(t.nodes.size)]; val o = t.nodes[r.nextInt(t.nodes.size)]; val room = t.nodes.size < 14; val plain = n.kind == Kind.NODE
            when (r.nextInt(12)) { 0 -> if (room && n.kind.picture) t.addAfter(n, Node(), plain && r.nextBoolean()); 1 -> if (room && plain) t.addBeside(n, Node(), if (r.nextBoolean()) Kind.LAYER else Kind.PARALLEL); 2 -> t.drop(n); 3 -> t.connect(o.id, n, r.nextInt(4) - 1); 4 -> t.connect(o.id, t.out); 5 -> n.src.firstOrNull()?.let { t.cut(it, n) }; 6 -> if (plain) t.move(n, r.nextBoolean())
                7 -> n.src.firstOrNull()?.let { if (n.kind != Kind.KEYS && room) t.insert(it, n, Node()) }; 8 -> t.out.src.firstOrNull()?.let { t.cut(it, t.out) }; 9 -> t.connectKey(o.id, n, r.nextBoolean()); 10 -> if (room) { val q = Node(kind = if (r.nextBoolean()) Kind.MATTE else Kind.KEYS); q.id = t.free(); t.nodes.add(q); t.tidy(); t.connectKey(q.id, n) }; 11 -> n.src.firstOrNull()?.let { if (n.kind != Kind.KEYS && room) t.merge(it, n, o.id, Kind.LAYER) } }
            val done = hashSetOf(0); for (q in t.nodes) { if (q.src.any { it !in done || !t.gives(it, q.kind == Kind.KEYS) } || q.keyFrom != 0 && (q.keyFrom !in done || !t.gives(q.keyFrom, true)) || q.src.distinct().size != q.src.size || !q.kind.many && q.src.size > 1) wrong++; if (!done.add(q.id)) wrong++ }
            if (t.out.src.size > 1 || t.out.src.any { it !in done } || t.out.id != OUT || t.nodes.none { it.kind == Kind.NODE }) wrong++; if (t.copy().say() != t.say() || Grade.from(JSONObject(t.toJson().toString())).say() != t.say()) wrong++ } }
    check("75000 random steps", wrong, 0); if (bad > 0) System.exit(1)
}
