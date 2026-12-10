package com.tfassbender.bucketlist.space.model

import com.tfassbender.bucketlist.auth.model.UserId
import java.time.Instant

val TOBIAS = UserId("tobias")
val EVA = UserId("eva")
val MAX = UserId("max")
val NOW: Instant = Instant.parse("2026-12-10T10:00:00Z")

fun listWithItems(vararg titles: String): BucketList {
    val list = BucketList.create(ListId("list"), ListFields("Reisen", null, "plane", "sky"), TOBIAS, NOW)
    return titles.fold(list) { acc, title -> acc.addItem(Item.create(ItemId(title), ItemFields(title), TOBIAS, NOW)) }
}

fun BucketList.titles(): List<String> = items.map { it.title }
