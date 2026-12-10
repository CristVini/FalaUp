package com.falaup.dialogue.language

import com.falaup.dialogue.content.CompiledScenario
import com.falaup.dialogue.content.IntentCategory
import com.falaup.dialogue.contract.FactValue

enum class PhraseMatchClassification {
    EXACT_MATCH,
    EQUIVALENT,
    REVIEW_REQUIRED,
    MEANING_MISMATCH,
    UNSUPPORTED
}

data class GuidedPhraseMatchResult(
    val classification: PhraseMatchClassification,
    val expectedPhrase: String,
    val actualTranscript: String,
    val explanationPt: String,
    val expectedIntentIds: List<String> = emptyList(),
    val actualIntentIds: List<String> = emptyList(),
    val differencesPt: List<String> = emptyList(),
    val isNumericOnlyDifference: Boolean = false,
    val spelledOutDisplayEn: String? = null
)

/**
 * Deterministic comparator between a guided/reference English phrase and a student's
 * spoken or edited transcript. Reuses [TextNormalizer], [EnglishNumberNormalizer], and
 * [IntentAndEntityMatcher] directly with zero AI/LLM calls and zero artificial pronunciation scores.
 */
object GuidedPhraseMatcher {

    private val NEGATION_MARKERS: Set<String> = setOf(
        "not", "no", "without", "never", "neither", "none", "anymore", "don't", "cannot", "can't"
    )

    private val BENIGN_DETERMINERS_AND_POLITENESS: Set<String> = setOf(
        "a", "an", "the", "please", "thanks", "thank", "you", "so", "much",
        "hi", "hello", "hey", "ok", "okay", "alright", "uh", "um", "well", "just"
    )

    private val POLITE_REQUEST_EQUIVALENTS: Set<Set<String>> = setOf(
        setOf("can", "could", "may"),
        setOf("want", "would", "like", "need"),
        setOf("have", "get", "take", "order")
    )

    fun compare(
        scenario: CompiledScenario,
        expectedPhrase: String,
        transcript: String,
        currentNodeId: String,
        facts: Map<String, FactValue> = emptyMap(),
        isPartialFallback: Boolean = false
    ): GuidedPhraseMatchResult {
        val cleanExpected = expectedPhrase.trim()
        val cleanActual = transcript.trim()

        if (cleanActual.isBlank()) {
            return GuidedPhraseMatchResult(
                classification = PhraseMatchClassification.UNSUPPORTED,
                expectedPhrase = cleanExpected,
                actualTranscript = cleanActual,
                explanationPt = "Nenhuma frase em inglês foi transcrita ainda. Tente falar ou digitar.",
                differencesPt = listOf("Transcrição vazia.")
            )
        }

        val normExpected = TextNormalizer.normalizeAndValidate(
            rawText = cleanExpected,
            maxChars = scenario.limits.maxInputChars,
            maxSentences = scenario.limits.maxSentencesPerTurn
        )
        val normActual = TextNormalizer.normalizeAndValidate(
            rawText = cleanActual,
            maxChars = scenario.limits.maxInputChars,
            maxSentences = scenario.limits.maxSentencesPerTurn
        )

        if (normExpected !is NormalizationResult.Valid || normActual !is NormalizationResult.Valid) {
            return GuidedPhraseMatchResult(
                classification = PhraseMatchClassification.UNSUPPORTED,
                expectedPhrase = cleanExpected,
                actualTranscript = cleanActual,
                explanationPt = "A frase precisa de revisão antes do envio.",
                differencesPt = listOf("Formato fora do esperado para análise.")
            )
        }

        val expWords = normExpected.normalized.expandedTokens.filter { it.isWord }.map { it.text }
        val actWords = normActual.normalized.expandedTokens.filter { it.isWord }.map { it.text }
        val expCanonical = normExpected.normalized.canonicalWords
        val actCanonical = normActual.normalized.canonicalWords
        val expCanonTexts = expCanonical.map { it.text }
        val actCanonTexts = actCanonical.map { it.text }
        val spelledOutHint = EnglishNumberNormalizer.spelledOutDisplay(cleanActual, cleanExpected)

        // 0a. Exact expanded word match
        if (expWords == actWords && !isPartialFallback) {
            return GuidedPhraseMatchResult(
                classification = PhraseMatchClassification.EXACT_MATCH,
                expectedPhrase = cleanExpected,
                actualTranscript = cleanActual,
                explanationPt = "A transcrição corresponde exatamente à frase de referência.",
                spelledOutDisplayEn = spelledOutHint
            )
        }

        val expNums = expCanonical.filter { it.numericKind != null }
        val actNums = actCanonical.filter { it.numericKind != null }
        val numericPairsMatch = expNums.map { it.numericKind to it.canonicalNumericValue } ==
            actNums.map { it.numericKind to it.canonicalNumericValue }

        // 0b. Pure canonical equivalence (e.g., only numeric representation differs: "two" vs "2", "$15" vs "fifteen dollars")
        if (expCanonTexts == actCanonTexts && !isPartialFallback) {
            val numericDiffers = expCanonical.zip(actCanonical).any { (e, a) ->
                e.numericKind != null && e.rawText.lowercase() != a.rawText.lowercase()
            }
            return GuidedPhraseMatchResult(
                classification = PhraseMatchClassification.EQUIVALENT,
                expectedPhrase = cleanExpected,
                actualTranscript = cleanActual,
                explanationPt = if (numericDiffers) {
                    "Resposta compatível (mesmo significado numérico)."
                } else {
                    "Equivalente em significado e válida para este momento da conversa."
                },
                isNumericOnlyDifference = numericDiffers,
                spelledOutDisplayEn = spelledOutHint
            )
        }

        // 0c. Strict numeric conflict guard (e.g., two vs three, 15 vs 50, -5 vs 5, $15 vs €15, 2 vs 2nd)
        if (expNums.isNotEmpty() && actNums.isNotEmpty() && !numericPairsMatch) {
            val expSummary = expNums.joinToString(", ") { it.rawText }
            val actSummary = actNums.joinToString(", ") { it.rawText }
            return GuidedPhraseMatchResult(
                classification = PhraseMatchClassification.MEANING_MISMATCH,
                expectedPhrase = cleanExpected,
                actualTranscript = cleanActual,
                explanationPt = "Os números ou valores informados são diferentes da referência (\"$expSummary\" vs \"$actSummary\").",
                differencesPt = listOf("Número/valor diferente: esperado \"$expSummary\", transcrito \"$actSummary\"."),
                spelledOutDisplayEn = spelledOutHint
            )
        }

        val compatibleIntentIds = findNodeCompatibleIntents(scenario, currentNodeId, facts)
        val expInterp = IntentAndEntityMatcher.interpret(
            scenario = scenario,
            normalized = normExpected.normalized,
            currentNodeId = currentNodeId,
            compatibleIntentIds = compatibleIntentIds
        )
        val actInterp = IntentAndEntityMatcher.interpret(
            scenario = scenario,
            normalized = normActual.normalized,
            currentNodeId = currentNodeId,
            compatibleIntentIds = compatibleIntentIds
        )

        val expIntentIds = expInterp.acceptedIntents
            .filter { it.category != IntentCategory.GREETING }
            .map { it.intentId }
            .ifEmpty { expInterp.acceptedIntents.map { it.intentId } }
        val actIntentIds = actInterp.acceptedIntents
            .filter { it.category != IntentCategory.GREETING }
            .map { it.intentId }
            .ifEmpty { actInterp.acceptedIntents.map { it.intentId } }

        // 1. Strict polarity / negation divergence check
        val expNegCount = expWords.count { it in NEGATION_MARKERS } + expInterp.negatedEntities.size
        val actNegCount = actWords.count { it in NEGATION_MARKERS } + actInterp.negatedEntities.size
        if ((expNegCount == 0) != (actNegCount == 0)) {
            return GuidedPhraseMatchResult(
                classification = PhraseMatchClassification.MEANING_MISMATCH,
                expectedPhrase = cleanExpected,
                actualTranscript = cleanActual,
                explanationPt = "A polaridade mudou entre afirmação e negação (ex.: \"want\" vs \"don't want\"). Revise antes de enviar.",
                expectedIntentIds = expIntentIds,
                actualIntentIds = actIntentIds,
                differencesPt = listOf("Alteração de negação/polaridade na frase."),
                spelledOutDisplayEn = spelledOutHint
            )
        }

        // 2. Ambiguous / completely unsupported utterance check
        if (actInterp.ambiguousBetween.isNotEmpty() || actInterp.acceptedIntents.isEmpty()) {
            return GuidedPhraseMatchResult(
                classification = PhraseMatchClassification.UNSUPPORTED,
                expectedPhrase = cleanExpected,
                actualTranscript = cleanActual,
                explanationPt = "O motor não conseguiu reconhecer essa frase para o momento atual do diálogo. Revise ou edite a transcrição.",
                expectedIntentIds = expIntentIds,
                actualIntentIds = actIntentIds,
                differencesPt = buildList {
                    val missing = actInterp.missingRequiredEntities
                    if (missing.isNotEmpty()) {
                        add("Faltou informação esperada: ${missing.joinToString(", ")}.")
                    } else {
                        add("Palavras fora da cobertura esperada para esta resposta.")
                    }
                },
                spelledOutDisplayEn = spelledOutHint
            )
        }

        // 3. Reject fuzzy-typo coercion when comparing against an explicit guided reference phrase
        //    (lookalikes such as "coffee" vs "toffee" must never be marked EQUIVALENT).
        val actUsedTypo = actInterp.allEntityDebug.any { it.viaTypoCorrection }
        if (actUsedTypo) {
            return GuidedPhraseMatchResult(
                classification = PhraseMatchClassification.REVIEW_REQUIRED,
                expectedPhrase = cleanExpected,
                actualTranscript = cleanActual,
                explanationPt = "Uma palavra parecida foi detectada com grafia diferente da frase de referência. Confira a transcrição.",
                expectedIntentIds = expIntentIds,
                actualIntentIds = actIntentIds,
                differencesPt = listOf("Diferença lexical próxima à palavra de referência."),
                spelledOutDisplayEn = spelledOutHint
            )
        }

        // 4. Entity meaning conflict or substitution check (e.g., coffee vs tea, large vs small)
        val diffs = ArrayList<String>()
        var hasEntityMismatch = false
        val allEntityKeys = expInterp.activeEntities.keys union actInterp.activeEntities.keys
        for (key in allEntityKeys) {
            val eVal = expInterp.activeEntities[key]?.canonicalValue?.replace('_', ' ')
            val aVal = actInterp.activeEntities[key]?.canonicalValue?.replace('_', ' ')
            if (eVal != null && aVal != null && eVal != aVal) {
                hasEntityMismatch = true
                diffs.add("Você falou \"$aVal\" em vez de \"$eVal\".")
            } else if (eVal != null && aVal == null) {
                diffs.add("Faltou informar \"$eVal\" da frase de referência.")
            } else if (eVal == null && aVal != null) {
                diffs.add("Você incluiu \"$aVal\" além da frase de referência.")
            }
        }

        if (hasEntityMismatch) {
            return GuidedPhraseMatchResult(
                classification = PhraseMatchClassification.MEANING_MISMATCH,
                expectedPhrase = cleanExpected,
                actualTranscript = cleanActual,
                explanationPt = "O significado mudou em relação à frase sugerida. Confira se foi isso que você quis dizer.",
                expectedIntentIds = expIntentIds,
                actualIntentIds = actIntentIds,
                differencesPt = diffs,
                spelledOutDisplayEn = spelledOutHint
            )
        }

        // 5. Primary intent divergence check
        val samePrimaryIntent = expIntentIds.isNotEmpty() &&
            actIntentIds.isNotEmpty() &&
            expIntentIds.first() == actIntentIds.first()
        if (!samePrimaryIntent && expIntentIds.isNotEmpty()) {
            return GuidedPhraseMatchResult(
                classification = PhraseMatchClassification.MEANING_MISMATCH,
                expectedPhrase = cleanExpected,
                actualTranscript = cleanActual,
                explanationPt = "Sua resposta seguiu outro sentido em relação à frase sugerida.",
                expectedIntentIds = expIntentIds,
                actualIntentIds = actIntentIds,
                differencesPt = diffs + "O objetivo da resposta ficou diferente da frase sugerida.",
                spelledOutDisplayEn = spelledOutHint
            )
        }

        // If an entity was added or omitted (without contradicting existing entity), require explicit review
        if (diffs.isNotEmpty() || isPartialFallback) {
            if (isPartialFallback) {
                diffs.add("Transcrição obtida de prévia parcial — revise antes de enviar.")
            }
            return GuidedPhraseMatchResult(
                classification = PhraseMatchClassification.REVIEW_REQUIRED,
                expectedPhrase = cleanExpected,
                actualTranscript = cleanActual,
                explanationPt = "Entendemos sua intenção, mas há diferenças em relação à frase selecionada. Confira antes de enviar.",
                expectedIntentIds = expIntentIds,
                actualIntentIds = actIntentIds,
                differencesPt = diffs,
                spelledOutDisplayEn = spelledOutHint
            )
        }

        // 6. Token delta check on canonicalized tokens: allow only benign articles, politeness fillers,
        //    polite modal equivalents, or equivalent numeric representations.
        val nonBenignExtras = findNonBenignDiffTokens(expCanonTexts, actCanonTexts)
        if (nonBenignExtras.isNotEmpty()) {
            return GuidedPhraseMatchResult(
                classification = PhraseMatchClassification.REVIEW_REQUIRED,
                expectedPhrase = cleanExpected,
                actualTranscript = cleanActual,
                explanationPt = "A frase mantém a intenção principal, mas traz palavras diferentes. Confira antes de confirmar.",
                expectedIntentIds = expIntentIds,
                actualIntentIds = actIntentIds,
                differencesPt = listOf("Palavras diferentes: ${nonBenignExtras.joinToString(", ")}."),
                spelledOutDisplayEn = spelledOutHint
            )
        }

        val hadNumericNormDiff = expNums.isNotEmpty() && numericPairsMatch &&
            expNums.zip(actNums).any { (e, a) -> e.rawText.lowercase() != a.rawText.lowercase() }
        return GuidedPhraseMatchResult(
            classification = PhraseMatchClassification.EQUIVALENT,
            expectedPhrase = cleanExpected,
            actualTranscript = cleanActual,
            explanationPt = if (hadNumericNormDiff) {
                "Resposta compatível (mesmo significado numérico)."
            } else {
                "Equivalente em significado e válida para este momento da conversa."
            },
            expectedIntentIds = expIntentIds,
            actualIntentIds = actIntentIds,
            isNumericOnlyDifference = hadNumericNormDiff,
            spelledOutDisplayEn = spelledOutHint
        )
    }

    private fun findNonBenignDiffTokens(
        expWords: List<String>,
        actWords: List<String>
    ): List<String> {
        val expSet = expWords.toSet()
        val actSet = actWords.toSet()
        val symmetricDiff = (expSet - actSet) + (actSet - expSet)
        return symmetricDiff.filter { tok ->
            if (tok in BENIGN_DETERMINERS_AND_POLITENESS) return@filter false
            val coveredByModalGroup = POLITE_REQUEST_EQUIVALENTS.any { group ->
                tok in group && group.any { it in expSet } && group.any { it in actSet }
            }
            !coveredByModalGroup
        }.sorted()
    }

    private fun findNodeCompatibleIntents(
        scenario: CompiledScenario,
        nodeId: String,
        facts: Map<String, FactValue>
    ): Set<String> {
        val ids = LinkedHashSet<String>()
        for (t in scenario.transitions) {
            if (t.auto || t.intentId == null) continue
            if (CompiledScenario.WILDCARD_FROM !in t.fromNodes && nodeId !in t.fromNodes) continue
            if (t.whenPredicate == null ||
                com.falaup.dialogue.runtime.PredicateEvaluator.evaluate(t.whenPredicate, facts, emptySet(), t.intentId, nodeId)
            ) {
                ids.add(t.intentId)
            }
        }
        return ids
    }
}
