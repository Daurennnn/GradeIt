package com.gradeit

/**
 * The connections between nodes. Every node has a number ([Node.id]) and a list of the nodes it gets its picture from ([Node.src]); 0 is the clip.
 * With more than one connection the pictures are put together first: parallel (changes are added) or as layers (with a blend mode).
 * The end of the tree is [Grade.out], a node that does nothing but collect. The list [Grade.nodes] is always in an order in which it can be calculated.
 */
const val OUT = -1
/** More would be slow and hard to follow. */
const val MAX_NODES = 24

/** The node with this number, also the end. */
fun Grade.find(id: Int): Node? = if (id == OUT) out else nodes.firstOrNull { it.id == id }
/** An unused number. */
fun Grade.free(): Int = (nodes.maxOfOrNull { it.id } ?: 0) + 1
/** All nodes that get the picture of node [id]. */
fun Grade.users(id: Int): List<Node> = (nodes + out).filter { id in it.src }
/** Everything node [n] depends on, itself included. */
fun Grade.before(n: Node): Set<Int> { val s = LinkedHashSet<Int>(); fun go(q: Node) { for (i in q.src + (if (q.keyFrom > 0) listOf(q.keyFrom) else emptyList())) if (s.add(i) && i > 0) find(i)?.let { go(it) } }; go(n); s.add(n.id)
    return s }
/** The last picture that all these nodes share; the clip if there is no other. */
fun Grade.common(ids: List<Int>): Int { val sets = ids.map { i -> if (i == 0) setOf(0) else find(i)?.let { before(it) } ?: setOf(0) }; return nodes.lastOrNull { n -> sets.all { n.id in it } }?.id ?: 0 }

/** Repairs numbers and connections and puts the nodes in order. Cheap, called after every change. */
fun Grade.tidy() {
    val seen = HashSet<Int>(); for (n in nodes) if (n.id <= 0 || !seen.add(n.id)) { n.id = free(); seen.add(n.id) }
    for (n in nodes + out) { val l = n.src.filter { it == 0 || it in seen && it != n.id }.distinct(); n.src.clear(); n.src.addAll(l); if (n.keyFrom !in seen || n.keyFrom == n.id) n.keyFrom = 0; if (n.join != Join.LAYER) n.join = Join.PARALLEL }
    val done = HashSet<Int>(); done.add(0); val rest = ArrayList(nodes); nodes.clear()
    while (rest.isNotEmpty()) {
        val n = rest.firstOrNull { q -> q.src.all { it in done } && (q.keyFrom == 0 || q.keyFrom in done) }
            ?: rest[0].also { q -> q.src.retainAll { it in done }; if (q.keyFrom !in done) q.keyFrom = 0 }          // a circle, only possible in a damaged file: cut open
        rest.remove(n); nodes.add(n); done.add(n.id)
    }
    if (out.src.isEmpty()) out.src.add(nodes.lastOrNull()?.id ?: 0); out.id = OUT
}

/** Grades from versions up to 0.3 were a row, each node saying how it joins the ones before it. Turns that into connections. */
fun Grade.chain() {
    /** What the next node would be connected to. */
    class Wire(val from: List<Int>, val join: Join = Join.PARALLEL, val mix: Mix = Mix.NORMAL)
    val l = ArrayList(nodes); l.forEachIndexed { i, n -> n.id = i + 1 }; var cur = Wire(listOf(0)); var old = cur; val extra = ArrayList<Node>(); var last = 0
    /** Connects a node in the same way. */
    fun take(n: Node, w: Wire) { n.src.clear(); n.src.addAll(w.from); n.join = w.join; n.mix = w.mix }
    l.forEachIndexed { i, n -> val j = if (i == 0) Join.SERIAL else n.join; val m = n.mix
        if (j == Join.SERIAL || j == Join.OUTSIDE) { take(n, cur); if (j == Join.OUTSIDE) { n.keyFrom = last; n.keyInv = true }; old = cur; cur = Wire(listOf(n.id)) }
        else { take(n, old); cur = if (cur.from.size == 1 || cur.join == j && (j == Join.PARALLEL || cur.mix == m)) Wire(cur.from + n.id, j, m) else { val x = Node("Mix").apply { id = l.size + extra.size + 1 }; take(x, cur); extra.add(x); Wire(listOf(x.id, n.id), j, m) } }
        last = n.id }
    nodes.addAll(extra); take(out, cur); tidy()
}

/** Puts [new] behind [n]: everything that came from [n] now comes from [new]. [outside]: works where [n] has selected nothing. */
fun Grade.addAfter(n: Node, new: Node, outside: Boolean = false) { new.id = free(); for (u in users(n.id)) u.src[u.src.indexOf(n.id)] = new.id; new.src.clear(); new.src.add(n.id); new.keyFrom = if (outside) n.id else 0; new.keyInv = outside; nodes.add(nodes.indexOf(n) + 1, new); tidy() }
/** Puts [new] beside [n]: it gets the same picture, and both results are put together. */
fun Grade.addBeside(n: Node, new: Node, join: Join) { new.id = free(); new.src.clear(); new.src.addAll(n.src); new.join = n.join; new.mix = n.mix; new.keyFrom = 0; nodes.add(nodes.indexOf(n) + 1, new); mixInto(n.id, new.id, join); tidy() }
/** Lets [b] join wherever [a] goes. If something else is mixed there already in another way, a node called Mix is put in between. */
private fun Grade.mixInto(a: Int, b: Int, join: Join) { val l = users(a).filter { it.id != b }; if (l.isEmpty()) return; val u = l[0]
    if (l.size == 1 && (u.src.size == 1 || u.join == join)) { if (u.src.size == 1) u.mix = Mix.NORMAL; u.join = join; u.src.add(u.src.indexOf(a) + 1, b) }
    else { val m = Node("Mix"); m.id = free(); for (q in l) q.src[q.src.indexOf(a)] = m.id; m.src.addAll(listOf(a, b)); m.join = join; nodes.add(m) } }
/** Puts [new] into the connection from [from] to [to]. */
fun Grade.insert(from: Int, to: Node, new: Node) { val i = to.src.indexOf(from); if (i < 0) return; new.id = free(); new.src.clear(); new.src.add(from); new.keyFrom = 0; to.src[i] = new.id; nodes.add(new); tidy() }

/** Whether node [to] can get its picture from [from] without going round in a circle. */
fun Grade.can(from: Int, to: Node): Boolean = from != to.id && from != OUT && (to === out || from == 0 || find(from)?.let { to.id !in before(it) } == true)
/** Connects two nodes. [join] null = the only connection, otherwise it is mixed with the ones that are there. */
fun Grade.connect(from: Int, to: Node, join: Join?): Boolean { if (!can(from, to)) return false; if (join == null) to.src.clear() else { if (to.src.size <= 1) to.mix = Mix.NORMAL; to.join = join }; if (from !in to.src) to.src.add(from); tidy(); return true }
/** Takes a connection away. The end always keeps one. */
fun Grade.cut(from: Int, to: Node): Boolean { if (to === out && to.src.size == 1) return false; to.src.remove(from); tidy(); return true }

/** Takes a node out and closes the gap. */
fun Grade.drop(n: Node) {
    if (nodes.size <= 1) return; nodes.remove(n)
    for (u in users(n.id)) { val i = u.src.indexOf(n.id); u.src.removeAt(i)
        if (u.src.isEmpty()) { u.src.addAll(n.src); u.join = n.join; u.mix = n.mix } else for (s in n.src) if (s !in u.src && u.src.none { q -> q > 0 && find(q)?.let { s in before(it) } == true }) u.src.add(i.coerceAtMost(u.src.size), s) }          // a branch that ends here leaves nothing behind
    for (u in nodes) if (u.keyFrom == n.id) u.keyFrom = 0
    tidy()
}
/** Lets a node change places with the one before it ([back]) or after it. */
fun Grade.move(n: Node, back: Boolean): Boolean { val o = (if (back) n.src.singleOrNull()?.let { find(it) } else users(n.id).singleOrNull()?.takeIf { it !== out && it.src.size == 1 }) ?: return false; val a = nodes.indexOf(n); val b = nodes.indexOf(o)
    val t = Node(); t.wired(n); val ni = n.id; n.wired(o); n.id = o.id; o.wired(t); o.id = ni; nodes[a] = o; nodes[b] = n; tidy(); return true }
/** Puts [x] into the place of node number [i] in the list, with its connections. */
fun Grade.replace(i: Int, x: Node) { val o = nodes[i]; x.wired(o); x.id = o.id; nodes[i] = x }
/** Adds a node at the very end. */
fun Grade.append(x: Node) { x.id = free(); x.wired(out); x.keyFrom = 0; out.src.clear(); out.src.add(x.id); nodes.add(x); tidy() }
/** Adds a whole other grade behind this one. */
fun Grade.append(g: Grade) { val s = nodes.maxOf { it.id }; val m = Node(); m.wired(out)
    for (q in g.nodes + g.out) { val l = q.src.map { if (it == 0) 0 else it + s }; q.src.clear(); q.src.addAll(l); if (q.keyFrom > 0) q.keyFrom += s; if (q !== g.out) q.id += s }
    // What came from the clip in the other grade now comes from the end of this one; several connections there need a node that collects them.
    val from = if (m.src.size == 1) m.src[0] else { m.name = "Mix"; m.id = maxOf(g.nodes.maxOf { it.id }, s) + 1; nodes.add(m); m.id }
    for (q in g.nodes + g.out) for (i in q.src.indices) if (q.src[i] == 0) q.src[i] = from
    out.wired(g.out); nodes.addAll(g.nodes); tidy() }
