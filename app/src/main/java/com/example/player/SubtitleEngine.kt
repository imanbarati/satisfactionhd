package com.example.player

import com.example.data.model.SubtitleCue

/**
 * PotPlayer-grade SoftSub (.srt / .ass / .ssa) parser and Persian RTL Typography Normalizer.
 * Inspired by the AradFD-SemiBold SoftSub workflow: converts Arabic ي/ك to Persian ی/ک,
 * applies ZWNJ (\u200C) half-spaces, preserves .ass sign/positioning tags, wraps RTL lines
 * with \u202B\u200F...\u202C, and exports an .ass script styled with AradFD-SemiBold.
 */
object SubtitleEngine {
    private val srtTimeRegex by lazy {
        Regex("""(\d{1,2}):(\d{2}):(\d{2})[,.](\d{1,3})\s*-->\s*(\d{1,2}):(\d{2}):(\d{2})[,.](\d{1,3})""")
    }
    private val assTagRegex by lazy { Regex("""\{[^}]*\}""") }
    private val htmlTagRegex by lazy { Regex("""<[^>]*>""") }
    private val blankLineSplitRegex by lazy { Regex("""\n\s*\n""") }
    private val zwnjPrefixRegex by lazy { Regex("""\b(می|نمی)\s+([\u0600-\u06FF])""") }
    private val zwnjSuffixRegex by lazy { Regex("""([\u0600-\u06FF])\s+(ها|های|هایی|هایش|هایم|هایت|هایمان|تر|ترین)\b""") }

    fun parse(rawText: String, normalizePersian: Boolean = true): List<SubtitleCue> {
        val cleaned = rawText.removePrefix("\uFEFF")
        return if (cleaned.contains("[Events]", ignoreCase = true) || cleaned.contains("Dialogue:", ignoreCase = true)) {
            parseAss(cleaned, normalizePersian)
        } else {
            parseSrt(cleaned, normalizePersian)
        }
    }

    private fun parseSrt(raw: String, normalizePersian: Boolean): List<SubtitleCue> {
        val blocks = raw.replace("\r\n", "\n").split(blankLineSplitRegex)
        return blocks.mapNotNull { block ->
            val lines = block.lines().map { it.trim() }.filter { it.isNotEmpty() }
            val timeIdx = lines.indexOfFirst { srtTimeRegex.containsMatchIn(it) }
            if (timeIdx < 0) return@mapNotNull null
            val m = srtTimeRegex.find(lines[timeIdx]) ?: return@mapNotNull null
            val start = toMs(m.groupValues[1], m.groupValues[2], m.groupValues[3], m.groupValues[4])
            val end = toMs(m.groupValues[5], m.groupValues[6], m.groupValues[7], m.groupValues[8])
            val body = lines.drop(timeIdx + 1).joinToString("\n").replace(htmlTagRegex, "").trim()
            if (body.isBlank()) return@mapNotNull null
            SubtitleCue(start, end, if (normalizePersian) normalizePersianLine(body) else body, false)
        }.sortedBy { it.startMs }
    }

    private fun parseAss(raw: String, normalizePersian: Boolean): List<SubtitleCue> =
        raw.lineSequence().mapNotNull { line ->
            if (!line.startsWith("Dialogue:", ignoreCase = true)) return@mapNotNull null
            val parts = line.substringAfter(":").split(",", limit = 10)
            if (parts.size < 10) return@mapNotNull null
            val start = parseAssTime(parts[1].trim()) ?: return@mapNotNull null
            val end = parseAssTime(parts[2].trim()) ?: return@mapNotNull null
            val style = parts[3].trim()
            val rawText = parts[9]
            val isSign = style.contains("sign", true) || rawText.contains("\\pos(") || rawText.contains("\\move(")
            val cleanText = rawText.replace(assTagRegex, "").replace("\\N", "\n").replace("\\n", "\n").trim()
            if (cleanText.isBlank()) return@mapNotNull null
            SubtitleCue(start, end, if (normalizePersian) normalizePersianLine(cleanText) else cleanText, isSign)
        }.sortedBy { it.startMs }.toList()

    fun normalizePersianLine(input: String): String {
        var hasPersian = false
        for (i in input.indices) {
            val ch = input[i]
            if (ch in '\u0600'..'\u06FF') {
                hasPersian = true
                break
            }
        }
        if (!hasPersian) return input
        val normalized = input
            .replace('\u064A', '\u06CC') // Arabic ي -> Persian ی
            .replace('\u0643', '\u06A9') // Arabic ك -> Persian ک
            .replace('\u0629', '\u0647') // ة -> ه
            .replace(zwnjPrefixRegex, "$1\u200C$2")
            .replace(zwnjSuffixRegex, "$1\u200C$2")
        return normalized.lines().joinToString("\n") { line ->
            val t = line.trim()
            if (t.isEmpty()) "" else "\u202B\u200F$t\u202C"
        }
    }

    fun activeCueAt(cues: List<SubtitleCue>, positionMs: Long, offsetMs: Long): SubtitleCue? {
        if (cues.isEmpty()) return null
        val t = positionMs + offsetMs
        // Binary search for fast O(log N) lookup every frame
        var lo = 0
        var hi = cues.lastIndex
        while (lo <= hi) {
            val mid = (lo + hi) ushr 1
            val c = cues[mid]
            when {
                t < c.startMs -> hi = mid - 1
                t > c.endMs -> lo = mid + 1
                else -> return c
            }
        }
        return null
    }

    fun exportNormalizedAss(cues: List<SubtitleCue>, title: String = "med34 Persian SoftSub"): String = buildString {
        appendLine("[Script Info]")
        appendLine("Title: $title")
        appendLine("ScriptType: v4.00+")
        appendLine("PlayResX: 1920")
        appendLine("PlayResY: 1080")
        appendLine()
        appendLine("[V4+ Styles]")
        appendLine("Format: Name, Fontname, Fontsize, PrimaryColour, SecondaryColour, OutlineColour, BackColour, Bold, Italic, Underline, StrikeOut, ScaleX, ScaleY, Spacing, Angle, BorderStyle, Outline, Shadow, Alignment, MarginL, MarginR, MarginV, Encoding")
        appendLine("Style: Default,AradFD-SemiBold,62,&H00FFFFFF,&H0000FFFF,&H00121212,&H80000000,-1,0,0,0,100,100,0,0,1,3.2,1.5,2,60,60,48,178")
        appendLine()
        appendLine("[Events]")
        appendLine("Format: Layer, Start, End, Style, Name, MarginL, MarginR, MarginV, Effect, Text")
        cues.forEach { c ->
            val body = normalizePersianLine(c.text).replace("\n", "\\N")
            appendLine("Dialogue: 0,${formatAssTime(c.startMs)},${formatAssTime(c.endMs)},Default,,0,0,0,,$body")
        }
    }

    private fun toMs(h: String, m: String, s: String, ms: String): Long {
        val frac = ms.padEnd(3, '0').take(3).toLongOrNull() ?: 0L
        return (h.toLongOrNull() ?: 0L) * 3_600_000L + (m.toLongOrNull() ?: 0L) * 60_000L + (s.toLongOrNull() ?: 0L) * 1000L + frac
    }

    private fun parseAssTime(raw: String): Long? {
        val p = raw.split(":", ".")
        if (p.size < 4) return null
        val cs = (p[3].padEnd(2, '0').take(2).toLongOrNull() ?: 0L) * 10L
        return (p[0].toLongOrNull() ?: 0L) * 3_600_000L + (p[1].toLongOrNull() ?: 0L) * 60_000L + (p[2].toLongOrNull() ?: 0L) * 1000L + cs
    }

    private fun formatAssTime(ms: Long): String {
        val safe = ms.coerceAtLeast(0L)
        val h = safe / 3_600_000L
        val m = (safe % 3_600_000L) / 60_000L
        val s = (safe % 60_000L) / 1000L
        val cs = (safe % 1000L) / 10L
        return String.format(java.util.Locale.US, "%d:%02d:%02d.%02d", h, m, s, cs)
    }
}
