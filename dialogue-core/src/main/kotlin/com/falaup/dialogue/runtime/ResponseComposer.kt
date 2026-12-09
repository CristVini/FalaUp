package com.falaup.dialogue.runtime

import com.falaup.dialogue.content.CompiledScenario
import com.falaup.dialogue.content.ResponseVariant
import com.falaup.dialogue.contract.DeterministicRng
import com.falaup.dialogue.contract.FactValue
import com.falaup.dialogue.contract.RenderedReply

data class ComposedReplyResult(
    val reply: RenderedReply,
    val nextRngState: Long,
    val nextRecentReplyIds: List<String>
)

object ResponseComposer {
    private const val RECENT_WINDOW = 4
    private val SLOT_REGEX = Regex("\\{([a-zA-Z0-9_]+)\\}")

    fun extractSlotNames(template: String): Set<String> =
        SLOT_REGEX.findAll(template).map { it.groupValues[1] }.toSet()

    fun compose(
        scenario: CompiledScenario,
        replyGroupId: String,
        facts: Map<String, FactValue>,
        nodeId: String,
        intentId: String?,
        rngState: Long,
        recentReplyIds: List<String>
    ): ComposedReplyResult {
        val combinedValues = scenario.contextValues + facts
        val group = scenario.responses[replyGroupId].orEmpty()

        val eligible = group.filter { variant ->
            isVariantEligible(scenario, variant, combinedValues, nodeId, intentId)
        }

        if (eligible.isNotEmpty()) {
            val preferred = eligible.filter { it.id in scenario.persona.preferredVariantIds }
            val basePool = if (preferred.isNotEmpty()) preferred else eligible
            val nonRecent = basePool.filter { "$replyGroupId/${it.id}" !in recentReplyIds }
            val pool = if (nonRecent.isNotEmpty()) nonRecent else basePool

            val (pickedIdx, nextRng) = if (pool.size == 1) {
                0 to rngState
            } else {
                DeterministicRng.nextInt(rngState, pool.size)
            }
            val variant = pool[pickedIdx]
            val en = fillSlots(scenario, variant.en, combinedValues, isPt = false)
            val pt = fillSlots(scenario, variant.pt, combinedValues, isPt = true)
            val rendered = RenderedReply(replyGroupId, variant.id, en, pt)
            val nextRecent = (recentReplyIds + rendered.compositeId).takeLast(RECENT_WINDOW)
            return ComposedReplyResult(rendered, nextRng, nextRecent)
        }

        // Guaranteed slot-free fallback reply
        val fallbackGroup = scenario.responses[scenario.fallbackReply].orEmpty()
        val safeFallback = fallbackGroup.firstOrNull { it.slotsEn.isEmpty() && it.slotsPt.isEmpty() }
            ?: ResponseVariant(
                id = "emergency",
                en = "Sorry, could you say that again?",
                pt = "Desculpe, poderia repetir de outra forma?"
            )
        val rendered = RenderedReply(
            replyGroupId = scenario.fallbackReply,
            variantId = safeFallback.id,
            textEn = safeFallback.en,
            textPt = safeFallback.pt
        )
        val nextRecent = (recentReplyIds + rendered.compositeId).takeLast(RECENT_WINDOW)
        return ComposedReplyResult(rendered, rngState, nextRecent)
    }

    private fun isVariantEligible(
        scenario: CompiledScenario,
        variant: ResponseVariant,
        values: Map<String, FactValue>,
        nodeId: String,
        intentId: String?
    ): Boolean {
        val cond = variant.whenPredicate
        if (cond != null && !PredicateEvaluator.evaluate(cond, values, emptySet(), intentId, nodeId)) {
            return false
        }
        val allSlots = variant.slotsEn + variant.slotsPt
        for (slot in allSlots) {
            val value = values[slot] ?: return false
            if (value is FactValue.EnumVal) {
                val localized = scenario.labels[slot]?.get(value.value) ?: return false
                if (localized.en.isBlank() || localized.pt.isBlank()) return false
            }
        }
        return true
    }

    private fun fillSlots(
        scenario: CompiledScenario,
        template: String,
        values: Map<String, FactValue>,
        isPt: Boolean
    ): String {
        return SLOT_REGEX.replace(template) { match ->
            val key = match.groupValues[1]
            val value = values[key] ?: return@replace match.value
            when (value) {
                is FactValue.EnumVal -> {
                    val label = scenario.labels[key]?.get(value.value)
                    if (label != null) {
                        if (isPt) label.pt else label.en
                    } else value.value
                }

                is FactValue.BoolVal -> if (isPt) {
                    if (value.value) "sim" else "não"
                } else {
                    if (value.value) "yes" else "no"
                }

                is FactValue.IntVal -> value.value.toString()
                is FactValue.MoneyMinorVal -> formatMoneyLocalized(value.amountMinor, value.currency, isPt)
                is FactValue.ShortTextVal -> sanitizeShortText(value.value)
            }
        }
    }

    private fun formatMoneyLocalized(amountMinor: Long, currency: String, isPt: Boolean): String {
        val formatted = FactValue.formatMoneyMinor(amountMinor, currency)
        return if (isPt) formatted.replace('.', ',') else formatted
    }

    private fun sanitizeShortText(raw: String): String =
        raw.replace("{", "").replace("}", "").trim().take(64)
}
