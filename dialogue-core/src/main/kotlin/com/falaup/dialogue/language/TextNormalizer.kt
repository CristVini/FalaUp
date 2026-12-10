package com.falaup.dialogue.language

import com.falaup.dialogue.contract.TextSpan
import com.falaup.dialogue.contract.TurnErrorCode
import java.text.Normalizer
import java.util.Locale

data class Token(
    val text: String,
    val rawText: String,
    val span: TextSpan,
    val isWord: Boolean,
    val isNumber: Boolean = false
)

data class Clause(
    val tokens: List<Token>,
    val wordTokens: List<Token>,
    val rawText: String,
    val startsWithContrast: Boolean = false,
    val canonicalWords: List<CanonicalToken> = emptyList()
)

data class NormalizedInput(
    val rawText: String,
    val rawWordTokens: List<Token>,
    val expandedTokens: List<Token>,
    val clauses: List<Clause>,
    val sentenceCount: Int,
    val canonicalWords: List<CanonicalToken> = emptyList()
)

sealed interface NormalizationResult {
    data class Valid(val normalized: NormalizedInput) : NormalizationResult
    data class Invalid(val errorCode: TurnErrorCode, val messagePt: String) : NormalizationResult
}

object TextNormalizer {

    private val UNAMBIGUOUS_CONTRACTIONS: Map<String, List<String>> = mapOf(
        "don't" to listOf("do", "not"),
        "doesn't" to listOf("does", "not"),
        "didn't" to listOf("did", "not"),
        "can't" to listOf("cannot"),
        "won't" to listOf("will", "not"),
        "wouldn't" to listOf("would", "not"),
        "couldn't" to listOf("could", "not"),
        "shouldn't" to listOf("should", "not"),
        "isn't" to listOf("is", "not"),
        "aren't" to listOf("are", "not"),
        "wasn't" to listOf("was", "not"),
        "weren't" to listOf("were", "not"),
        "haven't" to listOf("have", "not"),
        "hasn't" to listOf("has", "not"),
        "hadn't" to listOf("had", "not"),
        "i'm" to listOf("i", "am"),
        "you're" to listOf("you", "are"),
        "we're" to listOf("we", "are"),
        "they're" to listOf("they", "are"),
        "it's" to listOf("it", "is"),
        "that's" to listOf("that", "is"),
        "what's" to listOf("what", "is"),
        "where's" to listOf("where", "is"),
        "who's" to listOf("who", "is"),
        "here's" to listOf("here", "is"),
        "there's" to listOf("there", "is"),
        "i'll" to listOf("i", "will"),
        "you'll" to listOf("you", "will"),
        "we'll" to listOf("we", "will"),
        "they'll" to listOf("they", "will"),
        "that'll" to listOf("that", "will"),
        "i've" to listOf("i", "have"),
        "you've" to listOf("you", "have"),
        "we've" to listOf("we", "have"),
        "they've" to listOf("they", "have"),
        "let's" to listOf("let", "us")
    )

    /** Only expand `i'd` / `we'd` / `you'd` when followed by unambiguous `would` verbs. */
    private val WOULD_FOLLOWERS: Set<String> = setOf(
        "like", "love", "prefer", "rather", "appreciate", "want", "take", "get", "order", "have"
    )

    private val CONTRAST_CONNECTORS: Set<String> = setOf(
        "but", "actually", "instead", "however"
    )

    private val SOFT_SPLIT_PUNCTUATION: Set<String> = setOf(".", "!", "?", ";")

    fun normalizeAndValidate(
        rawText: String,
        maxChars: Int = 1000,
        maxSentences: Int = 4
    ): NormalizationResult {
        if (rawText.isBlank()) {
            return NormalizationResult.Invalid(
                TurnErrorCode.EMPTY_INPUT,
                "Digite ou fale uma frase em inglês antes de enviar."
            )
        }
        if (rawText.length > maxChars) {
            return NormalizationResult.Invalid(
                TurnErrorCode.INPUT_TOO_LONG,
                "A mensagem excede o limite de $maxChars caracteres (${rawText.length}). Encurte e tente novamente."
            )
        }

        val rawTokens = tokenizePreservingOffsets(rawText)
        val rawWords = rawTokens.filter { it.isWord }
        if (rawWords.isEmpty()) {
            return NormalizationResult.Invalid(
                TurnErrorCode.EMPTY_INPUT,
                "Não encontramos palavras para interpretar. Tente escrever uma frase curta em inglês."
            )
        }

        val sentenceCount = countSentences(rawTokens)
        if (sentenceCount > maxSentences) {
            return NormalizationResult.Invalid(
                TurnErrorCode.TOO_MANY_SENTENCES,
                "Envie no máximo $maxSentences frases por turno (recebidas: $sentenceCount)."
            )
        }

        val expanded = expandContractions(rawTokens)
        val clauses = segmentClauses(expanded, rawText)
        val canonicalAll = clauses.flatMap { it.canonicalWords }

        return NormalizationResult.Valid(
            NormalizedInput(
                rawText = rawText,
                rawWordTokens = rawWords,
                expandedTokens = expanded,
                clauses = clauses,
                sentenceCount = sentenceCount,
                canonicalWords = canonicalAll
            )
        )
    }

    /**
     * Normalize a static alias or pattern fragment into clean lowercase canonical tokens.
     */
    fun normalizeStaticTokens(text: String): List<String> {
        val rawTokens = tokenizePreservingOffsets(text)
        val expanded = expandContractions(rawTokens)
        return EnglishNumberNormalizer.canonicalizeComparisonWords(expanded, text)
            .map { it.text }
    }

    private fun normalizeCharForToken(ch: Char): Char = when (ch) {
        '\u2019', '\u2018', '\u02BC', '`' -> '\''
        '\u2010', '\u2011', '\u2012', '\u2013', '\u2014' -> '-'
        else -> ch
    }

    private fun isWordChar(ch: Char): Boolean {
        val n = normalizeCharForToken(ch)
        return n.isLetterOrDigit()
    }

    /**
     * Tokenize [raw] while preserving exact UTF-16 [TextSpan] offsets into [raw].
     */
    fun tokenizePreservingOffsets(raw: String): List<Token> {
        val tokens = ArrayList<Token>()
        var i = 0
        val len = raw.length
        while (i < len) {
            val ch = normalizeCharForToken(raw[i])
            when {
                ch.isWhitespace() -> i++
                isWordChar(ch) -> {
                    val start = i
                    val sb = StringBuilder()
                    while (i < len) {
                        val cur = normalizeCharForToken(raw[i])
                        if (cur.isLetterOrDigit()) {
                            sb.append(cur)
                            i++
                        } else if (cur == '\'' && i + 1 < len && normalizeCharForToken(raw[i + 1]).isLetter()) {
                            sb.append('\'')
                            i++
                        } else if (cur == '-' && i + 1 < len && normalizeCharForToken(raw[i + 1]).isLetterOrDigit()) {
                            // Keep split hyphenated words cleanly only as separate word tokens for uniform matching,
                            // except stop here so hyphen becomes separator.
                            break
                        } else {
                            break
                        }
                    }
                    val end = i
                    val rawSlice = raw.substring(start, end)
                    val normalized = Normalizer.normalize(sb.toString(), Normalizer.Form.NFKC)
                        .lowercase(Locale.ROOT)
                    if (normalized.isNotEmpty()) {
                        val isNum = normalized.all { it.isDigit() }
                        tokens.add(
                            Token(
                                text = normalized,
                                rawText = rawSlice,
                                span = TextSpan(start, end),
                                isWord = true,
                                isNumber = isNum
                            )
                        )
                    }
                }

                ch == '.' || ch == '!' || ch == '?' || ch == ';' || ch == ',' || ch == ':' || ch == '-' -> {
                    val start = i
                    // Collapse repeated sentence punctuation like "!!!" or "..."
                    while (i < len && normalizeCharForToken(raw[i]) == ch) i++
                    tokens.add(
                        Token(
                            text = ch.toString(),
                            rawText = raw.substring(start, i),
                            span = TextSpan(start, i),
                            isWord = false
                        )
                    )
                }

                ch == '$' || ch == '€' || ch == '£' || ch == '¥' -> {
                    val start = i
                    i++
                    tokens.add(
                        Token(
                            text = ch.toString(),
                            rawText = raw.substring(start, i),
                            span = TextSpan(start, i),
                            isWord = false
                        )
                    )
                }

                else -> i++
            }
        }
        return tokens
    }

    private fun countSentences(tokens: List<Token>): Int {
        var count = 0
        var hasWordInCurrent = false
        for (t in tokens) {
            if (t.isWord) {
                hasWordInCurrent = true
            } else if (t.text in setOf(".", "!", "?") && hasWordInCurrent) {
                count++
                hasWordInCurrent = false
            }
        }
        if (hasWordInCurrent) count++
        return count
    }

    private fun expandContractions(tokens: List<Token>): List<Token> {
        val out = ArrayList<Token>(tokens.size + 4)
        var i = 0
        while (i < tokens.size) {
            val tok = tokens[i]
            if (!tok.isWord) {
                out.add(tok)
                i++
                continue
            }
            val direct = UNAMBIGUOUS_CONTRACTIONS[tok.text]
            if (direct != null) {
                for (part in direct) {
                    out.add(tok.copy(text = part, isNumber = part.all { it.isDigit() }))
                }
                i++
                continue
            }
            // Contextual expansion for `i'd`, `we'd`, `you'd` ONLY before known `would` verbs.
            if (tok.text == "i'd" || tok.text == "we'd" || tok.text == "you'd") {
                val nextWord = (i + 1 until tokens.size).firstOrNull { tokens[it].isWord }?.let { tokens[it].text }
                if (nextWord != null && nextWord in WOULD_FOLLOWERS) {
                    val pronoun = tok.text.substringBefore("'")
                    out.add(tok.copy(text = pronoun))
                    out.add(tok.copy(text = "would"))
                    i++
                    continue
                }
            }
            out.add(tok)
            i++
        }
        return out
    }

    private fun segmentClauses(tokens: List<Token>, rawText: String): List<Clause> {
        val clauses = ArrayList<Clause>()
        var current = ArrayList<Token>()
        var currentContrast = false

        fun flush() {
            val words = current.filter { it.isWord }
            if (words.isNotEmpty()) {
                val start = words.first().span.start
                val end = words.last().span.endExclusive
                val clauseTokens = current.toList()
                clauses.add(
                    Clause(
                        tokens = clauseTokens,
                        wordTokens = words,
                        rawText = rawText.substring(start.coerceIn(0, rawText.length), end.coerceIn(0, rawText.length)),
                        startsWithContrast = currentContrast,
                        canonicalWords = EnglishNumberNormalizer.canonicalizeComparisonWords(clauseTokens, rawText)
                    )
                )
            }
            current = ArrayList()
            currentContrast = false
        }

        for (i in tokens.indices) {
            val tok = tokens[i]
            if (!tok.isWord && tok.text in SOFT_SPLIT_PUNCTUATION) {
                flush()
                continue
            }
            if (!tok.isWord && tok.text == ",") {
                // Keep comma inside single clause unless it separates contrast/greeting/negation-correction
                val hasWordsBefore = current.any { it.isWord }
                if (hasWordsBefore) {
                    val nextWord = (i + 1 until tokens.size).firstOrNull { tokens[it].isWord }?.let { tokens[it].text }
                    val beforeWords = current.filter { it.isWord }.map { it.text }
                    val isGreetingPrefix = beforeWords.size <= 3 && beforeWords.firstOrNull() in GREETING_HEADS
                    val isNegatedBefore = beforeWords.any { it in NEGATION_WORDS }
                    val isContrastAfter = nextWord != null && nextWord in CONTRAST_CONNECTORS
                    val isDashOrAlso = nextWord in setOf("also", "and", "or", "by", "wait")
                    if (isGreetingPrefix || isNegatedBefore || isContrastAfter || isDashOrAlso) {
                        flush()
                        if (isContrastAfter) currentContrast = true
                        continue
                    }
                }
                current.add(tok)
                continue
            }
            if (tok.isWord && tok.text in CONTRAST_CONNECTORS && current.any { it.isWord }) {
                flush()
                currentContrast = true
                current.add(tok)
                continue
            }
            if (tok.isWord && tok.text in CONTRAST_CONNECTORS && current.none { it.isWord }) {
                currentContrast = true
                current.add(tok)
                continue
            }
            current.add(tok)
        }
        flush()
        return clauses
    }

    val GREETING_HEADS: Set<String> = setOf("hi", "hello", "hey", "good", "morning", "afternoon", "evening")
    val NEGATION_WORDS: Set<String> = setOf("not", "no", "without", "never", "neither", "none", "anymore", "don't")
}
