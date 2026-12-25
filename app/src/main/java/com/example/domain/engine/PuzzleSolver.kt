package com.example.domain.engine

import java.util.PriorityQueue

/**
 * Compact 5-bit-per-color canonical state solver using fast greedy-best-first
 * and Weighted A* search with symmetry pruning matching the PRD specification.
 */
object PuzzleSolver {
    data class SolveResult(
        val solution: List<PourMove>?,
        val explored: Int
    )

    private class BoardState(
        val bottles: Array<IntArray>,
        val lengths: IntArray,
        val capacity: Int
    ) {
        fun copy(): BoardState {
            val b = Array(bottles.size) { bottles[it].copyOf() }
            return BoardState(b, lengths.copyOf(), capacity)
        }

        fun isSolved(): Boolean {
            for (i in bottles.indices) {
                val len = lengths[i]
                if (len == 0) continue
                if (len != capacity) return false
                val c = bottles[i][0]
                for (k in 1 until len) {
                    if (bottles[i][k] != c) return false
                }
            }
            return true
        }

        fun isUniform(i: Int): Boolean {
            val len = lengths[i]
            if (len <= 1) return true
            val c = bottles[i][0]
            for (k in 1 until len) {
                if (bottles[i][k] != c) return false
            }
            return true
        }

        fun topRun(i: Int): Int {
            val len = lengths[i]
            if (len == 0) return 0
            val top = bottles[i][len - 1]
            var run = 1
            var k = len - 2
            while (k >= 0 && bottles[i][k] == top) {
                run++
                k--
            }
            return run
        }

        /**
         * Canonical packed key: each bottle encoded as 5 bits per layer (supports up to 31 colors)
         * sorted lexicographically to eliminate duplicate permutations.
         */
        fun canonicalKey(): LongArray {
            val packed = IntArray(bottles.size)
            for (i in bottles.indices) {
                var code = lengths[i]
                val b = bottles[i]
                val len = lengths[i]
                for (k in 0 until len) {
                    code = (code shl 5) or (b[k] and 0x1F)
                }
                packed[i] = code
            }
            packed.sort()
            val out = LongArray((packed.size + 1) / 2)
            for (i in packed.indices step 2) {
                val lo = packed[i].toLong() and 0xFFFFFFFFL
                val hi = if (i + 1 < packed.size) packed[i + 1].toLong() and 0xFFFFFFFFL else 0L
                out[i / 2] = lo or (hi shl 32)
            }
            return out
        }

        fun apply(from: Int, to: Int): Pair<BoardState, PourMove> {
            val next = copy()
            val src = next.bottles[from]
            val dst = next.bottles[to]
            val srcLen = next.lengths[from]
            val dstLen = next.lengths[to]
            val color = src[srcLen - 1]
            val run = next.topRun(from)
            val amt = minOf(run, capacity - dstLen)
            for (k in 0 until amt) {
                dst[dstLen + k] = color
            }
            next.lengths[from] = srcLen - amt
            next.lengths[to] = dstLen + amt
            return next to PourMove(from, to, color, amt)
        }

        fun heuristic(): Int {
            var transitions = 0
            var unsolvedBottles = 0
            var emptyCount = 0
            val colorTopFreq = IntArray(32)
            for (i in bottles.indices) {
                val len = lengths[i]
                if (len == 0) {
                    emptyCount++
                    continue
                }
                val b = bottles[i]
                val top = b[len - 1]
                if (top in 0..31) colorTopFreq[top]++
                var uniform = true
                for (k in 1 until len) {
                    if (b[k] != b[k - 1]) {
                        transitions++
                        uniform = false
                    }
                }
                if (!uniform || len < capacity) unsolvedBottles++
            }
            var uncoverBonus = 0
            for (c in 0 until 32) {
                if (colorTopFreq[c] >= 2) uncoverBonus += (colorTopFreq[c] - 1)
            }
            return transitions * 12 + unsolvedBottles * 4 - emptyCount * 10 - uncoverBonus * 2
        }
    }

    private class KeyWrapper(val data: LongArray) {
        private val hash: Int = data.contentHashCode()
        override fun hashCode(): Int = hash
        override fun equals(other: Any?): Boolean =
            other is KeyWrapper && data.contentEquals(other.data)
    }

    private class Node(
        val state: BoardState,
        val parent: Node?,
        val move: PourMove?,
        val g: Int,
        val f: Int
    ) : Comparable<Node> {
        override fun compareTo(other: Node): Int = this.f.compareTo(other.f)
    }

    private fun toBoardState(bottles: List<List<Int>>, capacity: Int): BoardState {
        val arr = Array(bottles.size) { i ->
            val dst = IntArray(capacity)
            val src = bottles[i]
            for (k in 0 until minOf(src.size, capacity)) {
                dst[k] = src[k]
            }
            dst
        }
        val lens = IntArray(bottles.size) { minOf(bottles[it].size, capacity) }
        return BoardState(arr, lens, capacity)
    }

    private fun generatePrunedMoves(state: BoardState): List<Pair<Int, Int>> {
        val cap = state.capacity
        val n = state.bottles.size
        var firstEmpty = -1
        for (i in 0 until n) {
            if (state.lengths[i] == 0) {
                firstEmpty = i
                break
            }
        }
        data class ScoredMove(val from: Int, val to: Int, val score: Int)
        val moves = ArrayList<ScoredMove>(n * 2)
        val topFreq = IntArray(32)
        for (i in 0 until n) {
            val l = state.lengths[i]
            if (l > 0) {
                val c = state.bottles[i][l - 1]
                if (c in 0..31) topFreq[c]++
            }
        }
        for (from in 0 until n) {
            val fromLen = state.lengths[from]
            if (fromLen == 0) continue
            val fromUniform = state.isUniform(from)
            if (fromUniform && fromLen == cap) continue // never touch solved bottle
            val topColor = state.bottles[from][fromLen - 1]
            val run = state.topRun(from)
            for (to in 0 until n) {
                if (from == to) continue
                val toLen = state.lengths[to]
                if (toLen >= cap) continue
                if (toLen == 0) {
                    // Symmetry pruning: only pour into first empty tube, never move uniform to empty
                    if (to != firstEmpty || fromUniform) continue
                    var bonus = -8
                    if (fromLen > run) {
                        val revealed = state.bottles[from][fromLen - run - 1]
                        if (revealed in 0..31 && topFreq[revealed] >= 1) bonus -= 8
                    }
                    moves.add(ScoredMove(from, to, bonus))
                } else {
                    if (state.bottles[to][toLen - 1] != topColor) continue
                    val space = cap - toLen
                    // Skip futile partial uniform-to-uniform move
                    if (fromUniform && state.isUniform(to) && run > space) continue
                    val completes = state.isUniform(to) && (toLen + run == cap)
                    val score = when {
                        completes -> -100
                        run <= space && fromUniform -> -60
                        run <= space -> -35
                        else -> -10
                    } - (if (fromLen > run && topFreq[state.bottles[from][fromLen - run - 1].coerceIn(0, 31)] >= 1) 8 else 0)
                    moves.add(ScoredMove(from, to, score))
                }
            }
        }
        moves.sortBy { it.score }
        return moves.map { it.from to it.to }
    }

    private fun reconstruct(node: Node): List<PourMove> {
        val list = ArrayList<PourMove>()
        var cur: Node? = node
        while (cur?.move != null) {
            list.add(cur.move)
            cur = cur.parent
        }
        list.reverse()
        return list
    }

    /**
     * Fast greedy-guided best-first search for level validation and instant hints.
     */
    fun fastSolve(
        bottles: List<List<Int>>,
        capacity: Int = GameConstants.BOTTLE_CAPACITY,
        maxNodes: Int = 8000
    ): SolveResult {
        return weightedAStar(bottles, capacity, maxNodes, weight = 4.2)
    }

    /**
     * Weighted A* search for finding short legal solutions.
     */
    fun findSolution(
        bottles: List<List<Int>>,
        capacity: Int = GameConstants.BOTTLE_CAPACITY,
        maxNodes: Int = 15000,
        weight: Double = 2.6
    ): SolveResult {
        return weightedAStar(bottles, capacity, maxNodes, weight)
    }

    private fun weightedAStar(
        bottles: List<List<Int>>,
        capacity: Int,
        maxNodes: Int,
        weight: Double
    ): SolveResult {
        val start = toBoardState(bottles, capacity)
        if (start.isSolved()) return SolveResult(emptyList(), 0)

        val visited = HashSet<KeyWrapper>(minOf(maxNodes * 2, 32768))
        val pq = PriorityQueue<Node>()
        val startKey = KeyWrapper(start.canonicalKey())
        visited.add(startKey)
        pq.add(Node(start, null, null, 0, (start.heuristic() * weight).toInt()))

        var explored = 0
        while (pq.isNotEmpty() && explored < maxNodes) {
            val current = pq.poll() ?: break
            explored++
            if (current.state.isSolved()) {
                return SolveResult(reconstruct(current), explored)
            }
            val moves = generatePrunedMoves(current.state)
            for ((from, to) in moves) {
                val (nextState, move) = current.state.apply(from, to)
                if (nextState.isSolved()) {
                    return SolveResult(reconstruct(Node(nextState, current, move, current.g + 1, 0)), explored)
                }
                val key = KeyWrapper(nextState.canonicalKey())
                if (visited.add(key)) {
                    val g = current.g + 1
                    val f = g + (nextState.heuristic() * weight).toInt()
                    pq.add(Node(nextState, current, move, g, f))
                }
            }
        }
        return SolveResult(null, explored)
    }

    /**
     * Returns a guaranteed-valid next move hint:
     * 1) Stored witness solution in 0ms on untouched board
     * 2) fastSolve (<= 6,000 nodes)
     * 3) Weighted A* (10,000 nodes, weight 2.8)
     * 4) High-weight fallback (14,000 nodes, weight 5.5)
     * 5) Best pruned move avoiding immediate reversal of [lastMove]
     * 6) DeadEnd only when no legal move exists (or board is already solved)
     */
    fun getHint(
        bottles: List<List<Int>>,
        capacity: Int = GameConstants.BOTTLE_CAPACITY,
        initialBottles: List<List<Int>>? = null,
        storedSolution: List<PourMove>? = null,
        lastMove: PourMove? = null
    ): HintResult {
        if (bottles.isEmpty() || GameRules.isBoardSolved(bottles, capacity)) return HintResult.DeadEnd

        fun isValid(from: Int, to: Int): Boolean =
            from != to &&
                from in bottles.indices &&
                to in bottles.indices &&
                GameRules.canPour(bottles[from], bottles[to], capacity)

        // 1) Instant stored witness on untouched starting board
        if (initialBottles != null && storedSolution != null && storedSolution.isNotEmpty() && bottles == initialBottles) {
            val first = storedSolution.first()
            if (isValid(first.from, first.to)) {
                return HintResult.Move(first.from, first.to)
            }
        }

        // 2) Fast greedy-guided search
        val fast = fastSolve(bottles, capacity, maxNodes = 6000)
        if (!fast.solution.isNullOrEmpty()) {
            val m = fast.solution.first()
            if (isValid(m.from, m.to)) return HintResult.Move(m.from, m.to)
        }

        // 3) Balanced weighted A*
        val wa = findSolution(bottles, capacity, maxNodes = 10000, weight = 2.8)
        if (!wa.solution.isNullOrEmpty()) {
            val m = wa.solution.first()
            if (isValid(m.from, m.to)) return HintResult.Move(m.from, m.to)
        }

        // 4) High-weight greedy fallback
        val highWeight = findSolution(bottles, capacity, maxNodes = 14000, weight = 5.5)
        if (!highWeight.solution.isNullOrEmpty()) {
            val m = highWeight.solution.first()
            if (isValid(m.from, m.to)) return HintResult.Move(m.from, m.to)
        }

        // 5) Best pruned legal move, preferring moves that don't immediately undo lastMove
        val state = toBoardState(bottles, capacity)
        val moves = generatePrunedMoves(state).filter { (from, to) -> isValid(from, to) }
        if (moves.isNotEmpty()) {
            val nonReversing = if (lastMove != null) {
                moves.firstOrNull { (from, to) -> !(from == lastMove.to && to == lastMove.from) }
            } else {
                null
            }
            val pick = nonReversing ?: moves.first()
            return HintResult.Move(pick.first, pick.second)
        }

        return HintResult.DeadEnd
    }
}
