package com.tfassbender.bucketlist.space.model

import java.time.LocalDate

/** The fixed choices offered by the list editor (Font Awesome solid icon names, accent color names). */
object ListAppearance {
    val ICONS: Set<String> = setOf(
        "plane", "mountain-sun", "umbrella-beach", "earth-europe", "person-hiking", "tent", "car", "bicycle",
        "ship", "city", "landmark", "bolt", "utensils", "wine-glass", "mug-hot", "music", "guitar", "film",
        "book", "graduation-cap", "palette", "camera", "dumbbell", "gamepad", "heart", "gift", "star",
        "seedling", "paw", "house",
    )
    val COLORS: Set<String> = setOf("sky", "coral", "amber", "mint", "violet", "pink", "lime")
}

/** The user-editable fields of a list. [normalized] trims, turns blank optionals into `null` and validates. */
data class ListFields(
    val title: String,
    val description: String?,
    val icon: String,
    val color: String,
) {
    fun normalized(): ListFields {
        val fields = ListFields(title.trim(), description.trimToNull(), icon.trim(), color.trim())
        requireValid(fields.title.length in 1..MAX_TITLE, SpaceError.INVALID_TITLE, "list title")
        requireValid((fields.description?.length ?: 0) <= MAX_DESCRIPTION, SpaceError.INVALID_DESCRIPTION, "description")
        requireValid(fields.icon in ListAppearance.ICONS, SpaceError.INVALID_ICON, "icon '${fields.icon}'")
        requireValid(fields.color in ListAppearance.COLORS, SpaceError.INVALID_COLOR, "color '${fields.color}'")
        return fields
    }

    companion object {
        const val MAX_TITLE = 100
        const val MAX_DESCRIPTION = 2000
    }
}

/** The user-editable fields of an item. [normalized] trims, turns blank optionals into `null` and validates. */
data class ItemFields(
    val title: String,
    val notes: String? = null,
    val tags: List<String> = emptyList(),
    val targetDate: LocalDate? = null,
    val link: String? = null,
    val location: String? = null,
) {
    fun normalized(): ItemFields {
        val fields = ItemFields(
            title = title.trim(),
            notes = notes.trimToNull(),
            tags = normalizeTags(tags),
            targetDate = targetDate,
            link = link.trimToNull(),
            location = location.trimToNull(),
        )
        requireValid(fields.title.length in 1..MAX_TITLE, SpaceError.INVALID_TITLE, "item title")
        requireValid((fields.notes?.length ?: 0) <= MAX_NOTES, SpaceError.INVALID_NOTES, "notes")
        requireValid((fields.location?.length ?: 0) <= MAX_LOCATION, SpaceError.INVALID_LOCATION, "location")
        requireValid(fields.link == null || isValidLink(fields.link), SpaceError.INVALID_LINK, "link")
        return fields
    }

    private fun normalizeTags(tags: List<String>): List<String> {
        val cleaned = tags.map { it.trim() }.filter { it.isNotEmpty() }.distinctBy { it.lowercase() }
        requireValid(cleaned.size <= MAX_TAGS && cleaned.all { it.length <= MAX_TAG_LENGTH }, SpaceError.INVALID_TAGS, "tags")
        return cleaned
    }

    // Only web links: anything else (e.g. `javascript:`) would be a script injection when rendered as a link.
    private fun isValidLink(link: String): Boolean =
        link.length <= MAX_LINK && LINK_PATTERN.matches(link)

    companion object {
        const val MAX_TITLE = 200
        const val MAX_NOTES = 20000
        const val MAX_TAGS = 10
        const val MAX_TAG_LENGTH = 30
        const val MAX_LINK = 2000
        const val MAX_LOCATION = 1000
        private val LINK_PATTERN = Regex("^https?://\\S+$", RegexOption.IGNORE_CASE)
    }
}

internal fun String?.trimToNull(): String? = this?.trim()?.takeIf { it.isNotEmpty() }

internal fun requireValid(condition: Boolean, error: SpaceError, what: String) {
    if (!condition) throw SpaceException(error, "Invalid $what")
}
