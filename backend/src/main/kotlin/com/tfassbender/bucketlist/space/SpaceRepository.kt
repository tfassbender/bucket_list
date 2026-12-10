package com.tfassbender.bucketlist.space

import com.fasterxml.jackson.module.kotlin.readValue
import com.tfassbender.bucketlist.space.model.Space
import com.tfassbender.bucketlist.space.model.SpaceId
import com.tfassbender.bucketlist.storage.AtomicJsonFile
import com.tfassbender.bucketlist.storage.JsonMapper
import java.io.IOException
import java.io.UncheckedIOException
import java.nio.file.Files
import java.nio.file.Path
import java.util.concurrent.ConcurrentHashMap
import kotlin.io.path.exists
import kotlin.io.path.listDirectoryEntries
import kotlin.io.path.readText

/**
 * Stores one `<dataDir>/spaces/<spaceId>.json` per space.
 *
 * All spaces are kept in memory after the first access: listing a user's spaces and finding an invite
 * scan all spaces, and the data of a hobby-sized app fits easily. Every write goes through this class,
 * so the cache stays in sync; files edited by hand need a restart.
 */
class SpaceRepository(dataDir: Path) {

    private val spacesDir: Path = dataDir.resolve("spaces")
    private val mapper = JsonMapper.create()
    private val cache: ConcurrentHashMap<SpaceId, Space> by lazy(::loadAll)

    fun save(space: Space) {
        AtomicJsonFile.write(spaceFile(space.id), mapper.writeValueAsString(space))
        cache[space.id] = space
    }

    fun findById(id: SpaceId): Space? = cache[id]

    fun findAll(): Collection<Space> = cache.values

    fun delete(id: SpaceId) {
        Files.deleteIfExists(spaceFile(id))
        cache.remove(id)
    }

    private fun loadAll(): ConcurrentHashMap<SpaceId, Space> {
        val loaded = ConcurrentHashMap<SpaceId, Space>()
        if (!spacesDir.exists()) return loaded
        spacesDir.listDirectoryEntries("*.json").map(::readSpace).forEach { loaded[it.id] = it }
        return loaded
    }

    private fun readSpace(file: Path): Space =
        try {
            mapper.readValue<Space>(file.readText())
        } catch (e: IOException) {
            throw UncheckedIOException("Failed to read space file '$file'", e)
        }

    // The id ends up in a file path, so a crafted id must not escape the data directory.
    private fun spaceFile(id: SpaceId): Path {
        val value = id.value
        require(value.isNotBlank() && value.none { it == '/' || it == '\\' } && value != "." && value != "..") {
            "Invalid space id: '$value'"
        }
        return spacesDir.resolve("$value.json")
    }
}
