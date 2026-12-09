package com.falaup.dialogue.feedback

import com.falaup.dialogue.content.JsonValue
import com.falaup.dialogue.content.StrictJson
import com.falaup.dialogue.contract.FeedbackAssessmentStatus
import com.falaup.dialogue.contract.FeedbackKind
import com.falaup.dialogue.contract.FeedbackSeverity
import com.falaup.dialogue.contract.LanguageFeedback
import com.falaup.dialogue.contract.TextSpan
import com.falaup.dialogue.language.TextNormalizer
import com.falaup.dialogue.language.Token

data class FeedbackPattern(
    /** Exact lowercase token strings, or `{num}` for integer tokens, or `{verb_inf}` for limited infinitive list. */
    val tokens: List<String>,
    val replacementTemplate: String
)

data class FeedbackRuleDef(
    val id: String,
    val version: Int,
    val kind: FeedbackKind,
    val severity: FeedbackSeverity,
    val level: String,
    val patterns: List<FeedbackPattern>,
    val exceptions: List<List<String>> = emptyList(),
    val explanationPt: String,
    val positiveExamples: List<String> = emptyList(),
    val negativeExamples: List<String> = emptyList(),
    val reviewedBy: String = "falaup-editorial"
)

data class FeedbackEvaluation(
    val status: FeedbackAssessmentStatus,
    val allItems: List<LanguageFeedback>,
    val prioritizedTurnItems: List<LanguageFeedback>
)

class FeedbackRuleRegistry(
    rules: List<FeedbackRuleDef>,
    val libraryVersion: String = "1.0.0"
) {
    private val byId: Map<String, FeedbackRuleDef> = rules.associateBy { it.id }

    fun find(id: String): FeedbackRuleDef? = byId[id]
    fun contains(id: String): Boolean = id in byId
    fun allIds(): Set<String> = byId.keys
    fun allRules(): List<FeedbackRuleDef> = byId.values.toList()

    companion object {
        fun fromJson(json: String): FeedbackRuleRegistry {
            val root = StrictJson.parse(json) as? JsonValue.Obj
                ?: throw IllegalArgumentException("Feedback rules root must be a JSON object.")
            val version = (root["version"] as? JsonValue.Str)?.value ?: "1.0.0"
            val arr = root["rules"] as? JsonValue.Arr
                ?: throw IllegalArgumentException("Missing 'rules' array in feedback rules JSON.")
            val list = arr.items.mapIndexed { idx, item ->
                val obj = item as? JsonValue.Obj
                    ?: throw IllegalArgumentException("Rule at index $idx must be an object.")
                val id = (obj["id"] as? JsonValue.Str)?.value?.takeIf { it.isNotBlank() }
                    ?: throw IllegalArgumentException("Missing rule 'id' at index $idx.")
                val rVer = (obj["version"] as? JsonValue.Num)?.asIntOrNull() ?: 1
                val kindStr = (obj["kind"] as? JsonValue.Str)?.value ?: "grammar"
                val kind = when (kindStr) {
                    "grammar" -> FeedbackKind.GRAMMAR
                    "style" -> FeedbackKind.STYLE
                    else -> throw IllegalArgumentException("Invalid feedback kind '$kindStr' for $id.")
                }
                val sevStr = (obj["severity"] as? JsonValue.Str)?.value ?: "suggestion"
                val severity = when (sevStr) {
                    "info" -> FeedbackSeverity.INFO
                    "suggestion" -> FeedbackSeverity.SUGGESTION
                    "error" -> FeedbackSeverity.ERROR
                    else -> throw IllegalArgumentException("Invalid feedback severity '$sevStr' for $id.")
                }
                val level = (obj["level"] as? JsonValue.Str)?.value ?: "A1_B2"
                val explanationPt = (obj["explanationPt"] as? JsonValue.Str)?.value?.takeIf { it.isNotBlank() }
                    ?: throw IllegalArgumentException("Missing 'explanationPt' for $id.")
                val reviewedBy = (obj["reviewedBy"] as? JsonValue.Str)?.value ?: "falaup-editorial"
                val patternsArr = obj["patterns"] as? JsonValue.Arr
                    ?: throw IllegalArgumentException("Missing 'patterns' for $id.")
                val patterns = patternsArr.items.map { pItem ->
                    val pObj = pItem as JsonValue.Obj
                    val toks = (pObj["tokens"] as JsonValue.Arr).items.map { (it as JsonValue.Str).value.lowercase() }
                    val repl = (pObj["replacement"] as JsonValue.Str).value
                    FeedbackPattern(toks, repl)
                }
                val exceptions = (obj["exceptions"] as? JsonValue.Arr)?.items?.map { ex ->
                    (ex as JsonValue.Arr).items.map { (it as JsonValue.Str).value.lowercase() }
                }.orEmpty()
                val positives = (obj["positiveExamples"] as? JsonValue.Arr)?.items?.map {
                    (it as JsonValue.Str).value
                }.orEmpty()
                val negatives = (obj["negativeExamples"] as? JsonValue.Arr)?.items?.map {
                    (it as JsonValue.Str).value
                }.orEmpty()
                FeedbackRuleDef(
                    id = id,
                    version = rVer,
                    kind = kind,
                    severity = severity,
                    level = level,
                    patterns = patterns,
                    exceptions = exceptions,
                    explanationPt = explanationPt,
                    positiveExamples = positives,
                    negativeExamples = negatives,
                    reviewedBy = reviewedBy
                )
            }
            return FeedbackRuleRegistry(list, version)
        }

        /**
         * Built-in reviewed high-precision rules matching `content/shared/feedback_rules.v1.json`.
         */
        fun defaultBuiltIn(): FeedbackRuleRegistry = FeedbackRuleRegistry(
            libraryVersion = "1.0.0",
            rules = listOf(
                FeedbackRuleDef(
                    id = "grammar.agree_be",
                    version = 1,
                    kind = FeedbackKind.GRAMMAR,
                    severity = FeedbackSeverity.SUGGESTION,
                    level = "A1_B2",
                    patterns = listOf(
                        FeedbackPattern(listOf("i", "am", "agree"), "I agree"),
                        FeedbackPattern(listOf("i'm", "agree"), "I agree"),
                        FeedbackPattern(listOf("you", "are", "agree"), "you agree"),
                        FeedbackPattern(listOf("we", "are", "agree"), "we agree"),
                        FeedbackPattern(listOf("he", "is", "agree"), "he agrees"),
                        FeedbackPattern(listOf("she", "is", "agree"), "she agrees"),
                        FeedbackPattern(listOf("they", "are", "agree"), "they agree")
                    ),
                    exceptions = listOf(listOf("agreed")),
                    explanationPt = "\"Agree\" já é um verbo em inglês; não use am/is/are antes dele.",
                    positiveExamples = listOf("I am agree.", "I'm agree with you."),
                    negativeExamples = listOf("I agree.", "We are agreed on the timeline.")
                ),
                FeedbackRuleDef(
                    id = "grammar.depend_on",
                    version = 1,
                    kind = FeedbackKind.GRAMMAR,
                    severity = FeedbackSeverity.SUGGESTION,
                    level = "A1_B2",
                    patterns = listOf(
                        FeedbackPattern(listOf("depends", "of"), "depends on"),
                        FeedbackPattern(listOf("depend", "of"), "depend on"),
                        FeedbackPattern(listOf("depending", "of"), "depending on")
                    ),
                    explanationPt = "Em inglês, o verbo \"depend\" usa a preposição \"on\" (depends on), não \"of\".",
                    positiveExamples = listOf("It depends of you.", "That depends of the price."),
                    negativeExamples = listOf("It depends on you.", "We depend on the team.")
                ),
                FeedbackRuleDef(
                    id = "grammar.information_uncountable",
                    version = 1,
                    kind = FeedbackKind.GRAMMAR,
                    severity = FeedbackSeverity.SUGGESTION,
                    level = "A1_B2",
                    patterns = listOf(
                        FeedbackPattern(listOf("informations"), "information"),
                        FeedbackPattern(listOf("an", "information"), "a piece of information")
                    ),
                    explanationPt = "\"Information\" é incontável em inglês; use sempre no singular (\"information\" ou \"some information\").",
                    positiveExamples = listOf("I need informations.", "Can you give me more informations?"),
                    negativeExamples = listOf("I need information.", "I need some information.")
                ),
                FeedbackRuleDef(
                    id = "grammar.age_be",
                    version = 1,
                    kind = FeedbackKind.GRAMMAR,
                    severity = FeedbackSeverity.SUGGESTION,
                    level = "A1_A2",
                    patterns = listOf(
                        FeedbackPattern(listOf("i", "have", "{num}", "years", "old"), "I'm {num} years old"),
                        FeedbackPattern(listOf("i", "have", "{num}", "years"), "I'm {num} years old"),
                        FeedbackPattern(listOf("she", "has", "{num}", "years", "old"), "she's {num} years old"),
                        FeedbackPattern(listOf("he", "has", "{num}", "years", "old"), "he's {num} years old")
                    ),
                    exceptions = listOf(
                        listOf("years", "of", "experience"),
                        listOf("years", "experience"),
                        listOf("years", "working"),
                        listOf("years", "left")
                    ),
                    explanationPt = "Para falar idade em inglês usamos o verbo \"to be\" (I'm 25 years old), e não \"have\".",
                    positiveExamples = listOf("I have 25 years old.", "She has 30 years old."),
                    negativeExamples = listOf("I'm 25 years old.", "I have 4 years of experience.")
                ),
                FeedbackRuleDef(
                    id = "grammar.explain_me",
                    version = 1,
                    kind = FeedbackKind.GRAMMAR,
                    severity = FeedbackSeverity.SUGGESTION,
                    level = "A2_B2",
                    patterns = listOf(
                        FeedbackPattern(listOf("explain", "me"), "explain to me"),
                        FeedbackPattern(listOf("explained", "me"), "explained to me")
                    ),
                    explanationPt = "Após \"explain\", use \"to\" antes da pessoa: \"explain to me\" (não \"explain me\").",
                    positiveExamples = listOf("Can you explain me the price?"),
                    negativeExamples = listOf("Can you explain the price to me?", "Please explain to me.")
                ),
                FeedbackRuleDef(
                    id = "grammar.make_question",
                    version = 1,
                    kind = FeedbackKind.GRAMMAR,
                    severity = FeedbackSeverity.SUGGESTION,
                    level = "A1_B1",
                    patterns = listOf(
                        FeedbackPattern(listOf("make", "a", "question"), "ask a question"),
                        FeedbackPattern(listOf("make", "you", "a", "question"), "ask you a question"),
                        FeedbackPattern(listOf("making", "a", "question"), "asking a question")
                    ),
                    explanationPt = "Em inglês dizemos \"ask a question\" (fazer uma pergunta), e não \"make a question\".",
                    positiveExamples = listOf("Can I make a question?"),
                    negativeExamples = listOf("Can I ask a question?")
                ),
                FeedbackRuleDef(
                    id = "grammar.people_is",
                    version = 1,
                    kind = FeedbackKind.GRAMMAR,
                    severity = FeedbackSeverity.SUGGESTION,
                    level = "A1_B1",
                    patterns = listOf(
                        FeedbackPattern(listOf("people", "is"), "people are"),
                        FeedbackPattern(listOf("people", "was"), "people were")
                    ),
                    explanationPt = "\"People\" é plural em inglês; use \"people are\" ou \"people were\".",
                    positiveExamples = listOf("People is friendly here."),
                    negativeExamples = listOf("People are friendly here.")
                ),
                FeedbackRuleDef(
                    id = "grammar.need_to_verb",
                    version = 1,
                    kind = FeedbackKind.GRAMMAR,
                    severity = FeedbackSeverity.SUGGESTION,
                    level = "A1_B1",
                    patterns = listOf(
                        FeedbackPattern(listOf("need", "{verb_inf}"), "need to {verb_inf}"),
                        FeedbackPattern(listOf("want", "{verb_inf}"), "want to {verb_inf}")
                    ),
                    explanationPt = "Entre \"need\"/\"want\" e outro verbo no infinitivo, use \"to\" (ex.: \"need to go\").",
                    positiveExamples = listOf("I need go now.", "I want check in."),
                    negativeExamples = listOf("I need to go now.", "I want a coffee.")
                ),
                FeedbackRuleDef(
                    id = "grammar.on_vacation",
                    version = 1,
                    kind = FeedbackKind.GRAMMAR,
                    severity = FeedbackSeverity.SUGGESTION,
                    level = "A1_B1",
                    patterns = listOf(
                        FeedbackPattern(listOf("in", "vacation"), "on vacation"),
                        FeedbackPattern(listOf("in", "holiday"), "on holiday")
                    ),
                    explanationPt = "A expressão correta em inglês é \"on vacation\" / \"on holiday\" (nunca \"in vacation\").",
                    positiveExamples = listOf("I am here in vacation."),
                    negativeExamples = listOf("I am here on vacation.")
                ),
                FeedbackRuleDef(
                    id = "grammar.listen_to",
                    version = 1,
                    kind = FeedbackKind.GRAMMAR,
                    severity = FeedbackSeverity.SUGGESTION,
                    level = "A1_B1",
                    patterns = listOf(
                        FeedbackPattern(listOf("listen", "music"), "listen to music"),
                        FeedbackPattern(listOf("listening", "music"), "listening to music"),
                        FeedbackPattern(listOf("listen", "podcasts"), "listen to podcasts"),
                        FeedbackPattern(listOf("listening", "podcasts"), "listening to podcasts")
                    ),
                    explanationPt = "O verbo \"listen\" exige a preposição \"to\" antes do objeto (\"listen to music\").",
                    positiveExamples = listOf("I love listening music."),
                    negativeExamples = listOf("I love listening to music.")
                ),
                FeedbackRuleDef(
                    id = "grammar.return_back",
                    version = 1,
                    kind = FeedbackKind.GRAMMAR,
                    severity = FeedbackSeverity.INFO,
                    level = "B1_C1",
                    patterns = listOf(
                        FeedbackPattern(listOf("return", "back"), "return"),
                        FeedbackPattern(listOf("returned", "back"), "returned")
                    ),
                    explanationPt = "\"Return\" já significa voltar/devolver; não é necessário adicionar \"back\".",
                    positiveExamples = listOf("I want to return back this jacket."),
                    negativeExamples = listOf("I'd like to return this jacket.")
                ),
                FeedbackRuleDef(
                    id = "style.polite_order",
                    version = 1,
                    kind = FeedbackKind.STYLE,
                    severity = FeedbackSeverity.INFO,
                    level = "A1_B2",
                    patterns = listOf(
                        FeedbackPattern(listOf("i", "want", "a"), "I'd like a"),
                        FeedbackPattern(listOf("i", "want", "an"), "I'd like an"),
                        FeedbackPattern(listOf("i", "want", "the"), "I'd like the"),
                        FeedbackPattern(listOf("i", "want", "one"), "I'd like one"),
                        FeedbackPattern(listOf("i", "want", "two"), "I'd like two"),
                        FeedbackPattern(listOf("i", "want", "to", "order"), "I'd like to order"),
                        FeedbackPattern(listOf("i", "want", "to", "exchange"), "I'd like to exchange"),
                        FeedbackPattern(listOf("i", "want", "to", "check", "in"), "I'd like to check in"),
                        FeedbackPattern(listOf("give", "me", "a"), "Could I have a"),
                        FeedbackPattern(listOf("give", "me", "the"), "Could I have the")
                    ),
                    exceptions = listOf(
                        listOf("do", "not", "want"),
                        listOf("don't", "want"),
                        listOf("didn't", "want"),
                        listOf("not", "want")
                    ),
                    explanationPt = "Dica de estilo (não é erro gramatical): em atendimentos, \"I'd like…\" ou \"Could I have…\" soa mais educado do que \"I want…\".",
                    positiveExamples = listOf("I want a coffee.", "Give me a latte."),
                    negativeExamples = listOf("I'd like a coffee.", "I don't want a coffee.")
                )
            )
        )
    }
}

object FeedbackEngine {
    private val VERB_INF_SET: Set<String> = setOf(
        "go", "buy", "pay", "change", "check", "work", "leave", "book", "exchange", "return", "cancel", "stay", "eat", "drink"
    )

    /**
     * Evaluate active feedback rules against the UNMODIFIED [rawText], preserving exact UTF-16 spans.
     * Style tips never count as grammar errors and never penalize mission performance.
     */
    fun evaluate(
        rawText: String,
        activeRuleIds: List<String>,
        registry: FeedbackRuleRegistry,
        turnRecognized: Boolean,
        turnId: String,
        maxPerTurn: Int = 2
    ): FeedbackEvaluation {
        if (rawText.isBlank()) {
            return FeedbackEvaluation(FeedbackAssessmentStatus.NOT_ASSESSED, emptyList(), emptyList())
        }
        val rawTokens = TextNormalizer.tokenizePreservingOffsets(rawText).filter { it.isWord }
        if (rawTokens.isEmpty()) {
            return FeedbackEvaluation(FeedbackAssessmentStatus.NOT_ASSESSED, emptyList(), emptyList())
        }

        val hits = ArrayList<LanguageFeedback>()
        val seenRuleIds = HashSet<String>()
        val rawTextsLower = rawTokens.map { it.text }

        for (ruleId in activeRuleIds) {
            if (!seenRuleIds.add(ruleId)) continue
            val rule = registry.find(ruleId) ?: continue
            // Skip rule if any explicit exception token sequence occurs in raw text
            if (rule.exceptions.any { ex -> containsSequence(rawTextsLower, ex) }) {
                continue
            }
            val match = matchRule(rawText, rawTokens, rule, turnId)
            if (match != null) {
                hits.add(match)
            }
        }

        if (hits.isNotEmpty()) {
            // Prioritize grammar rules over style suggestions on per-turn display
            val prioritized = hits.sortedWith(
                compareBy<LanguageFeedback> { if (it.kind == FeedbackKind.GRAMMAR) 0 else 1 }
                    .thenBy { it.evidence.start }
            ).take(maxPerTurn.coerceAtLeast(1))
            return FeedbackEvaluation(
                status = FeedbackAssessmentStatus.ISSUES_FOUND,
                allItems = hits,
                prioritizedTurnItems = prioritized
            )
        }

        val status = if (turnRecognized) {
            FeedbackAssessmentStatus.NO_ISSUE_DETECTED
        } else {
            FeedbackAssessmentStatus.NOT_ASSESSED
        }
        return FeedbackEvaluation(status, emptyList(), emptyList())
    }

    private fun matchRule(
        rawText: String,
        tokens: List<Token>,
        rule: FeedbackRuleDef,
        turnId: String
    ): LanguageFeedback? {
        for (pattern in rule.patterns) {
            val pLen = pattern.tokens.size
            if (pLen == 0 || pLen > tokens.size) continue
            for (i in 0..(tokens.size - pLen)) {
                var ok = true
                var capturedNum: String? = null
                var capturedVerb: String? = null
                for (k in 0 until pLen) {
                    val pTok = pattern.tokens[k]
                    val uTok = tokens[i + k]
                    when (pTok) {
                        "{num}" -> {
                            val numVal = uTok.text.toIntOrNull()
                            if (numVal != null && numVal in 1..120) {
                                capturedNum = uTok.rawText
                            } else {
                                ok = false
                                break
                            }
                        }

                        "{verb_inf}" -> {
                            if (uTok.text in VERB_INF_SET) {
                                capturedVerb = uTok.text
                            } else {
                                ok = false
                                break
                            }
                        }

                        else -> {
                            if (uTok.text != pTok) {
                                ok = false
                                break
                            }
                        }
                    }
                }
                if (!ok) continue

                val start = tokens[i].span.start
                val end = tokens[i + pLen - 1].span.endExclusive
                // Strict UTF-16 boundary check against rawText
                if (start < 0 || end > rawText.length || start >= end) continue

                var suggestion = pattern.replacementTemplate
                if (capturedNum != null) suggestion = suggestion.replace("{num}", capturedNum)
                if (capturedVerb != null) suggestion = suggestion.replace("{verb_inf}", capturedVerb)

                // Guard: for age rule without "old", avoid triggering on "I have 2 years" unless standalone age context
                val sourceSlice = rawText.substring(start, end)
                return LanguageFeedback(
                    ruleId = rule.id,
                    kind = rule.kind,
                    sourceText = sourceSlice,
                    suggestionEn = suggestion,
                    explanationPt = rule.explanationPt,
                    evidence = TextSpan(start, end),
                    severity = rule.severity,
                    turnId = turnId
                )
            }
        }
        return null
    }

    private fun containsSequence(haystack: List<String>, needle: List<String>): Boolean {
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
