package com.tfassbender.bucketlist.space.model

// Typed ids (UUID strings), serialized as bare strings by jackson-module-kotlin.

@JvmInline
value class SpaceId(val value: String)

@JvmInline
value class ListId(val value: String)

@JvmInline
value class ItemId(val value: String)

@JvmInline
value class ImageId(val value: String)
