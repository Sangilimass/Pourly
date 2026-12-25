package com.example.domain.engine

/**
 * Exact 32-bit unsigned FNV-1a hash and mulberry32 PRNG matching Pourly Web v2.0.0.
 */
object DeterministicRng {
    private const val FNV_OFFSET_BASIS: Int = 0x811c9dc5.toInt() // 2166136261u
    private const val FNV_PRIME: Int = 0x01000193 // 16777619u

    fun fnv1a32(input: String): UInt {
        var h = FNV_OFFSET_BASIS
        for (i in 0 until input.length) {
            h = h xor input[i].code
            h *= FNV_PRIME
        }
        return h.toUInt()
    }
}

class Mulberry32(seed: UInt) {
    private var state: Int = seed.toInt()

    fun nextDouble(): Double {
        state += 0x6d2b79f5
        var t = state
        t = (t xor (t ushr 15)) * (t or 1)
        t = t xor (t + ((t xor (t ushr 7)) * (t or 61)))
        val unsigned = (t xor (t ushr 14)).toUInt()
        return unsigned.toDouble() / 4294967296.0
    }

    fun nextInt(bound: Int): Int {
        if (bound <= 1) return 0
        return (nextDouble() * bound).toInt().coerceIn(0, bound - 1)
    }

    fun <T> shuffle(list: MutableList<T>) {
        for (i in list.lastIndex downTo 1) {
            val j = nextInt(i + 1)
            val tmp = list[i]
            list[i] = list[j]
            list[j] = tmp
        }
    }
}
