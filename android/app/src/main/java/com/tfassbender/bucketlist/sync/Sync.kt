package com.tfassbender.bucketlist.sync

import com.tfassbender.bucketlist.data.remote.BucketList
import com.tfassbender.bucketlist.data.remote.Item

// Ports of frontend/src/sync/merge.ts and changes.ts (doc/sync.md). Pure Kotlin, unit-tested like the web.

/**
 * A form's fields as a list of values, so drafts of different shapes can be merged field by field.
 * [values] and [fromValues] must use the same field order.
 */
class FieldCodec<F>(val values: (F) -> List<Any?>, val fromValues: (List<Any?>) -> F)

data class MergeResult<F>(val merged: F, val conflicts: List<Int>)

/**
 * Three-way merge for a 409 VERSION_CONFLICT: [base] is what the user started editing, [mine] their draft,
 * [theirs] the current server state. Fields changed only by one side merge automatically; a field changed
 * by both sides to different values is a conflict (its index is reported).
 */
fun <F> mergeChanges(codec: FieldCodec<F>, base: F, mine: F, theirs: F): MergeResult<F> {
    val b = codec.values(base)
    val m = codec.values(mine)
    val t = codec.values(theirs)
    val merged = t.toMutableList()
    val conflicts = mutableListOf<Int>()
    for (index in b.indices) {
        if (m[index] == b[index]) continue
        if (t[index] != b[index] && m[index] != t[index]) conflicts += index
        merged[index] = m[index]
    }
    return MergeResult(codec.fromValues(merged), conflicts)
}

/**
 * [sent] was saved as [stored] (equal to [sent] unless it was merged with someone else's changes). Typing
 * that happened while the request was running is kept; untouched fields take the stored value.
 */
fun <F> rebase(codec: FieldCodec<F>, current: F, sent: F, stored: F): F {
    val c = codec.values(current)
    val s = codec.values(sent)
    val st = codec.values(stored)
    return codec.fromValues(c.indices.map { if (c[it] == s[it]) st[it] else c[it] })
}

/**
 * What someone else changed between two versions of the data (doc/sync.md, "Changed-meanwhile banner").
 * [authors] are user ids; deletions and moves carry no author, so they only set [unknownAuthor].
 */
data class Changes(
    val changedIds: List<String> = emptyList(),
    val authors: List<String> = emptyList(),
    val unknownAuthor: Boolean = false,
) {
    val isEmpty: Boolean get() = changedIds.isEmpty() && authors.isEmpty() && !unknownAuthor

    /** Adds newer findings to what the banner already shows. */
    operator fun plus(other: Changes) = Changes(
        changedIds = (changedIds + other.changedIds).distinct(),
        authors = (authors + other.authors).distinct(),
        unknownAuthor = unknownAuthor || other.unknownAuthor,
    )

    companion object {
        val NONE = Changes()
    }
}

/** A change of one item by someone other than [me]: new (by its creator) or a higher version. */
fun itemChanges(before: Item?, after: Item, me: String): Changes {
    if (before == null) {
        return if (after.createdBy == me) Changes.NONE else Changes(listOf(after.id), listOf(after.createdBy))
    }
    if (after.version <= before.version || after.updatedBy == me) return Changes.NONE
    return Changes(listOf(after.id), listOf(after.updatedBy))
}

fun listChanges(before: BucketList, after: BucketList, me: String): Changes {
    val beforeItems = before.items.associateBy { it.id }
    var changes = Changes.NONE
    if (after.version > before.version && after.updatedBy != me) changes = changes.copy(authors = listOf(after.updatedBy))
    for (item in after.items) changes += itemChanges(beforeItems[item.id], item, me)

    val afterIds = after.items.map { it.id }.toSet()
    val removed = before.items.any { it.id !in afterIds }
    val moved = before.items.filter { it.id in afterIds }.map { it.id } != after.items.filter { it.id in beforeItems }.map { it.id }
    return if (removed || moved) changes.copy(unknownAuthor = true) else changes
}
