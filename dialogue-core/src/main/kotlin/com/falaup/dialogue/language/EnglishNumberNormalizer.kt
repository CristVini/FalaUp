package com.falaup.dialogue.language

import com.falaup.dialogue.contract.TextSpan
import java.util.Locale

enum class NumericKind {
    CARDINAL,
    ORDINAL,
    MONEY,
    TIME,
    IDENTIFIER
}

data class CanonicalToken(
    val text: String,
    val rawText: String,
    val span: TextSpan,
    val isWord: Boolean,
    val isNumber: Boolean = false,
    val numericKind: NumericKind? = null,
    val canonicalNumericValue: String? = null,
    val isNegativeNumber: Boolean = false
)

/**
 * Pure-Kotlin deterministic English numeric normalizer shared across text normalization,
 * intent/entity matching, and guided phrase comparison.
 *
 * Strictly preserves original [Token.rawText] and UTF-16 [TextSpan] offsets while normalizing
 * digits and English number words for cardinals, compound/hyphenated numbers, hundreds/thousands,
 * ordinals, monetary amounts, clock times, and alphanumeric identifiers / digit sequences.
 */
object EnglishNumberNormalizer {

    private val UNITS: Map<String, Long> = mapOf(
        "zero" to 0L,
        "one" to 1L,
        "two" to 2L,
        "three" to 3L,
        "four" to 4L,
        "five" to 5L,
        "six" to 6L,
        "seven" to 7L,
        "eight" to 8L,
        "nine" to 9L
    )

    private val TEENS: Map<String, Long> = mapOf(
        "ten" to 10L,
        "eleven" to 11L,
        "twelve" to 12L,
        "thirteen" to 13L,
        "fourteen" to 14L,
        "fifteen" to 15L,
        "sixteen" to 16L,
        "seventeen" to 17L,
        "eighteen" to 18L,
        "nineteen" to 19L
    )

    private val TENS: Map<String, Long> = mapOf(
        "twenty" to 20L,
        "thirty" to 30L,
        "forty" to 40L,
        "fifty" to 50L,
        "sixty" to 60L,
        "sixty" to 60L,
        "seventy" to 70L,
        "eighty" to 80L,
        "ninety" to 90L
    )

    private val ORDINAL_UNITS: Map<String, Long> = mapOf(
        "zeroth" to 0L,
        "first" to 1L,
        "second" to 2L,
        "third" to 3L,
        "fourth" to 4L,
        "fifth" to 5L,
        "sixth" to 6L,
        "seventh" to 7L,
        "eighth" to 8L,
        "ninth" to 9L
    )

    private val ORDINAL_TEENS: Map<String, Long> = mapOf(
        "tenth" to 10L,
        "eleventh" to 11L,
        "twelfth" to 12L,
        "thirteenth" to 13L,
        "fourteenth" to 14L,
        "fifteenth" to 15L,
        "sixteenth" to 16L,
        "seventeenth" to 17L,
        "eighteenth" to 18L,
        "nineteenth" to 19L
    )

    private val ORDINAL_TENS: Map<String, Long> = mapOf(
        "twentieth" to 20L,
        "thirtieth" to 30L,
        "fortieth" to 40L,
        "fiftieth" to 50L,
        "sixtieth" to 60L,
        "seventieth" to 70L,
        "eightieth" to 80L,
        "ninetieth" to 90L
    )

    private val ORDINAL_SCALES: Map<String, Long> = mapOf(
        "hundredth" to 100L,
        "thousandth" to 1000L
    )

    private val PRONOUN_ONE_PREDECESSORS: Set<String> = setOf(
        "this", "that", "the", "which", "another", "no", "any", "some", "every",
        "good", "bad", "big", "small", "large", "medium", "new", "old", "last",
        "next", "other", "same", "only", "right", "wrong", "favorite", "favourite"
    )

    private val TIME_UNIT_SECOND_PREDECESSORS: Set<String> = setOf(
        "a", "one", "per", "every", "single", "wait", "split", "just"
    )

    private val CURRENCY_SYMBOL_TO_CODE: Map<String, String> = mapOf(
        "$" to "USD",
        "€" to "EUR",
        "£" to "GBP",
        "¥" to "JPY"
    )

    private val CURRENCY_WORD_TO_CODE: Map<String, Pair<String, Boolean>> = mapOf(
        "dollar" to ("USD" to false),
        "dollars" to ("USD" to false),
        "buck" to ("USD" to false),
        "bucks" to ("USD" to false),
        "usd" to ("USD" to false),
        "euro" to ("EUR" to false),
        "euros" to ("EUR" to false),
        "eur" to ("EUR" to false),
        "pound" to ("GBP" to false),
        "pounds" to ("GBP" to false),
        "gbp" to ("GBP" to false),
        "real" to ("BRL" to false),
        "reais" to ("BRL" to false),
        "brl" to ("BRL" to false),
        "cent" to ("USD" to true),
        "cents" to ("USD" to true)
    )

    private val IDENTIFIER_KEYWORDS: Set<String> = setOf(
        "room", "flight", "gate", "platform", "track", "terminal",
        "bus", "train", "route", "pin", "code", "extension", "ext",
        "apt", "apartment", "suite", "unit", "building", "table", "locker", "confirmation"
    )

    private val DIGIT_WORD_TO_CHAR: Map<String, Char> = mapOf(
        "zero" to '0',
        "oh" to '0',
        "o" to '0',
        "one" to '1',
        "two" to '2',
        "three" to '3',
        "four" to '4',
        "five" to '5',
        "six" to '6',
        "seven" to '7',
        "eight" to '8',
        "nine" to '9'
    )

    private val DIGITAL_ORDINAL_REGEX = Regex("^([0-9]+)(st|nd|rd|th)$")
    private val COMPACT_TIME_MERIDIEM_REGEX = Regex("^([0-9]{1,2})(am|pm)$")
    private val ALPHANUM_ID_REGEX = Regex("^(?=.*[a-z])(?=.*[0-9])[a-z0-9]+$")

    /**
     * Converts a token stream (typically `expandedTokens` from [TextNormalizer]) into
     * canonicalized word/symbol tokens while preserving UTF-16 [TextSpan] offsets.
     */
    fun canonicalizeTokens(tokens: List<Token>, rawSource: String): List<CanonicalToken> {
        val out = ArrayList<CanonicalToken>(tokens.size)
        var i = 0
        while (i < tokens.size) {
            val tok = tokens[i]

            // 1. Identifier sequences right after keywords like room / flight / gate
            if (tok.isWord && tok.text in IDENTIFIER_KEYWORDS) {
                out.add(tok.toCanonical())
                i++
                // Optionally consume "number" or "no" word right after identifier keyword ("room number 205")
                if (i < tokens.size && tokens[i].isWord && tokens[i].text in setOf("number", "no")) {
                    out.add(tokens[i].toCanonical())
                    i++
                }
                val idSpan = parseIdentifierValue(tokens, i, rawSource)
                if (idSpan != null) {
                    out.add(idSpan.first)
                    i = idSpan.second
                }
                continue
            }

            // 2. Monetary values with leading currency symbol ($15, $15.50, R$ 15, €20, £12)
            val moneyPrefix = parseMoneyWithPrefix(tokens, i, rawSource)
            if (moneyPrefix != null) {
                out.add(moneyPrefix.first)
                i = moneyPrefix.second
                continue
            }

            // 3. Explicit digital or word clock times (8:00, 8 o'clock, eight o'clock, 2 pm, two p.m., 2pm)
            val timeMatch = parseTime(tokens, i, rawSource)
            if (timeMatch != null) {
                out.add(timeMatch.first)
                i = timeMatch.second
                continue
            }

            // 4. Monetary values with trailing currency word (15 dollars, fifteen dollars, 15 euros)
            val moneySuffix = parseMoneyWithSuffix(tokens, i, rawSource)
            if (moneySuffix != null) {
                out.add(moneySuffix.first)
                i = moneySuffix.second
                continue
            }

            // 5. Negative sign immediately before a number (-5, minus five, negative 10)
            val negMatch = parseNegativeNumber(tokens, i, out, rawSource)
            if (negMatch != null) {
                out.add(negMatch.first)
                i = negMatch.second
                continue
            }

            // 6. Ordinal numbers (second, 2nd, twenty-first, 21st, etc.)
            val ordMatch = parseOrdinal(tokens, i, out, rawSource)
            if (ordMatch != null) {
                out.add(ordMatch.first)
                i = ordMatch.second
                continue
            }

            // 7. Cardinal numbers (2, two, twenty-five, one hundred and fifty, 150)
            val cardMatch = parseCardinal(tokens, i, out, rawSource, allowDigitWords = true)
            if (cardMatch != null) {
                val (value, endIdx) = cardMatch
                val startSpan = tokens[i].span.start
                val endSpan = tokens[endIdx - 1].span.endExclusive
                val slice = safeSlice(rawSource, startSpan, endSpan, tokens[i].rawText)
                val canonical = value.toString()
                out.add(
                    CanonicalToken(
                        text = canonical,
                        rawText = slice,
                        span = TextSpan(startSpan, endSpan),
                        isWord = true,
                        isNumber = true,
                        numericKind = NumericKind.CARDINAL,
                        canonicalNumericValue = canonical
                    )
                )
                i = endIdx
                continue
            }

            // Non-numeric word or punctuation
            out.add(tok.toCanonical())
            i++
        }
        return out
    }

    /**
     * Extracts canonical word-level comparison tokens (filtering punctuation).
     */
    fun canonicalizeComparisonWords(tokens: List<Token>, rawSource: String): List<CanonicalToken> =
        canonicalizeTokens(tokens, rawSource).filter { it.isWord }

    /**
     * Converts numbers in [rawTranscript] to their English spelled-out forms when useful
     * (e.g. `"I'd like 2 coffees"` -> `"I'd like two coffees"`, `"$15"` -> `"fifteen dollars"`,
     * `"8:00"` -> `"eight o'clock"`, `"Room 205"` -> `"Room two zero five"`).
     * Returns `null` if no numeric digit/symbol conversion applies or if identical to input.
     */
    fun spelledOutDisplay(rawTranscript: String, referencePhrase: String? = null): String? {
        val tokens = TextNormalizer.tokenizePreservingOffsets(rawTranscript)
        if (tokens.isEmpty()) return null
        val canonical = canonicalizeTokens(tokens, rawTranscript)
        if (canonical.none { it.numericKind != null && containsDigitsOrCurrencySymbol(it.rawText) }) {
            return null
        }

        val sb = StringBuilder()
        var cursor = 0
        for (ct in canonical) {
            if (ct.span.start > cursor) {
                sb.append(rawTranscript.substring(cursor, ct.span.start.coerceAtMost(rawTranscript.length)))
            }
            val replacement = if (ct.numericKind != null && containsDigitsOrCurrencySymbol(ct.rawText)) {
                renderSpokenForm(ct) ?: ct.rawText
            } else {
                ct.rawText
            }
            sb.append(replacement)
            cursor = ct.span.endExclusive.coerceAtLeast(cursor)
        }
        if (cursor < rawTranscript.length) {
            sb.append(rawTranscript.substring(cursor))
        }
        val rendered = sb.toString().trim()
        if (rendered.isBlank() || rendered.equals(rawTranscript.trim(), ignoreCase = true)) {
            return referencePhrase?.takeIf {
                it.trim().lowercase(Locale.ROOT) != rawTranscript.trim().lowercase(Locale.ROOT)
            }
        }
        return rendered
    }

    private fun renderSpokenForm(ct: CanonicalToken): String? {
        val value = ct.canonicalNumericValue ?: return null
        return when (ct.numericKind) {
            NumericKind.CARDINAL -> {
                val n = value.toLongOrNull() ?: return null
                if (ct.isNegativeNumber || n < 0L) "minus ${numberToWords(-n)}" else numberToWords(n)
            }
            NumericKind.ORDINAL -> {
                val n = value.removeSuffix("st").removeSuffix("nd").removeSuffix("rd").removeSuffix("th").toLongOrNull()
                    ?: return null
                ordinalToWords(n)
            }
            NumericKind.MONEY -> {
                val parts = value.split(':')
                if (parts.size != 2) return null
                val currency = parts[0]
                val minor = parts[1].toLongOrNull() ?: return null
                val major = minor / 100L
                val cents = minor % 100L
                val unitWord = when (currency) {
                    "USD" -> if (major == 1L) "dollar" else "dollars"
                    "EUR" -> if (major == 1L) "euro" else "euros"
                    "GBP" -> if (major == 1L) "pound" else "pounds"
                    "BRL" -> if (major == 1L) "real" else "reais"
                    else -> currency.lowercase(Locale.ROOT)
                }
                if (cents == 0L) {
                    "${numberToWords(major)} $unitWord"
                } else {
                    val centWord = if (cents == 1L) "cent" else "cents"
                    "${numberToWords(major)} $unitWord and ${numberToWords(cents)} $centWord"
                }
            }
            NumericKind.TIME -> {
                // Canonical forms: "u:08:00" or "h24:14:00"
                val parts = value.split(':')
                if (parts.size != 3) return null
                val mode = parts[0]
                val hh = parts[1].toIntOrNull() ?: return null
                val mm = parts[2].toIntOrNull() ?: return null
                when (mode) {
                    "u" -> {
                        if (mm == 0) "${numberToWords(hh.toLong())} o'clock"
                        else "${numberToWords(hh.toLong())} ${if (mm < 10) "oh " else ""}${numberToWords(mm.toLong())}"
                    }
                    else -> {
                        val suffix = if (hh < 12) "AM" else "PM"
                        val h12 = when {
                            hh == 0 -> 12
                            hh > 12 -> hh - 12
                            else -> hh
                        }
                        if (mm == 0) "${numberToWords(h12.toLong())} $suffix"
                        else "${numberToWords(h12.toLong())} ${if (mm < 10) "oh " else ""}${numberToWords(mm.toLong())} $suffix"
                    }
                }
            }
            NumericKind.IDENTIFIER -> {
                value.map { ch ->
                    when (ch) {
                        '0' -> "zero"
                        '1' -> "one"
                        '2' -> "two"
                        '3' -> "three"
                        '4' -> "four"
                        '5' -> "five"
                        '6' -> "six"
                        '7' -> "seven"
                        '8' -> "eight"
                        '9' -> "nine"
                        else -> ch.uppercaseChar().toString()
                    }
                }.joinToString(" ")
            }
            null -> null
        }
    }

    fun numberToWords(n: Long): String {
        if (n == 0L) return "zero"
        if (n < 0L) return "minus ${numberToWords(-n)}"
        val small = arrayOf(
            "", "one", "two", "three", "four", "five", "six", "seven", "eight", "nine",
            "ten", "eleven", "twelve", "thirteen", "fourteen", "fifteen", "sixteen",
            "seventeen", "eighteen", "nineteen"
        )
        val tens = arrayOf("", "", "twenty", "thirty", "forty", "fifty", "sixty", "seventy", "eighty", "ninety")

        fun underThousand(x: Int): String {
            val parts = ArrayList<String>()
            val h = x / 100
            val rem = x % 100
            if (h > 0) {
                parts.add("${small[h]} hundred")
            }
            if (rem > 0) {
                if (rem < 20) {
                    parts.add(small[rem])
                } else {
                    val t = tens[rem / 10]
                    val u = rem % 10
                    parts.add(if (u == 0) t else "$t-${small[u]}")
                }
            }
            return parts.joinToString(" ")
        }

        val millions = (n / 1_000_000L).toInt()
        val thousands = ((n % 1_000_000L) / 1000L).toInt()
        val rest = (n % 1000L).toInt()
        val out = ArrayList<String>()
        if (millions > 0) out.add("${underThousand(millions)} million")
        if (thousands > 0) out.add("${underThousand(thousands)} thousand")
        if (rest > 0) out.add(underThousand(rest))
        return out.joinToString(" ")
    }

    fun ordinalToWords(n: Long): String {
        val exact = when (n) {
            1L -> "first"
            2L -> "second"
            3L -> "third"
            4L -> "fourth"
            5L -> "fifth"
            6L -> "sixth"
            7L -> "seventh"
            8L -> "eighth"
            9L -> "ninth"
            10L -> "tenth"
            11L -> "eleventh"
            12L -> "twelfth"
            else -> null
        }
        if (exact != null) return exact
        val base = numberToWords(n)
        return when {
            base.endsWith("y") -> base.dropLast(1) + "ieth"
            base.endsWith("ve") -> base.dropLast(2) + "fth"
            base.endsWith("t") -> base + "h"
            base.endsWith("e") -> base.dropLast(1) + "th"
            base.endsWith("one") -> base.dropLast(3) + "first"
            base.endsWith("two") -> base.dropLast(3) + "second"
            base.endsWith("three") -> base.dropLast(5) + "third"
            else -> base + "th"
        }
    }

    private fun parseIdentifierValue(
        tokens: List<Token>,
        startIdx: Int,
        rawSource: String
    ): Pair<CanonicalToken, Int>? {
        if (startIdx >= tokens.size) return null
        val first = tokens[startIdx]
        if (!first.isWord) return null

        // Single already-combined numeric or alphanumeric token (e.g., "205", "b5", "104")
        if (first.isNumber || ALPHANUM_ID_REGEX.matches(first.text)) {
            val idVal = first.text
            return CanonicalToken(
                text = "id:$idVal",
                rawText = first.rawText,
                span = first.span,
                isWord = true,
                isNumber = true,
                numericKind = NumericKind.IDENTIFIER,
                canonicalNumericValue = idVal
            ) to (startIdx + 1)
        }

        // Single letter + digit or digit word (e.g., "gate b five" -> id:b5, "gate b 5" -> id:b5)
        if (first.text.length == 1 && first.text[0] in 'a'..'z' && startIdx + 1 < tokens.size) {
            val next = tokens[startIdx + 1]
            val digitPart = when {
                next.isWord && next.isNumber -> next.text
                next.isWord && next.text in DIGIT_WORD_TO_CHAR -> DIGIT_WORD_TO_CHAR.getValue(next.text).toString()
                else -> null
            }
            if (digitPart != null) {
                val combined = "${first.text}$digitPart"
                val span = TextSpan(first.span.start, next.span.endExclusive)
                return CanonicalToken(
                    text = "id:$combined",
                    rawText = safeSlice(rawSource, span.start, span.endExclusive, "${first.rawText} ${next.rawText}"),
                    span = span,
                    isWord = true,
                    isNumber = true,
                    numericKind = NumericKind.IDENTIFIER,
                    canonicalNumericValue = combined
                ) to (startIdx + 2)
            }
        }

        // Digit-by-digit spoken sequence ("two zero five" -> "205", "two oh five" -> "205")
        val digitTokensCount = countDigitWordSequence(tokens, startIdx)
        if (digitTokensCount >= 2) {
            val sb = StringBuilder()
            var k = startIdx
            while (k < tokens.size) {
                val t = tokens[k]
                if (t.isWord && (t.isNumber || t.text in DIGIT_WORD_TO_CHAR)) {
                    if (t.isNumber) sb.append(t.text) else sb.append(DIGIT_WORD_TO_CHAR.getValue(t.text))
                    k++
                } else {
                    break
                }
            }
            val idVal = sb.toString()
            val span = TextSpan(tokens[startIdx].span.start, tokens[k - 1].span.endExclusive)
            return CanonicalToken(
                text = "id:$idVal",
                rawText = safeSlice(rawSource, span.start, span.endExclusive, first.rawText),
                span = span,
                isWord = true,
                isNumber = true,
                numericKind = NumericKind.IDENTIFIER,
                canonicalNumericValue = idVal
            ) to k
        }

        // Compound cardinal after identifier keyword (e.g. "gate five", "flight one hundred four", "room twenty-five")
        val card = parseCardinal(tokens, startIdx, emptyList(), rawSource, allowDigitWords = true)
        if (card != null) {
            val (numVal, endIdx) = card
            val idVal = numVal.toString()
            val span = TextSpan(tokens[startIdx].span.start, tokens[endIdx - 1].span.endExclusive)
            return CanonicalToken(
                text = "id:$idVal",
                rawText = safeSlice(rawSource, span.start, span.endExclusive, first.rawText),
                span = span,
                isWord = true,
                isNumber = true,
                numericKind = NumericKind.IDENTIFIER,
                canonicalNumericValue = idVal
            ) to endIdx
        }

        return null
    }

    private fun countDigitWordSequence(tokens: List<Token>, startIdx: Int): Int {
        var count = 0
        var k = startIdx
        while (k < tokens.size) {
            val t = tokens[k]
            if (t.isWord && ((t.isNumber && t.text.length == 1) || t.text in DIGIT_WORD_TO_CHAR)) {
                count++
                k++
            } else {
                break
            }
        }
        return count
    }

    private fun parseMoneyWithPrefix(
        tokens: List<Token>,
        startIdx: Int,
        rawSource: String
    ): Pair<CanonicalToken, Int>? {
        var idx = startIdx
        var currencyCode: String? = null
        val tok = tokens[idx]
        if (!tok.isWord && tok.text in CURRENCY_SYMBOL_TO_CODE) {
            currencyCode = CURRENCY_SYMBOL_TO_CODE.getValue(tok.text)
            idx++
        } else if (tok.isWord && tok.text == "r" && idx + 1 < tokens.size && tokens[idx + 1].text == "$") {
            currencyCode = "BRL"
            idx += 2
        }
        if (currencyCode == null || idx >= tokens.size) return null

        val majorParse = parseCardinal(tokens, idx, emptyList(), rawSource, allowDigitWords = true) ?: return null
        val (major, afterMajor) = majorParse
        var minorTotal = major * 100L
        var endIdx = afterMajor

        // Decimal fractional part e.g. $15.50
        if (endIdx + 1 < tokens.size && !tokens[endIdx].isWord && tokens[endIdx].text == "." &&
            tokens[endIdx + 1].isWord && tokens[endIdx + 1].isNumber
        ) {
            val fracRaw = tokens[endIdx + 1].text
            val cents = when (fracRaw.length) {
                1 -> (fracRaw.toLongOrNull() ?: 0L) * 10L
                2 -> fracRaw.toLongOrNull() ?: 0L
                else -> fracRaw.take(2).toLongOrNull() ?: 0L
            }
            minorTotal += cents
            endIdx += 2
        }

        // Optional trailing explicit currency word e.g. "$15 dollars"
        if (endIdx < tokens.size && tokens[endIdx].isWord) {
            val trail = CURRENCY_WORD_TO_CODE[tokens[endIdx].text]
            if (trail != null && trail.first == currencyCode && !trail.second) {
                endIdx++
            }
        }

        val canonical = "$currencyCode:$minorTotal"
        val span = TextSpan(tokens[startIdx].span.start, tokens[endIdx - 1].span.endExclusive)
        return CanonicalToken(
            text = "money:${canonical.lowercase(Locale.ROOT)}",
            rawText = safeSlice(rawSource, span.start, span.endExclusive, tokens[startIdx].rawText),
            span = span,
            isWord = true,
            isNumber = true,
            numericKind = NumericKind.MONEY,
            canonicalNumericValue = canonical
        ) to endIdx
    }

    private fun parseMoneyWithSuffix(
        tokens: List<Token>,
        startIdx: Int,
        rawSource: String
    ): Pair<CanonicalToken, Int>? {
        val majorParse = parseCardinal(tokens, startIdx, emptyList(), rawSource, allowDigitWords = true)
            ?: return null
        val (major, afterMajor) = majorParse
        if (afterMajor >= tokens.size || !tokens[afterMajor].isWord) return null
        val currencyMeta = CURRENCY_WORD_TO_CODE[tokens[afterMajor].text] ?: return null
        val (code, isCents) = currencyMeta
        var minorTotal = if (isCents) major else major * 100L
        var endIdx = afterMajor + 1

        // Check optional "and <n> cents"
        if (!isCents && endIdx < tokens.size) {
            var scan = endIdx
            if (tokens[scan].isWord && tokens[scan].text == "and") scan++
            val centsParse = parseCardinal(tokens, scan, emptyList(), rawSource, allowDigitWords = true)
            if (centsParse != null && centsParse.second < tokens.size &&
                tokens[centsParse.second].isWord &&
                tokens[centsParse.second].text in setOf("cent", "cents")
            ) {
                minorTotal += centsParse.first
                endIdx = centsParse.second + 1
            }
        }

        val canonical = "$code:$minorTotal"
        val span = TextSpan(tokens[startIdx].span.start, tokens[endIdx - 1].span.endExclusive)
        return CanonicalToken(
            text = "money:${canonical.lowercase(Locale.ROOT)}",
            rawText = safeSlice(rawSource, span.start, span.endExclusive, tokens[startIdx].rawText),
            span = span,
            isWord = true,
            isNumber = true,
            numericKind = NumericKind.MONEY,
            canonicalNumericValue = canonical
        ) to endIdx
    }

    private fun parseTime(
        tokens: List<Token>,
        startIdx: Int,
        rawSource: String
    ): Pair<CanonicalToken, Int>? {
        val first = tokens[startIdx]
        if (!first.isWord) return null

        // Compact "2pm" / "11am"
        val compactMatch = COMPACT_TIME_MERIDIEM_REGEX.matchEntire(first.text)
        if (compactMatch != null) {
            val h = compactMatch.groupValues[1].toIntOrNull()
            val meridiem = compactMatch.groupValues[2]
            if (h != null && h in 1..12) {
                return buildTimeToken(tokens, startIdx, startIdx + 1, h, 0, meridiem, rawSource)
            }
        }

        // Digital "8:00" (+ optional am/pm)
        if (first.isNumber && startIdx + 2 < tokens.size && !tokens[startIdx + 1].isWord &&
            tokens[startIdx + 1].text == ":" && tokens[startIdx + 2].isWord && tokens[startIdx + 2].isNumber
        ) {
            val hh = first.text.toIntOrNull()
            val mm = tokens[startIdx + 2].text.toIntOrNull()
            if (hh != null && mm != null && hh in 0..23 && mm in 0..59 && tokens[startIdx + 2].text.length == 2) {
                val meridiemParse = parseMeridiem(tokens, startIdx + 3)
                val endIdx = meridiemParse?.second ?: (startIdx + 3)
                val mer = meridiemParse?.first
                return buildTimeToken(tokens, startIdx, endIdx, hh, mm, mer, rawSource)
            }
        }

        // Word or integer hour followed by "o'clock" / "o clock" or "am"/"pm"/"a.m."/"p.m."
        val hourParse = parseCardinal(tokens, startIdx, emptyList(), rawSource, allowDigitWords = true) ?: return null
        val (hourVal, afterHour) = hourParse
        if (hourVal !in 1L..23L || afterHour >= tokens.size) return null

        // Check "o'clock" or "o clock"
        val oClockEnd = matchOClock(tokens, afterHour)
        if (oClockEnd != null && hourVal in 1L..12L) {
            val merAfter = parseMeridiem(tokens, oClockEnd)
            val endIdx = merAfter?.second ?: oClockEnd
            return buildTimeToken(tokens, startIdx, endIdx, hourVal.toInt(), 0, merAfter?.first, rawSource)
        }

        // Check "am" / "pm" / "a.m." / "p.m."
        val meridiemParse = parseMeridiem(tokens, afterHour)
        if (meridiemParse != null && hourVal in 1L..12L) {
            return buildTimeToken(tokens, startIdx, meridiemParse.second, hourVal.toInt(), 0, meridiemParse.first, rawSource)
        }

        return null
    }

    private fun matchOClock(tokens: List<Token>, idx: Int): Int? {
        if (idx >= tokens.size) return null
        val t = tokens[idx]
        if (t.isWord && (t.text == "o'clock" || t.text == "oclock")) {
            return idx + 1
        }
        if (t.isWord && t.text == "o" && idx + 1 < tokens.size && tokens[idx + 1].isWord && tokens[idx + 1].text == "clock") {
            return idx + 2
        }
        return null
    }

    private fun parseMeridiem(tokens: List<Token>, idx: Int): Pair<String, Int>? {
        if (idx >= tokens.size) return null
        val t = tokens[idx]
        if (t.isWord && (t.text == "am" || t.text == "pm")) {
            return t.text to (idx + 1)
        }
        // Handle "a.m." or "p.m." tokenized as ["a", ".", "m", "."]
        if (t.isWord && (t.text == "a" || t.text == "p") &&
            idx + 2 < tokens.size &&
            !tokens[idx + 1].isWord && tokens[idx + 1].text == "." &&
            tokens[idx + 2].isWord && tokens[idx + 2].text == "m"
        ) {
            var end = idx + 3
            if (end < tokens.size && !tokens[end].isWord && tokens[end].text == ".") {
                end++
            }
            return "${t.text}m" to end
        }
        return null
    }

    private fun buildTimeToken(
        tokens: List<Token>,
        startIdx: Int,
        endIdx: Int,
        hour: Int,
        minute: Int,
        meridiem: String?,
        rawSource: String
    ): Pair<CanonicalToken, Int> {
        val canonical = if (meridiem == null && hour in 1..12) {
            String.format(Locale.ROOT, "u:%02d:%02d", hour, minute)
        } else {
            val h24 = when {
                meridiem == "pm" && hour in 1..11 -> hour + 12
                meridiem == "am" && hour == 12 -> 0
                else -> hour
            }
            String.format(Locale.ROOT, "h24:%02d:%02d", h24, minute)
        }
        val span = TextSpan(tokens[startIdx].span.start, tokens[endIdx - 1].span.endExclusive)
        return CanonicalToken(
            text = "time:$canonical",
            rawText = safeSlice(rawSource, span.start, span.endExclusive, tokens[startIdx].rawText),
            span = span,
            isWord = true,
            isNumber = true,
            numericKind = NumericKind.TIME,
            canonicalNumericValue = canonical
        ) to endIdx
    }

    private fun parseNegativeNumber(
        tokens: List<Token>,
        startIdx: Int,
        emittedSoFar: List<CanonicalToken>,
        rawSource: String
    ): Pair<CanonicalToken, Int>? {
        val first = tokens[startIdx]
        val isMinusSymbol = !first.isWord && first.text == "-"
        val isMinusWord = first.isWord && first.text in setOf("minus", "negative")
        if (!isMinusSymbol && !isMinusWord) return null
        if (startIdx + 1 >= tokens.size) return null

        // For '-', distinguish negative sign from hyphenated compound ("twenty-five" is handled as compound,
        // so only treat '-' as negative if NOT immediately preceded by a cardinal word/digit)
        if (isMinusSymbol) {
            val prev = emittedSoFar.lastOrNull()
            if (prev != null && prev.isNumber) return null
        }

        val numParse = parseCardinal(tokens, startIdx + 1, emptyList(), rawSource, allowDigitWords = true)
            ?: return null
        val (mag, endIdx) = numParse
        if (mag == 0L) return null

        val negVal = -mag
        val canonical = negVal.toString()
        val span = TextSpan(first.span.start, tokens[endIdx - 1].span.endExclusive)
        return CanonicalToken(
            text = canonical,
            rawText = safeSlice(rawSource, span.start, span.endExclusive, first.rawText),
            span = span,
            isWord = true,
            isNumber = true,
            numericKind = NumericKind.CARDINAL,
            canonicalNumericValue = canonical,
            isNegativeNumber = true
        ) to endIdx
    }

    private fun parseOrdinal(
        tokens: List<Token>,
        startIdx: Int,
        emittedSoFar: List<CanonicalToken>,
        rawSource: String
    ): Pair<CanonicalToken, Int>? {
        val first = tokens[startIdx]
        if (!first.isWord) return null

        // Digital ordinal like "2nd", "21st", "3rd"
        val digitalMatch = DIGITAL_ORDINAL_REGEX.matchEntire(first.text)
        if (digitalMatch != null) {
            val num = digitalMatch.groupValues[1].toLongOrNull() ?: return null
            val canon = formatOrdinal(num)
            return CanonicalToken(
                text = canon,
                rawText = first.rawText,
                span = first.span,
                isWord = true,
                isNumber = true,
                numericKind = NumericKind.ORDINAL,
                canonicalNumericValue = canon
            ) to (startIdx + 1)
        }

        // Guard "second" as time unit ("a second", "wait a second", "one second")
        if (first.text == "second") {
            val prevWord = emittedSoFar.lastOrNull { it.isWord }?.rawText?.lowercase(Locale.ROOT)
            if (prevWord != null && prevWord in TIME_UNIT_SECOND_PREDECESSORS) {
                return null
            }
        }

        // Direct single-word ordinal (first..nineteenth, twentieth..ninetieth, hundredth)
        val direct = ORDINAL_UNITS[first.text] ?: ORDINAL_TEENS[first.text] ?: ORDINAL_TENS[first.text]
        if (direct != null) {
            val canon = formatOrdinal(direct)
            return CanonicalToken(
                text = canon,
                rawText = first.rawText,
                span = first.span,
                isWord = true,
                isNumber = true,
                numericKind = NumericKind.ORDINAL,
                canonicalNumericValue = canon
            ) to (startIdx + 1)
        }

        // Compound ordinal like "twenty-first", "twenty first", "one hundredth", "one hundred and second"
        if (first.text in TENS) {
            var idx = startIdx + 1
            if (idx < tokens.size && !tokens[idx].isWord && tokens[idx].text == "-") idx++
            if (idx < tokens.size && tokens[idx].isWord && tokens[idx].text in ORDINAL_UNITS) {
                val total = TENS.getValue(first.text) + ORDINAL_UNITS.getValue(tokens[idx].text)
                val canon = formatOrdinal(total)
                val span = TextSpan(first.span.start, tokens[idx].span.endExclusive)
                return CanonicalToken(
                    text = canon,
                    rawText = safeSlice(rawSource, span.start, span.endExclusive, first.rawText),
                    span = span,
                    isWord = true,
                    isNumber = true,
                    numericKind = NumericKind.ORDINAL,
                    canonicalNumericValue = canon
                ) to (idx + 1)
            }
        }

        // Scale ordinal like "one hundredth", "two hundred and fifth"
        val prefixCard = parseCardinal(tokens, startIdx, emittedSoFar, rawSource, allowDigitWords = true)
        if (prefixCard != null) {
            val (base, afterBase) = prefixCard
            if (afterBase < tokens.size && tokens[afterBase].isWord && tokens[afterBase].text in ORDINAL_SCALES) {
                val scale = ORDINAL_SCALES.getValue(tokens[afterBase].text)
                val canon = formatOrdinal(base * scale)
                val span = TextSpan(first.span.start, tokens[afterBase].span.endExclusive)
                return CanonicalToken(
                    text = canon,
                    rawText = safeSlice(rawSource, span.start, span.endExclusive, first.rawText),
                    span = span,
                    isWord = true,
                    isNumber = true,
                    numericKind = NumericKind.ORDINAL,
                    canonicalNumericValue = canon
                ) to (afterBase + 1)
            }
        }

        return null
    }

    private fun formatOrdinal(n: Long): String {
        val mod100 = (n % 100L).toInt()
        val suffix = if (mod100 in 11..13) {
            "th"
        } else {
            when ((n % 10L).toInt()) {
                1 -> "st"
                2 -> "nd"
                3 -> "rd"
                else -> "th"
            }
        }
        return "$n$suffix"
    }

    private fun parseCardinal(
        tokens: List<Token>,
        startIdx: Int,
        emittedSoFar: List<CanonicalToken>,
        rawSource: String,
        allowDigitWords: Boolean
    ): Pair<Long, Int>? {
        val first = tokens[startIdx]
        if (!first.isWord) return null

        // Already digits (optionally tight comma-separated thousands like "1,500")
        if (first.isNumber) {
            var numVal = first.text.toLongOrNull() ?: return null
            var endIdx = startIdx + 1
            while (endIdx + 1 < tokens.size &&
                !tokens[endIdx].isWord && tokens[endIdx].text == "," &&
                tokens[endIdx + 1].isWord && tokens[endIdx + 1].isNumber &&
                tokens[endIdx + 1].text.length == 3 &&
                tokens[endIdx].span.start == tokens[endIdx - 1].span.endExclusive &&
                tokens[endIdx + 1].span.start == tokens[endIdx].span.endExclusive
            ) {
                val group = tokens[endIdx + 1].text.toLongOrNull() ?: break
                numVal = numVal * 1000L + group
                endIdx += 2
            }
            return numVal to endIdx
        }

        // Guard pronoun "one" ("this one", "that one", "the one", "a good one") unless forming "one hundred"/"one thousand"
        if (first.text == "one") {
            val nextWord = (startIdx + 1 until tokens.size).firstOrNull { tokens[it].isWord }?.let { tokens[it].text }
            val formsScale = nextWord == "hundred" || nextWord == "thousand" || nextWord == "million"
            if (!formsScale) {
                val prevWord = emittedSoFar.lastOrNull { it.isWord }?.rawText?.lowercase(Locale.ROOT)
                if (prevWord != null && prevWord in PRONOUN_ONE_PREDECESSORS) {
                    return null
                }
            }
        }

        // Guard "a hundred" / "a thousand"
        if (first.text == "a") {
            val next = tokens.getOrNull(startIdx + 1)
            if (next == null || !next.isWord || next.text !in setOf("hundred", "thousand", "million")) {
                return null
            }
        }

        if (!allowDigitWords) return null

        var i = startIdx
        var total = 0L
        var current = 0L
        var parsedAny = false
        var lastTokenConsumed = startIdx
        var sawHyphenAfterTens = false

        while (i < tokens.size) {
            val t = tokens[i]
            if (!t.isWord) {
                // Allow single hyphen between tens and unit ("twenty-five")
                if (t.text == "-" && parsedAny && current in 20L..90L && current % 10L == 0L &&
                    i + 1 < tokens.size && tokens[i + 1].isWord && tokens[i + 1].text in UNITS
                ) {
                    sawHyphenAfterTens = true
                    i++
                    continue
                }
                break
            }
            val w = t.text
            when {
                w == "a" && !parsedAny && i + 1 < tokens.size && tokens[i + 1].isWord &&
                    tokens[i + 1].text in setOf("hundred", "thousand", "million") -> {
                    current = 1L
                    parsedAny = true
                    lastTokenConsumed = i + 1
                    i++
                }
                w in UNITS -> {
                    val u = UNITS.getValue(w)
                    // Avoid merging consecutive standalone units ("two zero five" outside identifier context)
                    if (parsedAny && current == 0L && !sawHyphenAfterTens) {
                        // e.g. after "hundred", adding unit is valid ("one hundred five")
                        if (total == 0L) break
                    }
                    if (parsedAny && current > 0L && current % 10L != 0L && current < 100L) break
                    if (parsedAny && current in 1L..19L) break
                    current += u
                    parsedAny = true
                    sawHyphenAfterTens = false
                    lastTokenConsumed = i + 1
                    i++
                }
                w in TEENS -> {
                    if (parsedAny && current > 0L && current < 100L) break
                    current += TEENS.getValue(w)
                    parsedAny = true
                    lastTokenConsumed = i + 1
                    i++
                }
                w in TENS -> {
                    if (parsedAny && current > 0L && current < 100L) break
                    current += TENS.getValue(w)
                    parsedAny = true
                    lastTokenConsumed = i + 1
                    i++
                }
                w == "hundred" -> {
                    if (!parsedAny || current == 0L || current >= 100L) break
                    current *= 100L
                    parsedAny = true
                    lastTokenConsumed = i + 1
                    i++
                }
                w == "thousand" -> {
                    if (!parsedAny || current == 0L) break
                    total += current * 1000L
                    current = 0L
                    parsedAny = true
                    lastTokenConsumed = i + 1
                    i++
                }
                w == "million" -> {
                    if (!parsedAny || current == 0L) break
                    total += current * 1_000_000L
                    current = 0L
                    parsedAny = true
                    lastTokenConsumed = i + 1
                    i++
                }
                w == "and" && parsedAny && (current >= 100L || total >= 1000L) -> {
                    val lookahead = tokens.getOrNull(i + 1)
                    val lookaheadNum = lookahead?.takeIf { it.isWord && it.isNumber }?.text?.toLongOrNull()
                    if (lookahead != null && lookahead.isWord &&
                        (lookahead.text in UNITS || lookahead.text in TEENS || lookahead.text in TENS ||
                            (lookaheadNum != null && lookaheadNum in 1L..99L))
                    ) {
                        i++
                    } else {
                        break
                    }
                }
                else -> break
            }
        }

        if (!parsedAny) return null
        return (total + current) to lastTokenConsumed
    }

    private fun Token.toCanonical(): CanonicalToken = CanonicalToken(
        text = text,
        rawText = rawText,
        span = span,
        isWord = isWord,
        isNumber = isNumber
    )

    private fun safeSlice(raw: String, start: Int, endExclusive: Int, fallback: String): String =
        if (start >= 0 && endExclusive <= raw.length && start < endExclusive) {
            raw.substring(start, endExclusive)
        } else {
            fallback
        }

    private fun containsDigitsOrCurrencySymbol(raw: String): Boolean =
        raw.any { it.isDigit() || it == '$' || it == '€' || it == '£' || it == '¥' }
}
