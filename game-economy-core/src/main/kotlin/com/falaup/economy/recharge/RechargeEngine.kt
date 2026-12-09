package com.falaup.economy.recharge

import com.falaup.economy.contract.TimeSnapshot
import com.falaup.economy.energy.EnergyWallet
import com.falaup.economy.policies.EnergyPolicy

data class RechargeProjection(
    val gainedUnits: Int,
    val newBalance: Int,
    val nextRechargeAtMs: Long?,
    val lastRechargeAtMs: Long?,
    val remainingSecondsToNext: Long,
    val secondsUntilFull: Long,
    val isFull: Boolean,
    val clockAnomalyDetected: Boolean,
    val adjustedLastClockWallMs: Long,
    val adjustedLastClockMonoMs: Long?
)

class RechargeEngine(
    private val policy: EnergyPolicy
) {
    fun project(wallet: EnergyWallet, snapshot: TimeSnapshot): RechargeProjection {
        val intervalMs = policy.rechargeIntervalMs
        val maxCap = wallet.maxCapacity.coerceAtLeast(1)
        val safeBalance = wallet.balance.coerceAtLeast(0)

        if (safeBalance >= maxCap && !policy.allowOverflow) {
            return RechargeProjection(
                gainedUnits = 0,
                newBalance = maxCap,
                nextRechargeAtMs = null,
                lastRechargeAtMs = null,
                remainingSecondsToNext = 0L,
                secondsUntilFull = 0L,
                isFull = true,
                clockAnomalyDetected = snapshot.wallTimeMs < wallet.lastClockWallMs,
                adjustedLastClockWallMs = snapshot.wallTimeMs,
                adjustedLastClockMonoMs = snapshot.monotonicMs
            )
        }

        if (safeBalance >= maxCap) {
            return RechargeProjection(
                gainedUnits = 0,
                newBalance = safeBalance,
                nextRechargeAtMs = null,
                lastRechargeAtMs = null,
                remainingSecondsToNext = 0L,
                secondsUntilFull = 0L,
                isFull = true,
                clockAnomalyDetected = snapshot.wallTimeMs < wallet.lastClockWallMs,
                adjustedLastClockWallMs = snapshot.wallTimeMs,
                adjustedLastClockMonoMs = snapshot.monotonicMs
            )
        }

        val currentAnchorLastMs = wallet.lastRechargeAtMs
            ?: wallet.nextRechargeAtMs?.minus(intervalMs)
            ?: wallet.lastClockWallMs

        val currentNextMs = wallet.nextRechargeAtMs ?: (currentAnchorLastMs + intervalMs)

        // Check for backward wall clock jump (device clock set back manually)
        if (snapshot.wallTimeMs < wallet.lastClockWallMs) {
            val previousRemainingMs = (currentNextMs - wallet.lastClockWallMs).coerceIn(0L, intervalMs)
            val monoDeltaMs = if (
                snapshot.monotonicMs != null &&
                wallet.lastClockMonoMs != null &&
                snapshot.monotonicMs >= wallet.lastClockMonoMs
            ) {
                snapshot.monotonicMs - wallet.lastClockMonoMs
            } else {
                0L
            }

            // If we have a valid positive in-process monotonic delta, advance only by monotonic delta;
            // otherwise conservatively preserve remaining time anchored at current wallTimeMs without
            // granting negative or spurious recharge.
            val elapsedFromAnchorBefore = (intervalMs - previousRemainingMs).coerceIn(0L, intervalMs)
            val effectiveElapsedMs = elapsedFromAnchorBefore + monoDeltaMs
            val rawUnits = (effectiveElapsedMs / intervalMs).toInt()
            val missing = (maxCap - safeBalance).coerceAtLeast(0)
            val gained = rawUnits.coerceIn(0, missing)
            val newBalance = safeBalance + gained

            if (newBalance >= maxCap) {
                return RechargeProjection(
                    gainedUnits = gained,
                    newBalance = maxCap,
                    nextRechargeAtMs = null,
                    lastRechargeAtMs = null,
                    remainingSecondsToNext = 0L,
                    secondsUntilFull = 0L,
                    isFull = true,
                    clockAnomalyDetected = true,
                    adjustedLastClockWallMs = snapshot.wallTimeMs,
                    adjustedLastClockMonoMs = snapshot.monotonicMs
                )
            }

            val remainderElapsed = effectiveElapsedMs % intervalMs
            val newLast = snapshot.wallTimeMs - remainderElapsed
            val newNext = newLast + intervalMs
            val remainingMs = (newNext - snapshot.wallTimeMs).coerceIn(0L, intervalMs)
            val remainingSeconds = ((remainingMs + 999L) / 1000L).coerceAtLeast(0L)
            val missingAfter = (maxCap - newBalance).coerceAtLeast(0)
            val totalMissingMs = if (missingAfter <= 0) 0L else remainingMs + (missingAfter - 1) * intervalMs

            return RechargeProjection(
                gainedUnits = gained,
                newBalance = newBalance,
                nextRechargeAtMs = newNext,
                lastRechargeAtMs = newLast,
                remainingSecondsToNext = remainingSeconds,
                secondsUntilFull = ((totalMissingMs + 999L) / 1000L).coerceAtLeast(0L),
                isFull = false,
                clockAnomalyDetected = true,
                adjustedLastClockWallMs = snapshot.wallTimeMs,
                adjustedLastClockMonoMs = snapshot.monotonicMs
            )
        }

        // Normal forward wall-clock elapsed calculation (supports offline time across app closes)
        val elapsedMs = (snapshot.wallTimeMs - currentAnchorLastMs).coerceAtLeast(0L)
        val rawUnits = (elapsedMs / intervalMs).toInt()
        val missing = (maxCap - safeBalance).coerceAtLeast(0)
        val gained = rawUnits.coerceIn(0, missing)
        val newBalance = safeBalance + gained

        if (newBalance >= maxCap) {
            return RechargeProjection(
                gainedUnits = gained,
                newBalance = maxCap,
                nextRechargeAtMs = null,
                lastRechargeAtMs = null,
                remainingSecondsToNext = 0L,
                secondsUntilFull = 0L,
                isFull = true,
                clockAnomalyDetected = false,
                adjustedLastClockWallMs = snapshot.wallTimeMs,
                adjustedLastClockMonoMs = snapshot.monotonicMs
            )
        }

        val newLast = currentAnchorLastMs + (gained.toLong() * intervalMs)
        val newNext = newLast + intervalMs
        val remainingMs = (newNext - snapshot.wallTimeMs).coerceIn(0L, intervalMs)
        val remainingSeconds = ((remainingMs + 999L) / 1000L).coerceAtLeast(0L)
        val missingAfter = (maxCap - newBalance).coerceAtLeast(0)
        val totalMissingMs = if (missingAfter <= 0) 0L else remainingMs + (missingAfter - 1) * intervalMs

        return RechargeProjection(
            gainedUnits = gained,
            newBalance = newBalance,
            nextRechargeAtMs = newNext,
            lastRechargeAtMs = newLast,
            remainingSecondsToNext = remainingSeconds,
            secondsUntilFull = ((totalMissingMs + 999L) / 1000L).coerceAtLeast(0L),
            isFull = false,
            clockAnomalyDetected = false,
            adjustedLastClockWallMs = snapshot.wallTimeMs,
            adjustedLastClockMonoMs = snapshot.monotonicMs
        )
    }
}
