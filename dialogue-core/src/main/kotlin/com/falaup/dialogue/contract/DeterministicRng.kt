package com.falaup.dialogue.contract

/**
 * Versioned deterministic SplitMix64 PRNG (`splitmix64-v1`).
 * Never reads system clock or global entropy.
 */
object DeterministicRng {
    private const val GOLDEN_GAMMA: Long = -7046029254386353131L // 0x9E3779B97F4A7C15
    private const val MIX_1: Long = -4658895280553007687L // 0xBF58476D1CE4E5B9
    private const val MIX_2: Long = -7723592293110705685L // 0x94D049BB133111EB

    fun nextLong(state: Long): Pair<Long, Long> {
        val nextState = state + GOLDEN_GAMMA
        var z = nextState
        z = (z xor (z ushr 30)) * MIX_1
        z = (z xor (z ushr 27)) * MIX_2
        val output = z xor (z ushr 31)
        return output to nextState
    }

    fun nextInt(state: Long, bound: Int): Pair<Int, Long> {
        require(bound > 0) { "bound must be positive, got $bound" }
        val (raw, nextState) = nextLong(state)
        val nonNegative = raw ushr 1
        return (nonNegative % bound).toInt() to nextState
    }
}
