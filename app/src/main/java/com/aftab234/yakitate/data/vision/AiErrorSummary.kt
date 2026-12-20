package com.aftab234.yakitate.data.vision

/**
 * Turns the AI client's failure text ("All configured vision providers failed:" plus one technical
 * line per provider) into a short line per provider that says what went wrong in plain words.
 * The full text stays available behind "Show details".
 */
object AiErrorSummary {
    private val headers = listOf(
        "All configured vision providers failed:",
        "All configured AI providers failed:",
        "No AI provider could read the label:",
    )

    fun summarize(message: String, isItalian: Boolean): String {
        val text = message.trim()
        if (text.startsWith("No BYOK")) {
            return if (isItalian) {
                "Nessun provider AI configurato. Aggiungi la tua chiave AI nelle Impostazioni."
            } else {
                "No AI provider is set up. Add your own AI key in Settings."
            }
        }
        val header = headers.firstOrNull { text.startsWith(it) }
            ?: return if (text.length <= 160) text else reason(text, isItalian).text
        val reasons = text.removePrefix(header).lines().map { it.trim() }.filter { it.isNotEmpty() }.map { line ->
            val cut = line.indexOf("): ")
            if (cut < 0) {
                null to reason(line, isItalian)
            } else {
                val head = line.substring(0, cut)
                head.substringBeforeLast(" (", head) to reason(line.substring(cut + 3), isItalian)
            }
        }
        return buildString {
            append(if (isItalian) "Nessun provider AI ha risposto:" else "No AI provider could answer:")
            reasons.forEach { (provider, r) ->
                append("\n• ")
                if (provider != null) append(provider).append(": ")
                append(r.text)
            }
            if (reasons.isNotEmpty() && reasons.all { it.second.temporary }) {
                append(if (isItalian) "\nRiprova tra poco." else "\nTry again in a moment.")
            }
        }
    }

    private class Reason(val text: String, val temporary: Boolean)

    private fun reason(raw: String, it: Boolean): Reason {
        val m = raw.lowercase()
        return when {
            "invalid json" in m || "0 food items" in m || "no nutrition values" in m || "empty model response" in m ->
                Reason(if (it) "risposta non leggibile" else "its answer couldn't be read", true)
            "http 429" in m || "rate-limit" in m || "rate limit" in m ->
                Reason(if (it) "troppe richieste, attendi un minuto" else "too many requests, wait a minute", true)
            Regex("""http 40[13]\b""").containsMatchIn(m) ->
                Reason(if (it) "chiave API rifiutata, controllala nelle Impostazioni" else "API key rejected, check it in Settings", false)
            "http 402" in m ->
                Reason(if (it) "credito esaurito su questa chiave" else "no credit left on this key", false)
            "http 404" in m ->
                Reason(if (it) "modello non trovato, controlla il nome nelle Impostazioni" else "model not found, check its name in Settings", false)
            "http 413" in m ->
                Reason(if (it) "foto troppo grande per questo provider" else "photo too large for this provider", false)
            Regex("""http 5\d\d""").containsMatchIn(m) ->
                Reason(if (it) "temporaneamente non disponibile" else "temporarily unavailable", true)
            "timeout" in m || "timed out" in m ->
                Reason(if (it) "non ha risposto in tempo" else "took too long to answer", true)
            "unable to resolve host" in m || "failed to connect" in m || "network is unreachable" in m ||
                "no address associated" in m ->
                Reason(if (it) "nessuna connessione a internet" else "no internet connection", true)
            else -> Reason(if (raw.length > 90) raw.take(90).trimEnd() + "…" else raw, false)
        }
    }
}
