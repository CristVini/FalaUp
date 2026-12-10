package com.falaup.dialogue.language

import com.falaup.dialogue.content.CompiledPattern
import com.falaup.dialogue.content.CompiledScenario
import com.falaup.dialogue.content.IntentCategory
import com.falaup.dialogue.content.IntentDef
import com.falaup.dialogue.content.PatternToken
import com.falaup.dialogue.contract.CandidateScoreDebug
import com.falaup.dialogue.contract.ExtractedEntityDebug
import com.falaup.dialogue.contract.TextSpan
import kotlin.math.abs
import kotlin.math.min

data class ExtractedEntity(
    val entityType: String,
    val canonicalValue: String,
    val evidenceText: String,
    val span: TextSpan,
    val tokenStart: Int,
    val tokenEndExclusive: Int,
    val clauseIndex: Int,
    val negated: Boolean = false,
    val viaTypoCorrection: Boolean = false,
    val isAbsenceAlias: Boolean = false
)

data class IntentMatch(
    val intentId: String,
    val category: IntentCategory,
    val score: Int,
    val matchedPattern: String,
    val entities: Map<String, ExtractedEntity>,
    val clauseIndex: Int
)

data class InterpretationResult(
    val acceptedIntents: List<IntentMatch>,
    val activeEntities: Map<String, ExtractedEntity>,
    val negatedEntities: List<ExtractedEntity>,
    val allEntityDebug: List<ExtractedEntityDebug>,
    val candidateDebug: List<CandidateScoreDebug>,
    val practicedTerms: List<String>,
    val ambiguousBetween: List<String> = emptyList(),
    val missingRequiredEntities: List<String> = emptyList()
)

object IntentAndEntityMatcher {

    const val SCORE_FULL_PATTERN = 60
    const val SCORE_REQUIRED_ENTITY = 20
    const val SCORE_NODE_COMPATIBLE = 15
    const val SCORE_AUX_EACH = 5
    const val SCORE_AUX_CAP = 10
    const val ACCEPT_THRESHOLD = 75
    const val CONFLICT_MARGIN = 15

    /**
     * Soft polite/discourse fillers that may surround a full pattern without
     * turning an unrelated sentence into a false match.
     */
    private val SOFT_FILLERS: Set<String> = setOf(
        "please", "thanks", "thank", "you", "so", "much", "um", "uh", "hmm",
        "well", "oh", "ah", "okay", "ok", "alright", "actually", "just",
        "maybe", "perhaps", "sorry", "excuse", "me", "hi", "hello", "hey",
        "sir", "ma'am", "also", "and", "then", "today", "now", "here", "there",
        "very", "really", "sure", "definitely", "totally", "of", "course"
    )

    /**
     * Reviewed high-confidence common learner typo dictionary (never alters numbers/negations/short words).
     */
    private val REVIEWED_TYPOS: Map<String, String> = mapOf(
        "coffe" to "coffee",
        "cofee" to "coffee",
        "coffees" to "coffee",
        "lattee" to "latte",
        "lattes" to "latte",
        "capuccino" to "cappuccino",
        "cappucino" to "cappuccino",
        "expresso" to "espresso",
        "meduim" to "medium",
        "midium" to "medium",
        "pasport" to "passport",
        "passprt" to "passport",
        "windw" to "window",
        "windo" to "window",
        "aisel" to "aisle",
        "bagage" to "baggage",
        "lugage" to "luggage",
        "suitcse" to "suitcase",
        "receit" to "receipt",
        "reciept" to "receipt",
        "resturant" to "restaurant",
        "vacaton" to "vacation",
        "experiance" to "experience",
        "intervew" to "interview",
        "tomorow" to "tomorrow",
        "yesterdy" to "yesterday",
        "symtoms" to "symptoms",
        "headche" to "headache",
        "medecine" to "medicine",
        "utilites" to "utilities",
        "brekfast" to "breakfast",
        "reservaton" to "reservation",
        "takeway" to "takeaway",
        "alergy" to "allergy",
        "alergic" to "allergic",
        "allergies" to "allergy",
        "croisant" to "croissant",
        "salmn" to "salmon",
        "vegitarian" to "vegetarian",
        "bording" to "boarding",
        "departre" to "departure",
        "linkdin" to "linkedin",
        "neigborhood" to "neighborhood",
        "neighbourhood" to "neighborhood"
    )

    /** Tokens NEVER eligible for fuzzy Levenshtein matching. */
    private val PROTECTED_TOKENS: Set<String> = setOf(
        "not", "no", "without", "never", "neither", "none", "anymore", "yes",
        "true", "false", "cancel", "change", "instead", "cash", "card",
        "small", "large", "window", "aisle", "here", "there", "toffee",
        "latter", "later", "price", "prize", "suite", "sweet", "plane", "plain"
    )

    fun interpret(
        scenario: CompiledScenario,
        normalized: NormalizedInput,
        currentNodeId: String,
        compatibleIntentIds: Set<String>
    ): InterpretationResult {
        val vocabTerms = buildScenarioVocabulary(scenario)
        val allExtracted = ArrayList<ExtractedEntity>()
        val allDebugEntities = ArrayList<ExtractedEntityDebug>()
        val candidateDebug = ArrayList<CandidateScoreDebug>()
        val clauseMatches = ArrayList<IntentMatch>()
        val missingEntitiesGlobal = LinkedHashSet<String>()
        val practicedTerms = LinkedHashSet<String>()

        // Normalize safe typos on a per-clause canonical token view (rawText stays untouched!)
        val correctedClauses = normalized.clauses.mapIndexed { cIdx, clause ->
            val canonWords = clause.canonicalWords.ifEmpty {
                clause.wordTokens.map { tok ->
                    CanonicalToken(
                        text = tok.text,
                        rawText = tok.rawText,
                        span = tok.span,
                        isWord = tok.isWord,
                        isNumber = tok.isNumber
                    )
                }
            }
            val correctedWords = canonWords.map { tok ->
                val (mapped, wasTypo) = resolveSafeTypo(tok, vocabTerms)
                CorrectedToken(tok, mapped, wasTypo)
            }
            val extracted = extractEntitiesInClause(scenario, correctedWords, cIdx)
            allExtracted.addAll(extracted)
            extracted.forEach { e ->
                allDebugEntities.add(
                    ExtractedEntityDebug(
                        entityType = e.entityType,
                        canonicalValue = e.canonicalValue,
                        evidenceText = e.evidenceText,
                        negated = e.negated,
                        viaTypoCorrection = e.viaTypoCorrection
                    )
                )
                if (!e.negated && !e.isAbsenceAlias) {
                    practicedTerms.add(e.canonicalValue)
                }
            }
            correctedWords to extracted
        }

        // Collect target vocabulary matched on exact token boundaries across non-negated tokens
        val allWordTexts = correctedClauses.flatMap { (cw, _) -> cw.map { it.norm } }
        for (target in scenario.targetVocabulary) {
            val targetToks = TextNormalizer.normalizeStaticTokens(target)
            if (targetToks.isNotEmpty() && containsTokenSequence(allWordTexts, targetToks)) {
                practicedTerms.add(target)
            }
        }

        // Resolve negated vs affirmed entities across clauses (`not a latte, a tea` -> tea only!)
        val negatedEntities = allExtracted.filter { it.negated }
        val activeEntities = LinkedHashMap<String, ExtractedEntity>()
        for (ent in allExtracted) {
            if (!ent.negated) {
                // Later clause (e.g. after `but`/`actually`/comma) supersedes earlier value of same entity
                activeEntities[ent.entityType] = ent
            } else {
                val prev = activeEntities[ent.entityType]
                if (prev != null && prev.canonicalValue == ent.canonicalValue && ent.clauseIndex >= prev.clauseIndex) {
                    activeEntities.remove(ent.entityType)
                }
            }
        }

        // Evaluate every clause independently first for clean multi-intent support
        correctedClauses.forEachIndexed { cIdx, (words, clauseEnts) ->
            val clauseActive = LinkedHashMap<String, ExtractedEntity>()
            for (e in clauseEnts) {
                if (!e.negated) clauseActive[e.entityType] = e
            }
            val clauseHasOnlyNegation = clauseEnts.isNotEmpty() && clauseEnts.all { it.negated }

            val scoredInClause = ArrayList<IntentMatch>()
            for (intent in scenario.intents.values) {
                val res = scoreIntentOnTokens(
                    intent = intent,
                    words = words,
                    clauseEntities = clauseEnts,
                    activeEntities = clauseActive,
                    isNodeCompatible = intent.id in compatibleIntentIds,
                    clauseIndex = cIdx,
                    clauseHasOnlyNegation = clauseHasOnlyNegation
                )
                if (res.debug != null) candidateDebug.add(res.debug)
                if (res.missingEntities.isNotEmpty() && intent.id in compatibleIntentIds) {
                    missingEntitiesGlobal.addAll(res.missingEntities)
                }
                if (res.match != null) scoredInClause.add(res.match)
            }

            // Pick best winner(s) in this clause
            if (scoredInClause.isNotEmpty()) {
                val isContrastClause = normalized.clauses.getOrNull(cIdx)?.startsWithContrast == true
                val sorted = scoredInClause.sortedWith(
                    compareByDescending<IntentMatch> { m ->
                        when (m.category) {
                            IntentCategory.CANCEL -> 4
                            IntentCategory.HELP -> 3
                            IntentCategory.LATERAL_QUESTION -> 2
                            IntentCategory.GREETING -> 0
                            else -> 1
                        }
                    }
                        .thenByDescending { it.intentId in compatibleIntentIds }
                        .thenByDescending { it.score }
                        .thenByDescending { it.entities.size }
                        .thenByDescending { if (isContrastClause && it.category == IntentCategory.CORRECTION) 1 else 0 }
                        .thenByDescending { priorityTier(it.category) }
                        .thenBy { it.intentId }
                )
                val best = sorted.first()
                // Check for close conflicting runner-up in the same priority tier (ignoring strict single-slot subsets)
                val bestIsCompatible = best.intentId in compatibleIntentIds
                val conflicting = sorted.drop(1).firstOrNull { other ->
                    val otherIsCompatible = other.intentId in compatibleIntentIds
                    val isStrictSubset = best.entities.size > other.entities.size &&
                        best.entities.keys.containsAll(other.entities.keys)
                    !(bestIsCompatible && !otherIsCompatible) &&
                        !isStrictSubset &&
                        other.intentId != best.intentId &&
                        priorityTier(other.category) == priorityTier(best.category) &&
                        intentsConflict(scenario, best, other) &&
                        (best.score - other.score) < CONFLICT_MARGIN
                }
                if (conflicting != null) {
                    return InterpretationResult(
                        acceptedIntents = emptyList(),
                        activeEntities = emptyMap(),
                        negatedEntities = negatedEntities,
                        allEntityDebug = allDebugEntities,
                        candidateDebug = candidateDebug,
                        practicedTerms = practicedTerms.toList(),
                        ambiguousBetween = listOf(best.intentId, conflicting.intentId)
                    )
                }
                if (best.score >= ACCEPT_THRESHOLD) {
                    clauseMatches.add(best)
                    // Allow non-conflicting secondary intent in the same clause (e.g., greeting prefix)
                    for (other in sorted.drop(1)) {
                        if (other.score >= ACCEPT_THRESHOLD &&
                            !intentsConflict(scenario, best, other) &&
                            other.category != best.category &&
                            (other.category == IntentCategory.GREETING || other.category == IntentCategory.LATERAL_QUESTION)
                        ) {
                            clauseMatches.add(other)
                        }
                    }
                }
            }
        }

        // Handle contrast-correction fallback when a negated clause is followed by a bare replacement entity:
        // e.g., "Not a latte, a tea." -> clause 0 negates drink=latte, clause 1 has active drink=tea.
        if (clauseMatches.isEmpty() && activeEntities.isNotEmpty() && negatedEntities.isNotEmpty()) {
            val correctionCandidates = ArrayList<IntentMatch>()
            for (intent in scenario.intents.values) {
                if (intent.id !in compatibleIntentIds) continue
                if (intent.category == IntentCategory.CANCEL || intent.category == IntentCategory.HELP) continue
                if (intent.requires.isNotEmpty() && intent.requires.all { it in activeEntities }) {
                    val onlySupportedWords = correctedClauses.all { (cw, ce) ->
                        val covered = BooleanArray(cw.size)
                        ce.forEach { e -> for (k in e.tokenStart until e.tokenEndExclusive) covered[k] = true }
                        cw.indices.all { idx ->
                            covered[idx] || cw[idx].norm in SOFT_FILLERS ||
                                cw[idx].norm in TextNormalizer.NEGATION_WORDS ||
                                cw[idx].norm in setOf("a", "an", "the", "i", "want", "would", "like", "make", "it", "one")
                        }
                    }
                    if (onlySupportedWords) {
                        val score = SCORE_FULL_PATTERN + SCORE_REQUIRED_ENTITY + SCORE_NODE_COMPATIBLE
                        correctionCandidates.add(
                            IntentMatch(
                                intentId = intent.id,
                                category = intent.category,
                                score = score,
                                matchedPattern = "<negation-replacement:${intent.requires.joinToString(",")}>",
                                entities = activeEntities.toMap(),
                                clauseIndex = correctedClauses.lastIndex
                            )
                        )
                        candidateDebug.add(
                            CandidateScoreDebug(intent.id, score, "<negation-replacement>")
                        )
                    }
                }
            }
            if (correctionCandidates.size == 1) {
                clauseMatches.add(correctionCandidates.first())
            } else if (correctionCandidates.size > 1) {
                val sorted = correctionCandidates.sortedByDescending { it.entities.size }
                if (sorted[0].entities.size > sorted[1].entities.size) {
                    clauseMatches.add(sorted[0])
                }
            }
        }

        // Also handle rich multi-slot utterances spanning one clause like:
        // "I'd like two large coffees with oat milk, to go." -> inject all active non-negated entities into matched primary intent!
        val mergedMatches = deduplicateAndOrderMatches(scenario, clauseMatches, activeEntities)

        // Semantic priority check: if CANCEL is accepted, suppress incompatible affirmative intents in same turn
        val hasCancel = mergedMatches.any { it.category == IntentCategory.CANCEL }
        val finalMatches = if (hasCancel) {
            mergedMatches.filter { it.category == IntentCategory.CANCEL }
        } else {
            // Check cross-clause conflict between same-tier intents
            val filtered = ArrayList<IntentMatch>()
            for (m in mergedMatches) {
                val clash = filtered.firstOrNull { existing ->
                    intentsConflict(scenario, existing, m) && existing.intentId != m.intentId
                }
                if (clash == null) {
                    filtered.add(m)
                } else if (priorityTier(m.category) > priorityTier(clash.category) ||
                    (m.clauseIndex > clash.clauseIndex && normalized.clauses.getOrNull(m.clauseIndex)?.startsWithContrast == true)
                ) {
                    filtered.remove(clash)
                    filtered.add(m)
                }
            }
            filtered
        }

        // Never leave active entities when ONLY negated entities existed or no intent accepted
        val finalActiveEntities = if (finalMatches.isEmpty()) emptyMap() else activeEntities

        return InterpretationResult(
            acceptedIntents = finalMatches,
            activeEntities = finalActiveEntities,
            negatedEntities = negatedEntities,
            allEntityDebug = allDebugEntities,
            candidateDebug = candidateDebug,
            practicedTerms = practicedTerms.toList(),
            missingRequiredEntities = if (finalMatches.isEmpty()) missingEntitiesGlobal.toList() else emptyList()
        )
    }

    private data class CorrectedToken(
        val original: CanonicalToken,
        val norm: String,
        val viaTypo: Boolean
    )

    private data class SingleScoreOutcome(
        val match: IntentMatch?,
        val debug: CandidateScoreDebug?,
        val missingEntities: List<String> = emptyList()
    )

    private fun priorityTier(category: IntentCategory): Int = when (category) {
        IntentCategory.CANCEL -> 5
        IntentCategory.CORRECTION -> 4
        IntentCategory.HELP -> 3
        IntentCategory.NORMAL -> 2
        IntentCategory.LATERAL_QUESTION -> 1
        IntentCategory.GREETING -> 0
    }

    private fun intentsConflict(
        scenario: CompiledScenario,
        a: IntentMatch,
        b: IntentMatch
    ): Boolean {
        if (a.intentId == b.intentId) return false
        val defA = scenario.intents[a.intentId] ?: return true
        val defB = scenario.intents[b.intentId] ?: return true
        if (b.intentId in defA.conflictsWith || a.intentId in defB.conflictsWith) return true
        if (defA.category == IntentCategory.GREETING || defB.category == IntentCategory.GREETING) return false
        if (defA.category == IntentCategory.LATERAL_QUESTION && defB.category == IntentCategory.NORMAL) return false
        if (defB.category == IntentCategory.LATERAL_QUESTION && defA.category == IntentCategory.NORMAL) return false
        if (defA.category == IntentCategory.CANCEL || defB.category == IntentCategory.CANCEL) return true
        // Two NORMAL intents on different clauses setting disjoint required entities are compatible (e.g., drink + service)
        if (a.clauseIndex != b.clauseIndex) {
            val overlap = defA.requires.toSet() intersect defB.requires.toSet()
            return overlap.isNotEmpty()
        }
        return true
    }

    private fun deduplicateAndOrderMatches(
        scenario: CompiledScenario,
        matches: List<IntentMatch>,
        allActiveEntities: Map<String, ExtractedEntity>
    ): List<IntentMatch> {
        val byId = LinkedHashMap<String, IntentMatch>()
        for (m in matches) {
            val existing = byId[m.intentId]
            val enriched = if (m.category == IntentCategory.NORMAL || m.category == IntentCategory.CORRECTION) {
                m.copy(entities = allActiveEntities + m.entities)
            } else m
            if (existing == null || enriched.clauseIndex >= existing.clauseIndex) {
                byId[m.intentId] = enriched
            }
        }
        // Order: greetings silently allowed first or folded; primary transitions in priority tier order; lateral questions last
        return byId.values.sortedWith(
            compareByDescending<IntentMatch> {
                when (it.category) {
                    IntentCategory.CANCEL -> 10
                    IntentCategory.CORRECTION -> 9
                    IntentCategory.HELP -> 8
                    IntentCategory.NORMAL -> 7
                    IntentCategory.LATERAL_QUESTION -> 5
                    IntentCategory.GREETING -> 4
                }
            }.thenBy { it.clauseIndex }
                .thenBy { scenario.intents.keys.indexOf(it.intentId) }
        )
    }

    private fun extractEntitiesInClause(
        scenario: CompiledScenario,
        words: List<CorrectedToken>,
        clauseIndex: Int
    ): List<ExtractedEntity> {
        val found = ArrayList<ExtractedEntity>()
        val used = BooleanArray(words.size)

        // Collect all entity aliases across all domains, longest token sequence first, absence aliases prioritized!
        val allAliases = scenario.entities.values.flatMap { def ->
            def.compiledAliases.map { alias -> def.name to alias }
        }.sortedWith(
            compareByDescending<Pair<String, com.falaup.dialogue.content.EntityAliasEntry>> { it.second.normalizedAliasTokens.size }
                .thenByDescending { if (it.second.isAbsenceAlias) 1 else 0 }
                .thenBy { it.first }
        )

        var i = 0
        while (i < words.size) {
            if (used[i]) {
                i++
                continue
            }
            var matched = false
            for ((entityName, alias) in allAliases) {
                val aToks = alias.normalizedAliasTokens
                if (aToks.isEmpty() || i + aToks.size > words.size) continue
                var ok = true
                var anyTypo = false
                for (k in aToks.indices) {
                    if (used[i + k] || words[i + k].norm != aToks[k]) {
                        ok = false
                        break
                    }
                    if (words[i + k].viaTypo) anyTypo = true
                }
                if (!ok) continue

                // Guard against substring/context traps: "go to the airport" must NEVER match "to go"
                // (already handled by exact token order ["to", "go"]), and bare "here" in "here is my passport"
                // should not be forced unless entity alias matches exact token boundaries.
                val negated = !alias.isAbsenceAlias && isPrecededByNegation(words, i)
                val firstTok = words[i].original
                val lastTok = words[i + aToks.size - 1].original
                val evidenceText = (i until i + aToks.size).joinToString(" ") { words[it].original.rawText }
                found.add(
                    ExtractedEntity(
                        entityType = entityName,
                        canonicalValue = alias.canonicalValue,
                        evidenceText = evidenceText,
                        span = TextSpan(firstTok.span.start, lastTok.span.endExclusive),
                        tokenStart = i,
                        tokenEndExclusive = i + aToks.size,
                        clauseIndex = clauseIndex,
                        negated = negated,
                        viaTypoCorrection = anyTypo,
                        isAbsenceAlias = alias.isAbsenceAlias
                    )
                )
                for (k in aToks.indices) used[i + k] = true
                i += aToks.size
                matched = true
                break
            }
            if (!matched) i++
        }

        // Also support integer entities when declared in facts (e.g., `quantity`) via canonical CARDINAL tokens only
        val quantityFact = scenario.facts["quantity"]
        if (quantityFact != null && found.none { it.entityType == "quantity" }) {
            val minAllowed = quantityFact.minInt ?: 1L
            val maxAllowed = quantityFact.maxInt ?: 99L
            for (idx in words.indices) {
                if (used[idx]) continue
                val orig = words[idx].original
                if (orig.numericKind == NumericKind.CARDINAL && !orig.isNegativeNumber) {
                    val n = orig.canonicalNumericValue?.toLongOrNull()
                    if (n != null && n in minAllowed..maxAllowed) {
                        found.add(
                            ExtractedEntity(
                                entityType = "quantity",
                                canonicalValue = n.toString(),
                                evidenceText = orig.rawText,
                                span = orig.span,
                                tokenStart = idx,
                                tokenEndExclusive = idx + 1,
                                clauseIndex = clauseIndex,
                                negated = isPrecededByNegation(words, idx)
                            )
                        )
                        break
                    }
                }
            }
        }
        return found
    }

    private fun isPrecededByNegation(words: List<CorrectedToken>, startIdx: Int): Boolean {
        val windowStart = (startIdx - 4).coerceAtLeast(0)
        for (j in startIdx - 1 downTo windowStart) {
            val w = words[j].norm
            if (w in setOf("not", "no", "without", "never", "neither")) {
                return true
            }
            if (w in setOf("instead", "but", "want", "like", "have", "get", "prefer") && j > windowStart) {
                // Keep scanning across "want/like/have/get" to catch "do not want a latte"!
                continue
            }
        }
        return false
    }

    private fun scoreIntentOnTokens(
        intent: IntentDef,
        words: List<CorrectedToken>,
        clauseEntities: List<ExtractedEntity>,
        activeEntities: Map<String, ExtractedEntity>,
        isNodeCompatible: Boolean,
        clauseIndex: Int,
        clauseHasOnlyNegation: Boolean
    ): SingleScoreOutcome {
        // Affirmative intent requiring an entity MUST NOT fire if that entity is exclusively negated in this clause
        if (intent.category != IntentCategory.CANCEL && intent.requires.isNotEmpty()) {
            val negatedTypes = clauseEntities.filter { it.negated }.map { it.entityType }.toSet()
            val blocked = intent.requires.any { req -> req in negatedTypes && req !in activeEntities }
            if (blocked) {
                return SingleScoreOutcome(
                    match = null,
                    debug = CandidateScoreDebug(intent.id, 0, "", "entidade negada")
                )
            }
            if (clauseHasOnlyNegation) {
                return SingleScoreOutcome(
                    match = null,
                    debug = CandidateScoreDebug(intent.id, 0, "", "oração apenas negativa")
                )
            }
        }

        // Prevent affirmative patterns from firing on negated clause ("i do not want a coffee", "no thanks")
        // unless the pattern itself explicitly contains a negation token or absence entity!
        val clauseHasNegationWord = words.any { it.norm in setOf("not", "no", "never", "anymore", "neither") }
        val clauseHasOnlyAbsenceNegation = clauseEntities.any { it.isAbsenceAlias } &&
            words.count { it.norm in setOf("not", "no", "without", "never", "anymore") } <=
            clauseEntities.count { it.isAbsenceAlias }

        var bestMatch: IntentMatch? = null
        var bestPatternRaw = ""
        var missingReq = emptyList<String>()

        for (pattern in intent.patterns) {
            val patternHasNeg = pattern.tokens.any {
                it is PatternToken.Literal && it.token in setOf("not", "no", "never", "without", "anymore", "cancel")
            }
            val patternUsesAbsence = pattern.tokens.any {
                it is PatternToken.EntitySlot && clauseEntities.any { e -> e.entityType == it.entityName && e.isAbsenceAlias }
            }
            if (clauseHasNegationWord && !patternHasNeg && !clauseHasOnlyAbsenceNegation && !patternUsesAbsence) {
                continue
            }

            val hit = matchPatternAgainstClause(pattern, words, clauseEntities)
            if (hit != null) {
                val missing = intent.requires.filter { it !in hit.boundEntities && it !in activeEntities }
                if (missing.isNotEmpty()) {
                    missingReq = missing
                    continue
                }
                var score = SCORE_FULL_PATTERN
                if (intent.requires.isNotEmpty()) {
                    score += SCORE_REQUIRED_ENTITY
                } else if (hit.exactFullCoverage) {
                    // Zero-entity complete utterances ("yes that is right", "how much is it", "cancel my order")
                    // gain structural completeness credit so compatible nodes clear 75 cleanly.
                    score += 15
                }
                if (isNodeCompatible) {
                    score += SCORE_NODE_COMPATIBLE
                }
                val auxHits = words.count { it.norm in intent.auxTokens }
                score += min(auxHits * SCORE_AUX_EACH, SCORE_AUX_CAP)

                // Prefer patterns that explicitly bind MORE entity slots (avoid 1-slot sub-pattern shadowing a full multi-slot pattern)
                if (hit.boundEntities.size > 1) score += min((hit.boundEntities.size - 1) * 10, 20)
                if (!hit.exactFullCoverage) {
                    // Slight penalty when extra non-filler tokens existed; reject if residual words are unaccounted
                    score -= hit.residualPenalty
                }

                if (bestMatch == null || score > bestMatch.score) {
                    bestPatternRaw = pattern.raw
                    bestMatch = IntentMatch(
                        intentId = intent.id,
                        category = intent.category,
                        score = score,
                        matchedPattern = pattern.raw,
                        entities = activeEntities + hit.boundEntities,
                        clauseIndex = clauseIndex
                    )
                }
            }
        }

        if (bestMatch != null) {
            return SingleScoreOutcome(
                match = bestMatch,
                debug = CandidateScoreDebug(intent.id, bestMatch.score, bestPatternRaw)
            )
        }
        return SingleScoreOutcome(
            match = null,
            debug = if (missingReq.isNotEmpty()) {
                CandidateScoreDebug(intent.id, 0, "", "entidade ausente: ${missingReq.joinToString(",")}")
            } else null,
            missingEntities = missingReq
        )
    }

    private data class PatternHit(
        val boundEntities: Map<String, ExtractedEntity>,
        val exactFullCoverage: Boolean,
        val residualPenalty: Int
    )

    private fun matchPatternAgainstClause(
        pattern: CompiledPattern,
        words: List<CorrectedToken>,
        clauseEntities: List<ExtractedEntity>
    ): PatternHit? {
        val pToks = pattern.tokens
        if (pToks.isEmpty() || words.isEmpty()) return null

        val activeClauseEnts = clauseEntities.filter { !it.negated }

        // Try matching starting at every valid word offset (subsequence with contiguous tokens)
        for (start in words.indices) {
            val bound = LinkedHashMap<String, ExtractedEntity>()
            var wIdx = start
            var ok = true
            val consumed = BooleanArray(words.size)

            for (pTok in pToks) {
                if (wIdx >= words.size) {
                    ok = false
                    break
                }
                when (pTok) {
                    is PatternToken.Literal -> {
                        if (words[wIdx].norm == pTok.token) {
                            consumed[wIdx] = true
                            wIdx++
                        } else {
                            ok = false
                            break
                        }
                    }

                    is PatternToken.EntitySlot -> {
                        val ent = activeClauseEnts.firstOrNull {
                            it.entityType == pTok.entityName && it.tokenStart == wIdx
                        }
                        if (ent != null) {
                            bound[ent.entityType] = ent
                            for (k in ent.tokenStart until ent.tokenEndExclusive) consumed[k] = true
                            wIdx = ent.tokenEndExclusive
                        } else {
                            ok = false
                            break
                        }
                    }
                }
            }
            if (!ok) continue

            // Check residual words outside the matched pattern span!
            // Extra recognized scenario entities (e.g. `with oat milk`, `to go`, `two`) + polite fillers are allowed.
            // Unrecognized out-of-domain content words MUST reject short/ambiguous patterns!
            val entityCovered = BooleanArray(words.size)
            activeClauseEnts.forEach { e ->
                for (k in e.tokenStart until e.tokenEndExclusive) entityCovered[k] = true
            }
            val connectorFillers = setOf("a", "an", "the", "with", "for", "and", "to", "in", "on", "of", "my", "this", "that", "it", "is", "are", "i", "we", "me")
            var unknownResiduals = 0
            for (idx in words.indices) {
                if (consumed[idx]) continue
                if (entityCovered[idx]) continue
                val w = words[idx].norm
                if (w in SOFT_FILLERS) continue
                // Connector words immediately adjacent to an extra active entity (like `with` before `oat milk`) are accounted for
                val nearExtraEntity = w in connectorFillers && (
                    (idx + 1 < words.size && entityCovered[idx + 1]) ||
                        (idx + 2 < words.size && entityCovered[idx + 2]) ||
                        (idx - 1 >= 0 && entityCovered[idx - 1])
                    )
                if (nearExtraEntity) continue
                unknownResiduals++
            }

            // Anti-false-positive rule (Section 9.3): residual meaningful words must not be blindly ignored!
            val maxAllowedResiduals = when {
                pToks.size >= 4 -> 2
                pToks.size == 3 && bound.isNotEmpty() -> 1
                pToks.size == 2 && bound.isNotEmpty() -> 1
                else -> 0
            }
            if (unknownResiduals > maxAllowedResiduals) continue

            val penalty = unknownResiduals * 12
            return PatternHit(
                boundEntities = bound,
                exactFullCoverage = unknownResiduals == 0,
                residualPenalty = penalty
            )
        }
        return null
    }

    private fun buildScenarioVocabulary(scenario: CompiledScenario): Set<String> {
        val vocab = LinkedHashSet<String>()
        for (entity in scenario.entities.values) {
            for (alias in entity.compiledAliases) {
                for (tok in alias.normalizedAliasTokens) {
                    if (tok.length >= 5 && tok !in PROTECTED_TOKENS && tok.all { it.isLetter() }) {
                        vocab.add(tok)
                    }
                }
            }
        }
        for (intent in scenario.intents.values) {
            for (pat in intent.patterns) {
                for (pt in pat.tokens) {
                    if (pt is PatternToken.Literal && pt.token.length >= 5 &&
                        pt.token !in PROTECTED_TOKENS && pt.token.all { it.isLetter() }
                    ) {
                        vocab.add(pt.token)
                    }
                }
            }
        }
        return vocab
    }

    /**
     * Safe typo correction (Section 5.5):
     * 1) Reviewed typo dictionary for exact scenario tokens.
     * 2) Levenshtein <= 1 ONLY when length >= 5, alphabetic, not protected, not already in vocab,
     *    and there is a UNIQUE candidate in scenario vocabulary.
     */
    fun resolveSafeTypo(token: CanonicalToken, scenarioVocab: Set<String>): Pair<String, Boolean> {
        val raw = token.text
        if (token.isNumber || token.numericKind != null || raw in PROTECTED_TOKENS || raw in scenarioVocab || raw.any { !it.isLetter() }) {
            return raw to false
        }
        val dictHit = REVIEWED_TYPOS[raw]
        if (dictHit != null && (dictHit in scenarioVocab || dictHit.length >= 4)) {
            return dictHit to true
        }
        if (raw.length < 5) return raw to false

        var best: String? = null
        var matchCount = 0
        for (candidate in scenarioVocab) {
            if (abs(candidate.length - raw.length) > 1) continue
            if (levenshteinAtMostOne(raw, candidate)) {
                best = candidate
                matchCount++
                if (matchCount > 1) return raw to false // Ambiguous: never guess!
            }
        }
        return if (matchCount == 1 && best != null) best to true else raw to false
    }

    fun resolveSafeTypo(token: Token, scenarioVocab: Set<String>): Pair<String, Boolean> =
        resolveSafeTypo(
            CanonicalToken(
                text = token.text,
                rawText = token.rawText,
                span = token.span,
                isWord = token.isWord,
                isNumber = token.isNumber
            ),
            scenarioVocab
        )

    fun levenshteinAtMostOne(a: String, b: String): Boolean {
        val la = a.length
        val lb = b.length
        if (abs(la - lb) > 1) return false
        if (a == b) return true
        var i = 0
        var j = 0
        var diffs = 0
        while (i < la && j < lb) {
            if (a[i] == b[j]) {
                i++
                j++
            } else {
                diffs++
                if (diffs > 1) return false
                when {
                    la > lb -> i++
                    lb > la -> j++
                    else -> {
                        i++
                        j++
                    }
                }
            }
        }
        if (i < la || j < lb) diffs++
        return diffs <= 1
    }

    private fun containsTokenSequence(haystack: List<String>, needle: List<String>): Boolean {
        if (needle.isEmpty() || needle.size > haystack.size) return false
        for (i in 0..(haystack.size - needle.size)) {
            var ok = true
            for (k in needle.indices) {
                if (haystack[i + k] != needle[k]) {
                    ok = false
                    break
                }
            }
            if (ok) return true
        }
        return false
    }
}
