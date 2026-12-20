package com.aftab234.yakitate.data.vision

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject

/**
 * Recovers JSON that AI models get slightly wrong: a bracket missing or misplaced, a comma before a
 * closing bracket, or a reply cut off mid-way. Only used after a strict parse has failed.
 */
internal object LenientJson {
    private val json = Json { ignoreUnknownKeys = true }

    /** Parses [text] strictly, then after [repair]; null if neither works. */
    fun parseOrNull(text: String): JsonElement? =
        runCatching { json.parseToJsonElement(text) }.getOrNull()
            ?: runCatching { json.parseToJsonElement(repair(text)) }.getOrNull()

    /**
     * Balances brackets outside strings. A closer that skips past an open object or array closes that
     * first; a closer with nothing of its kind open is dropped; whatever is still open at the end is
     * closed; an unterminated string is closed; and a comma right before a closer is removed.
     */
    fun repair(text: String): String {
        val out = StringBuilder(text.length + 8)
        val open = ArrayDeque<Char>() // expected closers, innermost last
        var inString = false
        var escaped = false
        for (c in text) {
            if (inString) {
                out.append(c)
                when {
                    escaped -> escaped = false
                    c == '\\' -> escaped = true
                    c == '"' -> inString = false
                }
                continue
            }
            when (c) {
                '"' -> {
                    inString = true
                    out.append(c)
                }
                '{' -> {
                    open.addLast('}')
                    out.append(c)
                }
                '[' -> {
                    open.addLast(']')
                    out.append(c)
                }
                '}', ']' -> if (c in open) {
                    while (true) {
                        val closer = open.removeLast()
                        dropTrailingComma(out)
                        out.append(closer)
                        if (closer == c) break
                    }
                }
                else -> out.append(c)
            }
        }
        if (inString) out.append('"')
        while (open.isNotEmpty()) {
            dropTrailingComma(out)
            out.append(open.removeLast())
        }
        return out.toString()
    }

    /**
     * Every complete `{...}` in [text] that parses on its own and passes [accept], leaving out any that
     * sit inside another accepted one. Salvages the good items from a reply whose whole doesn't parse.
     */
    fun objects(text: String, accept: (JsonObject) -> Boolean): List<JsonObject> {
        val starts = ArrayDeque<Int>()
        val found = mutableListOf<Triple<Int, Int, JsonObject>>()
        var inString = false
        var escaped = false
        text.forEachIndexed { i, c ->
            if (inString) {
                when {
                    escaped -> escaped = false
                    c == '\\' -> escaped = true
                    c == '"' -> inString = false
                }
                return@forEachIndexed
            }
            when (c) {
                '"' -> inString = true
                '{' -> starts.addLast(i)
                '}' -> if (starts.isNotEmpty()) {
                    val start = starts.removeLast()
                    val obj = runCatching { json.parseToJsonElement(text.substring(start, i + 1)) }.getOrNull()
                    if (obj is JsonObject && accept(obj)) found += Triple(start, i, obj)
                }
            }
        }
        val kept = mutableListOf<Triple<Int, Int, JsonObject>>()
        for (candidate in found.sortedBy { it.first }) {
            val inside = kept.any { candidate.first > it.first && candidate.second < it.second }
            if (!inside) kept += candidate
        }
        return kept.map { it.third }
    }

    private fun dropTrailingComma(out: StringBuilder) {
        var end = out.length
        while (end > 0 && out[end - 1].isWhitespace()) end--
        if (end > 0 && out[end - 1] == ',') out.setLength(end - 1)
    }
}
