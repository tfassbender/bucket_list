package com.tfassbender.bucketlist.domain

import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle
import java.util.Locale

// Pure helpers ported from frontend/src/lib (no Android): keep them in step with the web app.

/** The account's theme setting (doc/design.md, "UX principles"). */
enum class Theme(val value: String) {
    SYSTEM("system"), DARK("dark"), LIGHT("light");

    companion object {
        fun fromValue(value: String?): Theme? = entries.firstOrNull { it.value == value }
    }
}

/** The UI languages; German is the default (doc/tech_stack.md). */
object Languages {
    const val DEFAULT = "de"
    val SUPPORTED = listOf("de", "en")

    /** "en-US" -> "en"; unsupported or empty -> null. */
    fun toSupported(language: String?): String? = language?.lowercase()?.substringBefore('-')?.takeIf { it in SUPPORTED }
}

/** The fixed icon and color sets of a list (doc/api.md, "Lists"); lib/listStyle.ts. */
object ListStyle {
    val ICONS = listOf(
        "plane", "mountain-sun", "umbrella-beach", "earth-europe", "person-hiking", "tent", "car", "bicycle", "ship",
        "city", "landmark", "bolt", "utensils", "wine-glass", "mug-hot", "music", "guitar", "film", "book",
        "graduation-cap", "palette", "camera", "dumbbell", "gamepad", "heart", "gift", "star", "seedling", "paw", "house",
    )
    val COLORS = listOf("sky", "coral", "amber", "mint", "violet", "pink", "lime")
    const val DEFAULT_ICON = "star"
    const val DEFAULT_COLOR = "sky"

    fun knownColor(color: String): String = if (color in COLORS) color else DEFAULT_COLOR

    fun knownIcon(icon: String): String = if (icon in ICONS) icon else DEFAULT_ICON

    /**
     * A stable accent color per user (same as personColor in lib/listStyle.ts: a 32-bit string hash of the
     * code points, using each code point's first UTF-16 unit like JavaScript's `for…of` + charCodeAt(0)).
     */
    fun personColor(userId: String): String {
        var hash = 0
        var index = 0
        while (index < userId.length) {
            val codePoint = userId.codePointAt(index)
            hash = hash * 31 + userId[index].code
            index += Character.charCount(codePoint)
        }
        return COLORS[(Math.abs(hash.toLong()) % COLORS.size).toInt()]
    }

    /** Tags get a color derived from their text, so a tag looks the same everywhere. */
    fun tagColor(tag: String): String = personColor(tag.lowercase())
}

/** Mirrors the server's "move X after Y" (null = to the top) on a local order of items or lists. */
fun <T> moveAfter(entries: List<T>, id: String, afterId: String?, idOf: (T) -> String): List<T> {
    val moving = entries.firstOrNull { idOf(it) == id } ?: return entries
    val rest = entries.filter { idOf(it) != id }
    val index = if (afterId == null) 0 else rest.indexOfFirst { idOf(it) == afterId } + 1
    return rest.subList(0, index) + moving + rest.subList(index, rest.size)
}

/** For a drag result: the entry [id] now follows, or null when it is at the top. */
fun afterIdInOrder(order: List<String>, id: String): String? {
    val index = order.indexOf(id)
    return if (index <= 0) null else order[index - 1]
}

object Tags {
    const val MAX_TAGS = 10
    const val MAX_TAG_LENGTH = 30

    /** Adds a tag unless it is empty or already there (ignoring case, as the server does); TagEditor.tsx. */
    fun add(tags: List<String>, candidate: String): List<String> {
        val tag = candidate.trim().removePrefix("#").take(MAX_TAG_LENGTH)
        if (tag.isEmpty() || tags.size >= MAX_TAGS) return tags
        if (tags.any { it.equals(tag, ignoreCase = true) }) return tags
        return tags + tag
    }

    /** All tags of a list, sorted, each with the number of items carrying it; TagFilter.tsx. */
    fun counts(tagsPerItem: List<List<String>>, locale: Locale): List<Pair<String, Int>> {
        val counts = LinkedHashMap<String, Int>()
        tagsPerItem.flatten().forEach { counts[it] = (counts[it] ?: 0) + 1 }
        val collator = java.text.Collator.getInstance(locale)
        return counts.entries.sortedWith { a, b -> collator.compare(a.key, b.key) }.map { it.key to it.value }
    }
}

object Format {
    private val SCHEME = Regex("^https?://", RegexOption.IGNORE_CASE)

    /** "example.com/path" for display; the link keeps the full URL. */
    fun displayUrl(url: String): String = url.replace(Regex("^https?://"), "").removeSuffix("/")

    fun isHttpUrl(url: String): Boolean = SCHEME.containsMatchIn(url)

    /** Empty or whitespace-only optional fields are sent as null (the server does the same). */
    fun emptyToNull(value: String): String? = value.trim().ifEmpty { null }

    fun percent(done: Int, total: Int): Int = if (total == 0) 0 else Math.round(done * 100f / total)

    /** "15. Februar 2027" / "February 15, 2027" for an instant (timestamps). */
    fun date(instant: String, locale: Locale, zone: ZoneId = ZoneId.systemDefault()): String =
        runCatching { longDate(locale).format(Instant.parse(instant).atZone(zone).toLocalDate()) }.getOrDefault(instant)

    /** The same for a local date (target dates), which doesn't shift with the time zone. */
    fun localDate(date: String, locale: Locale): String =
        runCatching { longDate(locale).format(LocalDate.parse(date)) }.getOrDefault(date)

    private fun longDate(locale: Locale): DateTimeFormatter = DateTimeFormatter.ofLocalizedDate(FormatStyle.LONG).withLocale(locale)
}

/** First letter of a name for the avatar; Avatar.tsx. */
fun initial(name: String): String = name.trim().take(1).uppercase().ifEmpty { "?" }
