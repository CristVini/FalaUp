package com.falaup.dialogue.content

/**
 * Zero-dependency strict RFC-8259 JSON parser and canonical serializer.
 * Enforces explicit byte-size, nesting depth, and element-count resource limits.
 * Rejects duplicate object keys when [rejectDuplicateKeys] is enabled.
 */
sealed interface JsonValue {
    data class Obj(val entries: Map<String, JsonValue>) : JsonValue {
        operator fun get(key: String): JsonValue? = entries[key]
        fun keys(): Set<String> = entries.keys
    }

    data class Arr(val items: List<JsonValue>) : JsonValue {
        val size: Int get() = items.size
        operator fun get(index: Int): JsonValue = items[index]
    }

    data class Str(val value: String) : JsonValue
    data class Num(val raw: String) : JsonValue {
        fun asLongOrNull(): Long? {
            if ('.' in raw || 'e' in raw || 'E' in raw) return null
            return raw.toLongOrNull()
        }

        fun asIntOrNull(): Int? = asLongOrNull()?.let { if (it in Int.MIN_VALUE..Int.MAX_VALUE) it.toInt() else null }
        fun asDoubleOrNull(): Double? = raw.toDoubleOrNull()
    }

    data class Bool(val value: Boolean) : JsonValue
    data object Null : JsonValue
}

class JsonParseException(
    val path: String,
    val isResourceLimit: Boolean = false,
    val isDuplicateKey: Boolean = false,
    message: String
) : Exception(message)

object StrictJson {
    const val DEFAULT_MAX_BYTES: Int = 512 * 1024
    const val DEFAULT_MAX_DEPTH: Int = 32
    const val DEFAULT_MAX_ELEMENTS: Int = 20_000

    fun parse(
        input: String,
        maxBytes: Int = DEFAULT_MAX_BYTES,
        maxDepth: Int = DEFAULT_MAX_DEPTH,
        maxElements: Int = DEFAULT_MAX_ELEMENTS,
        rejectDuplicateKeys: Boolean = true
    ): JsonValue {
        val byteLen = input.toByteArray(Charsets.UTF_8).size
        if (byteLen > maxBytes) {
            throw JsonParseException(
                path = "$",
                isResourceLimit = true,
                message = "JSON size ($byteLen bytes) exceeds limit of $maxBytes bytes."
            )
        }
        val parser = Parser(input, maxDepth, maxElements, rejectDuplicateKeys)
        parser.skipWs()
        val value = parser.parseValue("$", 0)
        parser.skipWs()
        if (!parser.eof()) {
            throw JsonParseException("$", message = "Unexpected trailing character at offset ${parser.pos}.")
        }
        return value
    }

    fun stringify(value: JsonValue, pretty: Boolean = false): String {
        val sb = StringBuilder()
        writeValue(sb, value, pretty, 0)
        return sb.toString()
    }

    fun escapeString(raw: String): String {
        val sb = StringBuilder(raw.length + 2)
        sb.append('"')
        for (ch in raw) {
            when (ch) {
                '"' -> sb.append("\\\"")
                '\\' -> sb.append("\\\\")
                '\b' -> sb.append("\\b")
                '\u000C' -> sb.append("\\f")
                '\n' -> sb.append("\\n")
                '\r' -> sb.append("\\r")
                '\t' -> sb.append("\\t")
                else -> if (ch.code < 0x20) {
                    sb.append("\\u")
                    sb.append(ch.code.toString(16).padStart(4, '0'))
                } else {
                    sb.append(ch)
                }
            }
        }
        sb.append('"')
        return sb.toString()
    }

    private fun writeValue(sb: StringBuilder, value: JsonValue, pretty: Boolean, indent: Int) {
        when (value) {
            is JsonValue.Null -> sb.append("null")
            is JsonValue.Bool -> sb.append(if (value.value) "true" else "false")
            is JsonValue.Num -> sb.append(value.raw)
            is JsonValue.Str -> sb.append(escapeString(value.value))
            is JsonValue.Arr -> {
                if (value.items.isEmpty()) {
                    sb.append("[]")
                    return
                }
                sb.append('[')
                value.items.forEachIndexed { idx, item ->
                    if (idx > 0) sb.append(',')
                    if (pretty) {
                        sb.append('\n')
                        repeat(indent + 2) { sb.append(' ') }
                    }
                    writeValue(sb, item, pretty, indent + 2)
                }
                if (pretty) {
                    sb.append('\n')
                    repeat(indent) { sb.append(' ') }
                }
                sb.append(']')
            }

            is JsonValue.Obj -> {
                if (value.entries.isEmpty()) {
                    sb.append("{}")
                    return
                }
                sb.append('{')
                var first = true
                for ((k, v) in value.entries) {
                    if (!first) sb.append(',')
                    first = false
                    if (pretty) {
                        sb.append('\n')
                        repeat(indent + 2) { sb.append(' ') }
                    }
                    sb.append(escapeString(k))
                    sb.append(if (pretty) ": " else ":")
                    writeValue(sb, v, pretty, indent + 2)
                }
                if (pretty) {
                    sb.append('\n')
                    repeat(indent) { sb.append(' ') }
                }
                sb.append('}')
            }
        }
    }

    private class Parser(
        private val src: String,
        private val maxDepth: Int,
        private val maxElements: Int,
        private val rejectDuplicateKeys: Boolean
    ) {
        var pos: Int = 0
        private var elements: Int = 0

        fun eof(): Boolean = pos >= src.length

        private fun bumpElement(path: String) {
            elements++
            if (elements > maxElements) {
                throw JsonParseException(
                    path = path,
                    isResourceLimit = true,
                    message = "JSON element count exceeds limit of $maxElements."
                )
            }
        }

        fun skipWs() {
            while (pos < src.length) {
                when (src[pos]) {
                    ' ', '\t', '\n', '\r' -> pos++
                    else -> return
                }
            }
        }

        fun parseValue(path: String, depth: Int): JsonValue {
            if (depth > maxDepth) {
                throw JsonParseException(
                    path = path,
                    isResourceLimit = true,
                    message = "JSON nesting depth exceeds limit of $maxDepth."
                )
            }
            bumpElement(path)
            if (eof()) throw JsonParseException(path, message = "Unexpected end of JSON input.")
            return when (src[pos]) {
                '{' -> parseObject(path, depth)
                '[' -> parseArray(path, depth)
                '"' -> JsonValue.Str(parseString(path))
                't' -> parseLiteral(path, "true", JsonValue.Bool(true))
                'f' -> parseLiteral(path, "false", JsonValue.Bool(false))
                'n' -> parseLiteral(path, "null", JsonValue.Null)
                '-', in '0'..'9' -> parseNumber(path)
                else -> throw JsonParseException(path, message = "Unexpected character '${src[pos]}' at offset $pos.")
            }
        }

        private fun parseObject(path: String, depth: Int): JsonValue.Obj {
            pos++ // '{'
            skipWs()
            val map = LinkedHashMap<String, JsonValue>()
            if (!eof() && src[pos] == '}') {
                pos++
                return JsonValue.Obj(map)
            }
            while (true) {
                skipWs()
                if (eof() || src[pos] != '"') {
                    throw JsonParseException(path, message = "Expected string key at offset $pos.")
                }
                val key = parseString(path)
                val childPath = "$path.$key"
                if (rejectDuplicateKeys && map.containsKey(key)) {
                    throw JsonParseException(
                        path = childPath,
                        isDuplicateKey = true,
                        message = "Duplicate JSON key '$key'."
                    )
                }
                skipWs()
                if (eof() || src[pos] != ':') {
                    throw JsonParseException(childPath, message = "Expected ':' after key '$key' at offset $pos.")
                }
                pos++
                skipWs()
                map[key] = parseValue(childPath, depth + 1)
                skipWs()
                if (eof()) throw JsonParseException(path, message = "Unterminated object.")
                when (src[pos]) {
                    ',' -> pos++
                    '}' -> {
                        pos++
                        return JsonValue.Obj(map)
                    }

                    else -> throw JsonParseException(path, message = "Expected ',' or '}' at offset $pos.")
                }
            }
        }

        private fun parseArray(path: String, depth: Int): JsonValue.Arr {
            pos++ // '['
            skipWs()
            val list = ArrayList<JsonValue>()
            if (!eof() && src[pos] == ']') {
                pos++
                return JsonValue.Arr(list)
            }
            var idx = 0
            while (true) {
                skipWs()
                list.add(parseValue("$path[$idx]", depth + 1))
                idx++
                skipWs()
                if (eof()) throw JsonParseException(path, message = "Unterminated array.")
                when (src[pos]) {
                    ',' -> pos++
                    ']' -> {
                        pos++
                        return JsonValue.Arr(list)
                    }

                    else -> throw JsonParseException(path, message = "Expected ',' or ']' at offset $pos.")
                }
            }
        }

        private fun parseString(path: String): String {
            pos++ // '"'
            val sb = StringBuilder()
            while (pos < src.length) {
                val ch = src[pos++]
                when {
                    ch == '"' -> return sb.toString()
                    ch == '\\' -> {
                        if (pos >= src.length) throw JsonParseException(path, message = "Unterminated escape sequence.")
                        val esc = src[pos++]
                        when (esc) {
                            '"' -> sb.append('"')
                            '\\' -> sb.append('\\')
                            '/' -> sb.append('/')
                            'b' -> sb.append('\b')
                            'f' -> sb.append('\u000C')
                            'n' -> sb.append('\n')
                            'r' -> sb.append('\r')
                            't' -> sb.append('\t')
                            'u' -> {
                                if (pos + 4 > src.length) {
                                    throw JsonParseException(path, message = "Incomplete unicode escape.")
                                }
                                val hex = src.substring(pos, pos + 4)
                                val code = hex.toIntOrNull(16)
                                    ?: throw JsonParseException(path, message = "Invalid unicode escape '\\u$hex'.")
                                sb.append(code.toChar())
                                pos += 4
                            }

                            else -> throw JsonParseException(path, message = "Invalid escape '\\$esc'.")
                        }
                    }

                    ch.code < 0x20 -> throw JsonParseException(
                        path,
                        message = "Unescaped control character U+${ch.code.toString(16).padStart(4, '0')} in string."
                    )

                    else -> sb.append(ch)
                }
            }
            throw JsonParseException(path, message = "Unterminated string literal.")
        }

        private fun parseLiteral(path: String, expected: String, result: JsonValue): JsonValue {
            if (!src.startsWith(expected, pos)) {
                throw JsonParseException(path, message = "Expected '$expected' at offset $pos.")
            }
            pos += expected.length
            return result
        }

        private fun parseNumber(path: String): JsonValue.Num {
            val start = pos
            if (src[pos] == '-') pos++
            if (eof()) throw JsonParseException(path, message = "Invalid number at offset $start.")
            if (src[pos] == '0') {
                pos++
            } else if (src[pos] in '1'..'9') {
                while (!eof() && src[pos] in '0'..'9') pos++
            } else {
                throw JsonParseException(path, message = "Invalid number at offset $start.")
            }
            if (!eof() && src[pos] == '.') {
                pos++
                if (eof() || src[pos] !in '0'..'9') {
                    throw JsonParseException(path, message = "Invalid fraction in number at offset $start.")
                }
                while (!eof() && src[pos] in '0'..'9') pos++
            }
            if (!eof() && (src[pos] == 'e' || src[pos] == 'E')) {
                pos++
                if (!eof() && (src[pos] == '+' || src[pos] == '-')) pos++
                if (eof() || src[pos] !in '0'..'9') {
                    throw JsonParseException(path, message = "Invalid exponent in number at offset $start.")
                }
                while (!eof() && src[pos] in '0'..'9') pos++
            }
            return JsonValue.Num(src.substring(start, pos))
        }
    }
}
