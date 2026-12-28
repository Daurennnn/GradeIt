package com.gradeit

/**
 * The connections between nodes, as in DaVinci Resolve. Two things travel along the lines: pictures (green dots) and selections, "keys" (blue triangles).
 * Every node has a number ([Node.id]); [Node.src] says where its picture comes from (0 = the clip) and [Node.keyFrom] where its key comes from.
 * An ordinary node and the output ([Grade.out]) take exactly one picture. Several branches meet in a mixer, a node of its own ([Kind]).
 * [Grade.nodes] is always in an order in which it can be calculated.
 */
const val OUT = -1
/** More would be slow and hard to follow. */
const val MAX_NODES = 32

/** The node with this number, also the end. */
fun Grade.find(id: Int): Node? = if (id == OUT) out else nodes.firstOrNull { it.id == id }
/** An unused number. */
fun Grade.free(): Int = (nodes.maxOfOrNull { it.id } ?: 0) + 1
/** The number people see: only ordinary nodes are counted, in the order in which they were added, so that new connections don't change it. */
fun Grade.no(n: Node): Int = nodes.count { it.kind == Kind.NODE && it.id <= n.id }
/** What a node is called in lists and messages. */
fun Grade.title(id: Int): String { val n = find(id); return if (id == 0) "Clip" else if (n == null || id == OUT) "Output" else if (n.kind == Kind.NODE) "%02d".format(no(n)) + (if (n.name.isEmpty()) "" else " " + n.name) else n.name.ifEmpty { n.kind.label } }
/** All nodes that get the picture (or, for key mixers, the key) of node [id]. */
fun Grade.users(id: Int): List<Node> = (nodes + out).filter { id in it.src }
/** Whether the selection of this node is used somewhere else. */
fun Grade.keyUsed(id: Int): Boolean = nodes.any { it.keyFrom == id || it.kind == Kind.KEYS && id in it.src }
/** Everything node [n] depends on, itself included. */
fun Grade.before(n: Node): Set<Int> { val s = LinkedHashSet<Int>(); fun go(q: Node) { for (i in q.src + (if (q.keyFrom > 0) listOf(q.keyFrom) else emptyList())) if (s.add(i) && i > 0) find(i)?.let { go(it) } }; go(n); s.add(n.id)
    return s }
/** The nodes a picture has gone through, without those that only gave a key. */
private fun Grade.path(id: Int): Set<Int> { val s = LinkedHashSet<Int>(); fun go(i: Int) { if (s.add(i) && i > 0) find(i)?.src?.forEach { go(it) } }; go(id); return s }
/** The last picture that all these nodes share; the clip if there is no other. */
fun Grade.common(ids: List<Int>): Int { val sets = ids.map { path(it) }; return nodes.lastOrNull { n -> sets.all { n.id in it } }?.id ?: 0 }

/** The ordinary nodes of each branch that ends in mixer [m], from where the branches part. */
fun Grade.branches(m: Node): List<List<Node>> { val out = path(common(m.src)); val seen = HashSet<Int>(); return m.src.map { s -> val p = path(s); nodes.filter { it.kind == Kind.NODE && it.id in p && it.id !in out && seen.add(it.id) } }.filter { it.isNotEmpty() } }

/** Whether node [id] has a picture to give, and whether it has a key. */
fun Grade.gives(id: Int, key: Boolean): Boolean = if (id == 0) !key else find(id)?.let { if (it === out) false else if (key) it.kind != Kind.PARALLEL && it.kind != Kind.LAYER else it.kind.picture } == true

/** Repairs numbers and connections and puts the nodes in order. Cheap, called after every change. */
fun Grade.tidy() {
    if (nodes.none { it.kind == Kind.NODE }) nodes.add(Node().also { it.src.add(0) })
    val seen = HashSet<Int>(); for (n in nodes) if (n.id <= 0 || !seen.add(n.id)) { n.id = free(); seen.add(n.id) }; out.id = OUT
    for (n in nodes + out) { val l = n.src.filter { it != n.id && (it == 0 || it in seen) && gives(it, n.kind == Kind.KEYS) }.distinct(); n.src.clear(); if (n.kind != Kind.MATTE) n.src.addAll(l); if (n.keyFrom !in seen || n.keyFrom == n.id || n.kind != Kind.NODE || !gives(n.keyFrom, true)) n.keyFrom = 0 }
    // Up to 0.4, several pictures could go straight into a node; they get a mixer now.
    for (n in nodes.toList() + out) if (n.kind == Kind.NODE && n.src.size > 1) { val k = if (n.join == Join.LAYER) Kind.LAYER else Kind.PARALLEL
        if (n !== out && n.name == "Mix" && n.idle && !n.selects && n.keyFrom == 0) { n.kind = k; n.name = "" } else { val m = Node(kind = k, mix = n.mix); m.id = free(); m.src.addAll(n.src); n.src.clear(); n.src.add(m.id); nodes.add(m) } }
    val done = HashSet<Int>(); done.add(0); val rest = ArrayList(nodes); nodes.clear()
    while (rest.isNotEmpty()) {
        val n = rest.firstOrNull { q -> q.src.all { it in done } && (q.keyFrom == 0 || q.keyFrom in done) }
            ?: rest[0].also { q -> q.src.retainAll { it in done }; if (q.keyFrom !in done) q.keyFrom = 0 }          // a circle, only possible in a damaged file: cut open
        rest.remove(n); nodes.add(n); done.add(n.id)
    }
}

/** Grades from versions up to 0.3 were a row, each node saying how it joins the ones before it. Turns that into connections. */
fun Grade.chain() {
    /** What the next node would be connected to. */
    class Wire(val from: List<Int>, val join: Join = Join.PARALLEL, val mix: Mix = Mix.NORMAL)
    val l = ArrayList(nodes); l.forEachIndexed { i, n -> n.id = i + 1 }; var cur = Wire(listOf(0)); var old = cur; val extra = ArrayList<Node>(); var last = 0
    /** Connects a node in the same way. */
    fun take(n: Node, w: Wire) { n.src.clear(); n.src.addAll(w.from); n.join = w.join; n.mix = w.mix }
    /** Several pictures become the one of a mixer. */
    fun one(w: Wire): Wire { if (w.from.size == 1) return w; val x = Node(kind = if (w.join == Join.LAYER) Kind.LAYER else Kind.PARALLEL).apply { id = l.size + extra.size + 1 }; take(x, w); extra.add(x); return Wire(listOf(x.id)) }
    l.forEachIndexed { i, n -> val j = if (i == 0) Join.SERIAL else n.join; val m = n.mix
        if (j == Join.SERIAL || j == Join.OUTSIDE) { cur = one(cur); take(n, cur); if (j == Join.OUTSIDE) { n.keyFrom = last; n.keyInv = true }; old = cur; cur = Wire(listOf(n.id)) }
        else { take(n, old); cur = if (cur.from.size == 1 || cur.join == j && (j == Join.PARALLEL || cur.mix == m)) Wire(cur.from + n.id, j, m) else Wire(one(cur).from + n.id, j, m) }
        last = n.id }
    take(out, one(cur)); nodes.addAll(extra); tidy()
}

/** Puts [new] behind [n]: everything that came from [n] now comes from [new]. [outside]: works where [n] has selected nothing. */
fun Grade.addAfter(n: Node, new: Node, outside: Boolean = false) { new.id = free(); for (u in users(n.id)) if (u.kind != Kind.KEYS) u.src[u.src.indexOf(n.id)] = new.id; new.src.clear(); new.src.add(n.id); new.keyFrom = if (outside) n.id else 0; new.keyInv = outside; nodes.add(nodes.indexOf(n) + 1, new); tidy() }
/** Puts [new] beside [n]: it gets the same picture. If [n] doesn't lead into such a mixer yet, one is made behind it. */
fun Grade.addBeside(n: Node, new: Node, k: Kind) { new.id = free(); new.src.clear(); new.src.addAll(n.src); new.keyFrom = 0; nodes.add(nodes.indexOf(n) + 1, new)
    val u = users(n.id).filter { it !== new && it.kind != Kind.KEYS }; val m = u.singleOrNull()?.takeIf { it.kind == k }
    if (m != null) m.src.add(m.src.indexOf(n.id) + 1, new.id) else { val x = Node(kind = k); x.id = free(); for (q in u) q.src[q.src.indexOf(n.id)] = x.id; x.src.addAll(listOf(n.id, new.id)); nodes.add(x) }
    tidy() }
/** Puts [new] into the connection from [from] to [to]. Also moves a node that is in the tree already. */
fun Grade.insert(from: Int, to: Node, new: Node) { if (new.id > 0 && new in nodes) { if (from == new.id || to === new) return; lift(new) } else { new.id = free(); new.keyFrom = 0; nodes.add(new) }
    val i = to.src.indexOf(from); if (i < 0) { tidy(); return }; new.src.clear(); new.src.add(from); to.src[i] = new.id; tidy() }
/** Puts a mixer into the connection from [from] to [to], where the picture of [other] joins. */
fun Grade.merge(from: Int, to: Node, other: Int, k: Kind): Boolean { val i = to.src.indexOf(from); if (i < 0 || !can(other, to) || other == from) return false; val m = Node(kind = k); m.id = free(); m.src.addAll(listOf(from, other)); to.src[i] = m.id; nodes.add(m); tidy(); return true }

/** Whether node [to] can get its picture or key from [from]: the right kind, and not round in a circle. */
fun Grade.can(from: Int, to: Node, key: Boolean = to.kind == Kind.KEYS): Boolean = from != to.id && to.kind != Kind.MATTE && gives(from, key) && (key == (to.kind == Kind.KEYS) || key && to.kind == Kind.NODE && to !== out) && (to === out || from == 0 || find(from)?.let { to.id !in before(it) } == true)
/** Gives [to] the picture of [from]. A mixer takes it in at place [at] (or last), any other node instead of the one it had. */
fun Grade.connect(from: Int, to: Node, at: Int = -1): Boolean { if (!can(from, to)) return false; if (!to.kind.many) { to.src.clear(); to.src.add(from) } else { val o = to.src.indexOf(from); to.src.remove(from); to.src.add((if (at < 0) to.src.size else if (o in 0 until at) at - 1 else at).coerceIn(0, to.src.size), from) }; tidy(); return true }
/** Gives [to] the selection of [from]; [inv] = the opposite of it. */
fun Grade.connectKey(from: Int, to: Node, inv: Boolean = false): Boolean { if (!can(from, to, true)) return false; if (to.kind == Kind.KEYS) return connect(from, to); to.keyFrom = from; to.keyInv = inv; tidy(); return true }
/** Takes a connection away. Without one, the output shows the clip as it is. */
fun Grade.cut(from: Int, to: Node): Boolean { to.src.remove(from); tidy(); return true }

/** Closes the gap that node [n] leaves: whatever it fed gets its picture from the node before. */
private fun Grade.lift(n: Node) {
    for (u in users(n.id)) { val i = u.src.indexOf(n.id); u.src.removeAt(i); if (u.kind == Kind.KEYS) continue; val s = n.src.firstOrNull() ?: continue
        // A branch of a mixer that ends here leaves nothing behind, if the others contain the same picture already.
        if (!u.kind.many || s !in u.src && u.src.none { s in path(it) }) u.src.add(i.coerceAtMost(u.src.size), s) }
}
/** Takes a node out and closes the gap. Mixers with only one picture left go too. The last ordinary node stays. */
fun Grade.drop(n: Node) {
    if (n.kind == Kind.NODE && nodes.count { it.kind == Kind.NODE } <= 1) return; lift(n); nodes.remove(n); for (u in nodes) if (u.keyFrom == n.id) u.keyFrom = 0
    while (true) { val m = nodes.firstOrNull { it.kind.many && it.kind.picture && it.src.size <= 1 } ?: break; lift(m); nodes.remove(m) }
    tidy()
}
/** Lets a node change places with the ordinary node before it ([back]) or after it. */
fun Grade.move(n: Node, back: Boolean): Boolean { val o = (if (back) n.src.singleOrNull()?.let { find(it) } else users(n.id).singleOrNull())?.takeIf { it !== out && it.kind == Kind.NODE } ?: return false; val a = nodes.indexOf(n); val b = nodes.indexOf(o)
    val t = Node(); t.wired(n); val ni = n.id; n.wired(o); n.id = o.id; o.wired(t); o.id = ni; nodes[a] = o; nodes[b] = n; tidy(); return true }
/** Puts [x] into the place of node number [i] in the list, with its connections. */
fun Grade.replace(i: Int, x: Node) { val o = nodes[i]; x.wired(o); x.id = o.id; nodes[i] = x }
/** Adds a node at the very end. */
fun Grade.append(x: Node) { x.id = free(); x.src.clear(); x.src.add(out.src.firstOrNull() ?: 0); x.keyFrom = 0; x.x = Float.NaN; out.src.clear(); out.src.add(x.id); nodes.add(x); tidy() }
/** Adds a whole other grade behind this one. */
fun Grade.append(g: Grade) { val s = nodes.maxOf { it.id }; val from = out.src.firstOrNull() ?: 0
    for (q in g.nodes + g.out) { val l = q.src.map { if (it == 0) from else it + s }; q.src.clear(); q.src.addAll(l); if (q.keyFrom > 0) q.keyFrom += s; if (q !== g.out) q.id += s; q.x = Float.NaN }
    out.wired(g.out); nodes.addAll(g.nodes); tidy() }
