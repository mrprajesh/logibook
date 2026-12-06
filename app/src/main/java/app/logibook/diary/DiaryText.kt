package app.logibook.diary

/**
 * Note parsing and search, ported from the Voice Diary web app so notes get the same titles,
 * labels and ranking: `#tags` or "label X" become your labels, keyword rules add auto labels,
 * and the title is built from the most repeated meaningful words.
 */
object DiaryText {

    data class Parsed(
        val text: String,
        val userLabels: List<String>,
        val autoLabels: List<String>,
        val keywords: List<String>,
        val urls: List<String>,
        val title: String,
    )

    private val STOP = (
        "a an the and or but if then so of to in on at by for with from as is are was were be been being " +
            "am i me my we our you your he she it its they them their this that these those there here what " +
            "which who whom when where why how not no yes do does did done have has had will would can could " +
            "should shall may might must just very really also too only about into over under again more most " +
            "some any all each other such own same than up down out off once ok okay like get got go going went " +
            "want need let lets thing things today yesterday tomorrow"
        ).split(" ").toHashSet()

    private val RULES: List<Pair<String, Regex>> = listOf(
        "video" to """youtube\.com|youtu\.be|\bvideo\b|\bwatched\b""",
        "link" to """https?://""",
        "todo" to """\b(to ?do|need to|have to|remind|remember to|buy|call|pay|book|schedule|deadline)\b""",
        "idea" to """\b(idea|maybe we|what if|could build|thought)\b""",
        "work" to """\b(work|office|meeting|manager|team|project|compiler|gpu|shader|kernel|review|deadline)\b""",
        "family" to """\b(wife|son|daughter|kids?|mom|mother|dad|father|amma|appa|family|parents)\b""",
        "money" to """(₹|\brs\.?\b|\brupees?\b|\binvest|\bbill\b|\bemi\b|\bloan\b|\bsalary\b|\bbank\b)""",
        "health" to """\b(gym|walk|run|doctor|sleep|diet|yoga|medicine|exercise)\b""",
        "reading" to """\b(paper|article|book|arxiv|blog)\b""",
    ).map { (name, re) -> name to Regex(re, RegexOption.IGNORE_CASE) }

    private val WORD = Regex("""[\p{L}\p{N}]+""")
    private val HASHTAG = Regex("""(^|\s)#([\p{L}\p{N}_-]+)""")
    private val SPOKEN_LABEL = Regex("""\b(?:hashtag|label)\s+([\p{L}\p{N}_-]+)""", RegexOption.IGNORE_CASE)
    private val URL = Regex("""https?://\S+""", RegexOption.IGNORE_CASE)
    private val DIGITS = Regex("""^\d+$""")

    fun stem(w: String): String = when {
        w.length > 5 && w.endsWith("ing") -> w.dropLast(3)
        w.length > 4 && w.endsWith("ed") -> w.dropLast(2)
        w.length > 3 && w.endsWith("es") -> w.dropLast(2)
        w.length > 3 && w.endsWith("s") -> w.dropLast(1)
        else -> w
    }

    fun tokens(s: String): List<String> = WORD.findAll(s.lowercase()).map { it.value }.toList()

    fun norm(label: String): String = label.trim().lowercase()
        .replace(Regex("""\s+"""), "-")
        .replace(Regex("""[^\p{L}\p{N}_-]"""), "")
        .replace(Regex("-+"), "-")
        .trim('-')

    fun parse(raw: String): Parsed {
        val user = mutableListOf<String>()
        var text = raw.trim()
        text = HASHTAG.replace(text) { m -> user += norm(m.groupValues[2]); m.groupValues[1] }
        text = SPOKEN_LABEL.replace(text) { m -> user += norm(m.groupValues[1]); "" }
        text = text.replace(Regex("""[ \t]{2,}"""), " ").replace(Regex("""\s+([.,!?])"""), "$1").trim()

        val urls = URL.findAll(text).map { it.value }.toList()
        val plain = URL.replace(text, " ")
        val freq = keywordFrequency(plain)
        val userSet = user.filter { it.isNotEmpty() }.distinct()

        val auto = mutableListOf<String>()
        for ((name, re) in RULES) {
            if (re.containsMatchIn(text) && name !in userSet && !(name == "link" && "video" in auto)) auto += name
            if (auto.size >= 3) break
        }
        if (auto.size < 2) {
            freq.entries
                .filter { (k, _) -> k.length > 3 && k !in userSet && k !in auto }
                .sortedWith(compareByDescending<Map.Entry<String, Int>> { it.value }.thenByDescending { it.key.length })
                .forEach { if (auto.size < 2) auto += it.key }
        }
        if (userSet.isEmpty() && auto.isEmpty()) auto += "note"

        return Parsed(text, userSet, auto, freq.keys.toList(), urls, makeTitle(plain.ifBlank { text }))
    }

    fun keywords(text: String): List<String> = keywordFrequency(URL.replace(text, " ")).keys.toList()

    private fun keywordFrequency(plain: String): LinkedHashMap<String, Int> {
        val freq = LinkedHashMap<String, Int>()
        for (t in tokens(plain)) {
            if (t.length < 3 || t in STOP || DIGITS.matches(t)) continue
            freq.merge(stem(t), 1, Int::plus)
        }
        return freq
    }

    fun makeTitle(t: String): String {
        val s = t.replace(Regex("""\s+"""), " ").trim()
        if (s.isEmpty()) return "Untitled note"

        class Seen(val w: String, val pos: Int) { var n = 0 }
        val seen = LinkedHashMap<String, Seen>()
        var pos = 0
        for (m in WORD.findAll(s)) {
            pos++
            val lw = m.value.lowercase()
            if (lw.length < 3 || lw in STOP || DIGITS.matches(lw)) continue
            seen.getOrPut(stem(lw)) { Seen(lw, pos) }.n++
        }
        val top = seen.values
            .sortedByDescending { it.n * 3 - it.pos / 10.0 }
            .take(4)
            .sortedBy { it.pos }
        if (top.isEmpty()) {
            var first = s.split(Regex("""(?<=[.!?])\s""")).first()
            if (first.length > 60) {
                first = first.take(60)
                val cut = first.lastIndexOf(' ')
                first = first.take(if (cut > 30) cut else 60) + "…"
            }
            return first.replaceFirstChar { it.uppercase() }
        }
        return top.joinToString(" ") { it.w }.replaceFirstChar { it.uppercase() }
    }

    /** Query terms: stop words dropped (unless that leaves nothing), stemmed, de-duplicated. */
    fun queryTerms(query: String): List<String> {
        val all = tokens(query)
        val terms = all.filter { it !in STOP }.map(::stem).distinct()
        return terms.ifEmpty { all.map(::stem).distinct() }
    }

    /**
     * Same weights as the web app: your label 8, auto label 4, title 3, keyword 2, plain text 1.
     * Every term must match somewhere; newer notes win ties.
     */
    fun score(
        terms: List<String>,
        title: String,
        text: String,
        userLabels: List<String>,
        autoLabels: List<String>,
        keywords: List<String>,
        createdAt: Long,
    ): Double {
        if (terms.isEmpty()) return 1.0
        val lowText = text.lowercase()
        val titleTokens = tokens(title)
        var total = 0.0
        for (q in terms) {
            fun hit(words: List<String>) = words.any { it.startsWith(q) || stem(it) == q }
            val best = when {
                hit(userLabels) -> 8
                hit(autoLabels) -> 4
                hit(titleTokens) -> 3
                hit(keywords) -> 2
                q in lowText -> 1
                else -> return 0.0
            }
            total += best
        }
        return total + createdAt / 1e13
    }

    /** Ranges in [s] to highlight: words starting with any query term. */
    fun highlightRanges(s: String, terms: List<String>): List<IntRange> {
        if (terms.isEmpty()) return emptyList()
        val alt = terms.joinToString("|") { Regex.escape(it) }
        return Regex("""\b($alt)[\p{L}\p{N}]*""", RegexOption.IGNORE_CASE).findAll(s).map { it.range }.toList()
    }

    /** Window of text around the first hit, like the web app's snippet. */
    fun snippet(text: String, terms: List<String>): String {
        if (terms.isEmpty()) return text
        val low = text.lowercase()
        val at = terms.mapNotNull { q ->
            Regex("""\b${Regex.escape(q)}""").find(low)?.range?.first
        }.minOrNull() ?: return text.take(140)
        val s = maxOf(0, at - 50)
        val e = minOf(text.length, at + 110)
        return (if (s > 0) "…" else "") + text.substring(s, e) + (if (e < text.length) "…" else "")
    }

    fun splitLabels(stored: String): List<String> = stored.split(' ').filter { it.isNotEmpty() }
    fun joinLabels(labels: List<String>): String = labels.joinToString(" ")
}
