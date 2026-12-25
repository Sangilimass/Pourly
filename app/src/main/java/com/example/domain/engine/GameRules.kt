package com.example.domain.engine

import kotlin.math.ceil

object GameRules {
    fun buildCampaignSeed(levelNumber: Int): String = "pourly-v5-cap5-level-$levelNumber"

    fun buildDailySeed(dateKey: String): String = "pourly-daily-v5-cap5-$dateKey"

    fun getDifficultyTier(levelNumber: Int): DifficultyTier =
        DifficultyTier.entries.firstOrNull { levelNumber in it.minLevel..it.maxLevel }
            ?: DifficultyTier.INSANE

    fun isBossLevel(levelNumber: Int): Boolean {
        val tier = getDifficultyTier(levelNumber)
        return when (tier) {
            DifficultyTier.BEGINNER -> levelNumber == 10
            else -> levelNumber % tier.bossCadence == 0
        }
    }

    fun isMilestoneLevel(levelNumber: Int): Boolean = levelNumber in GameConstants.MILESTONE_LEVELS

    fun getColorCountForLevel(levelNumber: Int, rng: Mulberry32? = null): Int =
        GameConstants.MAX_COLORS

    fun getMinExploredForLevel(levelNumber: Int): Int {
        val l = levelNumber.coerceAtLeast(1)
        val tier = getDifficultyTier(l)
        val boss = isBossLevel(l)
        return when (tier) {
            DifficultyTier.BEGINNER -> 55 + 8 * l
            DifficultyTier.EASY -> 110 + 5 * (l - 10)
            DifficultyTier.INTERMEDIATE -> 180 + 6 * (l - 30)
            DifficultyTier.HARD -> if (boss) 380 else (240 + ((l - 61) * 140) / 389)
            DifficultyTier.VERY_HARD -> if (boss) 520 else (340 + ((l - 451) * 160) / 749)
            DifficultyTier.EXPERT -> if (boss) 680 else (450 + ((l - 1201) * 160) / 1199)
            DifficultyTier.MASTER -> if (boss) 820 else 580
            DifficultyTier.INSANE -> if (boss) 950 else 680
        }
    }

    fun topRunLength(bottle: List<Int>): Int {
        if (bottle.isEmpty()) return 0
        val top = bottle.last()
        var count = 0
        for (i in bottle.lastIndex downTo 0) {
            if (bottle[i] == top) count++ else break
        }
        return count
    }

    fun isBottleUniform(bottle: List<Int>): Boolean {
        if (bottle.isEmpty()) return true
        val first = bottle[0]
        return bottle.all { it == first }
    }

    fun isBottleSolved(bottle: List<Int>, capacity: Int = GameConstants.BOTTLE_CAPACITY): Boolean =
        bottle.size == capacity && isBottleUniform(bottle)

    fun isBoardSolved(
        bottles: List<List<Int>>,
        capacity: Int = GameConstants.BOTTLE_CAPACITY
    ): Boolean = bottles.all { it.isEmpty() || isBottleSolved(it, capacity) }

    fun canPour(
        from: List<Int>,
        to: List<Int>,
        capacity: Int = GameConstants.BOTTLE_CAPACITY
    ): Boolean {
        if (from.isEmpty()) return false
        if (to.size >= capacity) return false
        if (to.isEmpty()) return true
        return from.last() == to.last()
    }

    fun pourAmount(
        from: List<Int>,
        to: List<Int>,
        capacity: Int = GameConstants.BOTTLE_CAPACITY
    ): Int {
        if (!canPour(from, to, capacity)) return 0
        return minOf(topRunLength(from), capacity - to.size)
    }

    fun applyPour(
        bottles: List<List<Int>>,
        fromIndex: Int,
        toIndex: Int,
        capacity: Int = GameConstants.BOTTLE_CAPACITY
    ): Pair<List<List<Int>>, PourMove>? {
        if (fromIndex == toIndex) return null
        if (fromIndex !in bottles.indices || toIndex !in bottles.indices) return null
        val src = bottles[fromIndex]
        val dst = bottles[toIndex]
        val amount = pourAmount(src, dst, capacity)
        if (amount <= 0) return null
        val color = src.last()
        val next = bottles.toMutableList()
        next[fromIndex] = src.subList(0, src.size - amount).toList()
        val newDst = ArrayList<Int>(dst.size + amount)
        newDst.addAll(dst)
        repeat(amount) { newDst.add(color) }
        next[toIndex] = newDst
        return next to PourMove(from = fromIndex, to = toIndex, color = color, amount = amount)
    }

    fun hasAnyValidMove(
        bottles: List<List<Int>>,
        capacity: Int = GameConstants.BOTTLE_CAPACITY
    ): Boolean {
        for (i in bottles.indices) {
            val src = bottles[i]
            if (src.isEmpty() || isBottleSolved(src, capacity)) continue
            val uniform = isBottleUniform(src)
            for (j in bottles.indices) {
                if (i == j) continue
                val dst = bottles[j]
                if (uniform && dst.isEmpty()) continue
                if (canPour(src, dst, capacity)) return true
            }
        }
        return false
    }

    fun computeStars(moves: Int, moveTarget: Int): Int {
        if (moves <= moveTarget) return 3
        if (moves <= ceil(moveTarget * 1.45).toInt() + 2) return 2
        return 1
    }

    fun countTransitionsPerColor(bottles: List<List<Int>>, colorCount: Int): Double {
        if (colorCount <= 0) return 0.0
        var transitions = 0
        for (b in bottles) {
            for (k in 1 until b.size) {
                if (b[k] != b[k - 1]) transitions++
            }
        }
        return transitions.toDouble() / colorCount.toDouble()
    }

    fun formatBottleDescription(index: Int, bottle: List<Int>, capacity: Int): String {
        val label = "Bottle ${index + 1}"
        if (bottle.isEmpty()) return "$label, empty"
        if (isBottleSolved(bottle, capacity)) {
            val colorName = LiquidColor.byIndex(bottle[0]).displayName
            return "$label, completed with $colorName"
        }
        val runs = mutableListOf<String>()
        var i = bottle.lastIndex
        while (i >= 0) {
            val c = bottle[i]
            var count = 0
            while (i >= 0 && bottle[i] == c) {
                count++
                i--
            }
            runs.add("$count ${LiquidColor.byIndex(c).displayName}")
        }
        return "$label, ${runs.joinToString(" on top of ")}, ${bottle.size} of $capacity full"
    }
}
