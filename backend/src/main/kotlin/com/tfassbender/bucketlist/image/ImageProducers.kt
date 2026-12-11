package com.tfassbender.bucketlist.image

import com.tfassbender.bucketlist.storage.DataDirectory
import jakarta.enterprise.context.ApplicationScoped
import jakarta.enterprise.inject.Produces
import org.eclipse.microprofile.config.inject.ConfigProperty
import java.security.SecureRandom
import java.time.Clock
import java.util.Optional

/** Turns the plain image classes into beans; the classes themselves stay unit-testable. */
@ApplicationScoped
class ImageProducers {

    @Produces
    @ApplicationScoped
    fun imageStore(dataDirectory: DataDirectory): ImageStore = ImageStore(dataDirectory.path.resolve("images"))

    /**
     * Without a configured key, a random one is used. A restart then only invalidates the image URLs handed
     * out so far, and clients get new ones with the next refetch.
     */
    @Produces
    @ApplicationScoped
    fun imageUrlSigner(
        @ConfigProperty(name = "bucketlist.images.signing-key") configuredKey: Optional<String>,
        clock: Clock,
    ): ImageUrlSigner {
        val key = configuredKey.map { it.toByteArray() }.orElseGet { ByteArray(32).also(SecureRandom()::nextBytes) }
        return ImageUrlSigner(key, clock)
    }
}
