package com.example.ads

import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.util.UUID

enum class FakeAdOutcome {
    COMPLETED,
    CANCELLED,
    UNAVAILABLE,
    FAILED
}

/**
 * Debug-only simulated provider compiled ONLY in the `debug` build variant.
 * Never included in `release` APKs.
 */
class FakeRewardedAdProvider(
    private val loadDelayMs: Long = 180L,
    private val watchDelayMs: Long = 350L,
    var nextOutcome: FakeAdOutcome = FakeAdOutcome.COMPLETED
) : RewardedAdProvider {

    private val _state = MutableStateFlow<RewardedAdState>(RewardedAdState.Idle)
    override val state: StateFlow<RewardedAdState> = _state.asStateFlow()
    override val isDebugSimulated: Boolean = true

    override suspend fun loadAd() {
        if (nextOutcome == FakeAdOutcome.UNAVAILABLE) {
            _state.value = RewardedAdState.Unavailable("Anúncio indisponível no momento (simulação debug).")
            return
        }
        _state.value = RewardedAdState.Loading
        if (loadDelayMs > 0L) delay(loadDelayMs)
        _state.value = if (nextOutcome == FakeAdOutcome.FAILED) {
            RewardedAdState.Failed("Falha ao carregar anúncio de teste.")
        } else {
            RewardedAdState.Ready
        }
    }

    override suspend fun showAd() {
        if (_state.value !is RewardedAdState.Ready) {
            loadAd()
            if (_state.value !is RewardedAdState.Ready) return
        }
        _state.value = RewardedAdState.Showing
        if (watchDelayMs > 0L) delay(watchDelayMs)
        _state.value = when (nextOutcome) {
            FakeAdOutcome.COMPLETED -> RewardedAdState.Completed(
                rewardId = "debug_ad_${UUID.randomUUID()}",
                providerTag = "debug_fake"
            )
            FakeAdOutcome.CANCELLED -> RewardedAdState.Cancelled
            FakeAdOutcome.UNAVAILABLE -> RewardedAdState.Unavailable("Anúncio indisponível no momento.")
            FakeAdOutcome.FAILED -> RewardedAdState.Failed("Erro durante a exibição do anúncio.")
        }
    }

    override fun reset() {
        _state.value = RewardedAdState.Idle
    }
}

object RewardedAdProviderFactory {
    fun create(): RewardedAdProvider = FakeRewardedAdProvider()
}
