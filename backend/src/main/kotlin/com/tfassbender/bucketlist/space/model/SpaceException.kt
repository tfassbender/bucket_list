package com.tfassbender.bucketlist.space.model

/**
 * A rejected space operation. The [error] name is the stable code clients translate; the message is
 * for logs and tests only.
 */
class SpaceException(
    val error: SpaceError,
    message: String,
) : RuntimeException(message)

enum class SpaceError {
    /** Also returned to non-members, so the existence of a space isn't revealed. */
    SPACE_NOT_FOUND,
    LIST_NOT_FOUND,
    ITEM_NOT_FOUND,

    /** Unknown, expired or already used. */
    INVITE_NOT_FOUND,
    ALREADY_MEMBER,

    /** The action isn't possible on a personal space (rename, invite, leave). */
    PERSONAL_SPACE,
    NEW_OWNER_REQUIRED,
    INVALID_NEW_OWNER,
    INVALID_SPACE_NAME,
    INVALID_TITLE,
    INVALID_DESCRIPTION,
    INVALID_ICON,
    INVALID_COLOR,
    INVALID_NOTES,
    INVALID_TAGS,
    INVALID_LINK,
    INVALID_LOCATION,
    TOO_MANY_IMAGES,
}

/**
 * A versioned update was based on an outdated version. [current] is the stored [BucketList] or [Item],
 * which the client needs to merge or to show both versions.
 */
class VersionConflictException(
    val current: Any,
    message: String,
) : RuntimeException(message)
