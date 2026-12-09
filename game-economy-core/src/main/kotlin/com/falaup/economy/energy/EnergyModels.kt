package com.falaup.economy.energy

enum class EnergyTransactionType {
    INITIAL_GRANT,
    MISSION_CONSUMPTION,
    NATURAL_RECHARGE,
    LEVEL_UP_RECHARGE,
    REWARDED_AD,
    TECHNICAL_REFUND
}

data class EnergyWallet(
    val balance: Int,
    val maxCapacity: Int,
    val level: Int,
    val nextRechargeAtMs: Long?,
    val lastRechargeAtMs: Long?,
    val lastClockWallMs: Long,
    val lastClockMonoMs: Long? = null,
    val adsWatchedToday: Int = 0,
    val adsDateKey: String = "",
    val policyVersion: Int = 1,
    val revision: Long = 1L
) {
    val isFull: Boolean
        get() = balance >= maxCapacity
}

data class EnergyTransaction(
    val idempotencyKey: String,
    val type: EnergyTransactionType,
    val delta: Int,
    val balanceBefore: Int,
    val balanceAfter: Int,
    val capacityAtTx: Int,
    val sessionId: String? = null,
    val rewardId: String? = null,
    val reason: String = "",
    val policyVersion: Int = 1,
    val createdAtMs: Long
)

data class EnergyMutationResult(
    val wallet: EnergyWallet,
    val transactions: List<EnergyTransaction>,
    val wasIdempotentReplay: Boolean,
    val effectiveDelta: Int,
    val previousLevel: Int,
    val newLevel: Int
)
