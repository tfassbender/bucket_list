package com.tfassbender.bucketlist.space

import com.tfassbender.bucketlist.storage.DataDirectory
import jakarta.enterprise.context.ApplicationScoped
import jakarta.enterprise.inject.Produces

/** Turns the plain [SpaceRepository] into a bean; the class itself stays unit-testable against a temp dir. */
@ApplicationScoped
class SpaceProducers {

    @Produces
    @ApplicationScoped
    fun spaceRepository(dataDirectory: DataDirectory): SpaceRepository = SpaceRepository(dataDirectory.path)
}
