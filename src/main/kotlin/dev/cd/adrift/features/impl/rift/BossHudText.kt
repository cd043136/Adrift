package dev.cd.adrift.features.impl.rift

import net.minecraft.network.chat.Component
import net.minecraft.network.chat.MutableComponent
import net.minecraft.network.chat.Style

// thanks @bluesoulxd
// timer line: 02:41 MANIA 14.8s TWINCLAWS 1.6s
// name line: ☠ Bloodfiend V 2,356❤
object BossHudText {

    enum class Part { TIMER, MANIA, TWINCLAWS, SPECTRAL, RESURRECT, IMPEL, KILLER_SPRING, ICON, NAME, HEALTH }

    private val TIMER_LINE_PARTS = listOf(
        Part.TIMER, Part.MANIA, Part.TWINCLAWS, Part.SPECTRAL, Part.RESURRECT, Part.IMPEL, Part.KILLER_SPRING
    )
    private val NAME_LINE_PARTS = listOf(Part.ICON, Part.NAME, Part.HEALTH)

    private val TOKEN = Regex("\\S+")
    private val CLOCK = Regex("\\d+:\\d{2}")
    private val ATTACK_NAME = Regex("\\p{Lu}{2,}")

    private val BOSS_NAME = Regex("Bloodfiend(?:\\s+[IVX]+\\b)?")
    // 2,356❤ or 625/625❤
    private val BOSS_HEALTH = Regex("\\S*\u2764\uFE0F?")

    fun filter(line: Component, timer: Boolean, shown: (Part) -> Boolean): Component? {
        if ((if (timer) TIMER_LINE_PARTS else NAME_LINE_PARTS).all(shown)) return line

        // one style per char so indices match the regex ranges
        val plain = StringBuilder()
        val styles = ArrayList<Style>()
        line.visualOrderText.accept { _, style, codePoint ->
            val start = plain.length
            plain.appendCodePoint(codePoint)
            repeat(plain.length - start) { styles.add(style) }
            true
        }

        val text = plain.toString()
        val keep = visibleMask(text, if (timer) classifyTimerLine(text) else classifyNameLine(text), shown)
        if (keep.none { it }) return null
        return slice(text, styles, keep)
    }

    private fun classifyTimerLine(text: String): Array<Part?> {
        val parts = arrayOfNulls<Part>(text.length)
        val tokens = TOKEN.findAll(text).toList()
        var current: Part? = null
        var i = 0
        while (i < tokens.size) {
            val word = tokens[i].value
            var span = 1
            if (CLOCK.matches(word)) {
                current = Part.TIMER
            } else if (word.equals("KILLER", ignoreCase = true) && tokens.getOrNull(i + 1)?.value.equals("SPRING", ignoreCase = true)) {
                current = Part.KILLER_SPRING
                span = 2
            } else if (ATTACK_NAME.matches(word) || attackPart(word) != null) {
                current = attackPart(word) // null for unknown attacks, so they always stay visible
            }

            current?.let { part -> for (k in i until i + span) for (c in tokens[k].range) parts[c] = part }
            i += span
        }
        return parts
    }

    private fun classifyNameLine(text: String): Array<Part?> {
        val parts = arrayOfNulls<Part>(text.length)
        BOSS_NAME.find(text)?.range?.let {
            parts.fill(Part.ICON, 0, it.first)
            parts.fill(Part.NAME, it.first, it.last + 1)
        }
        BOSS_HEALTH.find(text)?.range?.let { parts.fill(Part.HEALTH, it.first, it.last + 1) }
        return parts
    }

    private fun attackPart(word: String): Part? = when (word.uppercase()) {
        "MANIA" -> Part.MANIA
        "TWINCLAWS" -> Part.TWINCLAWS
        "SPECTRAL" -> Part.SPECTRAL
        "RESURRECT" -> Part.RESURRECT
        "IMPEL" -> Part.IMPEL
        "KILLERSPRING" -> Part.KILLER_SPRING
        else -> null
    }

    private fun visibleMask(text: String, parts: Array<Part?>, shown: (Part) -> Boolean): BooleanArray {
        val keep = BooleanArray(text.length) { i -> parts[i]?.let(shown) ?: true }

        // clean up leftover spaces
        var last = -1
        for (i in text.indices) {
            if (!keep[i]) continue
            if (text[i].isWhitespace() && (last < 0 || text[last].isWhitespace())) keep[i] = false
            else last = i
        }
        if (last >= 0 && text[last].isWhitespace()) keep[last] = false
        return keep
    }

    private fun slice(text: String, styles: List<Style>, keep: BooleanArray): MutableComponent {
        val out = Component.empty()
        var runStart = -1
        for (i in 0..text.length) {
            val kept = i < text.length && keep[i]
            if (runStart >= 0 && (!kept || styles[i] != styles[runStart])) {
                out.append(Component.literal(text.substring(runStart, i)).setStyle(styles[runStart]))
                runStart = -1
            }
            if (kept && runStart < 0) runStart = i
        }
        return out
    }
}
