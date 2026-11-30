package com.openminis.app.ui

import com.openminis.app.ProductionSources
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Accessibility guard: an icon-only button needs a spoken label, or TalkBack
 * reads it as an unlabeled button. Scans every production IconButton whose
 * body is only an Icon (no Text) and fails when that Icon has no
 * contentDescription, unless the button itself carries semantics.
 */
class IconOnlyButtonLabelsTest {
    private val buttons = Regex("""\b(IconButton|BadgedIconButton|FilledIconButton|FilledTonalIconButton)\s*\(""")

    private fun matching(s: String, start: Int, open: Char, close: Char): Int {
        var depth = 0
        var i = start
        while (i < s.length) {
            if (s[i] == open) depth++
            else if (s[i] == close) {
                depth--
                if (depth == 0) return i
            }
            i++
        }
        return -1
    }

    @Test
    fun `no icon-only button is left without a label`() {
        val offenders = mutableListOf<String>()
        for (file in ProductionSources.allKotlinFiles()) {
            val s = file.readText()
            for (m in buttons.findAll(s)) {
                val p = m.range.last
                val e = matching(s, p, '(', ')')
                if (e < 0) continue
                var j = e + 1
                while (j < s.length && s[j].isWhitespace()) j++
                val args = s.substring(p, e)
                val body = if (j < s.length && s[j] == '{') s.substring(j, matching(s, j, '{', '}').coerceAtLeast(j)) else args
                if ("semantics" in args) continue
                if (!("Icon(" in body || "Icons." in body)) continue
                if ("Text(" in body && "size(0.dp)" !in body) continue
                val labeled = "contentDescription = stringResource" in body || "contentDescription = \"" in body
                val unlabeled = !labeled && ("contentDescription = null" in body || "contentDescription" !in body)
                if (unlabeled) offenders += "${file.name}:${s.substring(0, m.range.first).count { it == '\n' } + 1}"
            }
        }
        assertTrue("icon-only buttons without a contentDescription: $offenders", offenders.isEmpty())
    }

    @Test
    fun `directional icons mirror in right-to-left layouts`() {
        val directional = Regex("""Icons\.(Default|Filled|Outlined|Rounded)\.(ArrowBack|ArrowForward|KeyboardArrowRight|KeyboardArrowLeft|ChevronRight|ChevronLeft|NavigateNext|NavigateBefore|ArrowRight|ArrowLeft)\b""")
        val offenders = ProductionSources.allKotlinFiles().flatMap { f ->
            f.readLines().mapIndexedNotNull { i, line ->
                if (!line.trimStart().startsWith("import") && directional.containsMatchIn(line)) "${f.name}:${i + 1}" else null
            }
        }
        assertTrue("non-mirrored directional icons: $offenders", offenders.isEmpty())
    }
}
