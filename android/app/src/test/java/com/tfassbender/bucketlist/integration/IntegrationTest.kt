package com.tfassbender.bucketlist.integration

import com.tfassbender.bucketlist.data.remote.ApiClientFactory
import com.tfassbender.bucketlist.data.remote.ApiResult
import com.tfassbender.bucketlist.data.remote.BucketListApi
import com.tfassbender.bucketlist.data.remote.ItemFields
import com.tfassbender.bucketlist.data.remote.ListFields
import com.tfassbender.bucketlist.data.remote.RegisterRequest
import com.tfassbender.bucketlist.data.remote.apiCall
import com.tfassbender.bucketlist.data.remote.conflictCurrent
import com.tfassbender.bucketlist.data.remote.Item
import com.tfassbender.bucketlist.data.repo.BucketRepository
import com.tfassbender.bucketlist.data.repo.ItemKey
import com.tfassbender.bucketlist.data.repo.ListKey
import kotlinx.coroutines.runBlocking
import okhttp3.HttpUrl.Companion.toHttpUrl
import okhttp3.OkHttpClient
import okhttp3.Request
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Assume.assumeTrue
import org.junit.Before
import org.junit.Test
import java.awt.image.BufferedImage
import java.io.ByteArrayOutputStream
import java.util.UUID
import java.util.concurrent.TimeUnit
import javax.imageio.ImageIO

/**
 * The app's API layer against a running local backend (`./gradlew :backend:quarkusDev`, email disabled).
 * Skipped when no server answers. Another server: -Dbucketlist.it.baseUrl=http://localhost:4724/
 * Creates disposable users, like the e2e tests.
 */
class IntegrationTest {
    private val baseUrl = System.getProperty("bucketlist.it.baseUrl") ?: "http://localhost:4724/"

    @Before
    fun serverRunning() {
        val up = runCatching {
            OkHttpClient.Builder().connectTimeout(1, TimeUnit.SECONDS).build()
                .newCall(Request.Builder().url(baseUrl + "api/health").build()).execute().use { it.isSuccessful }
        }.getOrDefault(false)
        assumeTrue("no backend at $baseUrl", up)
    }

    private class User(val api: BucketListApi, val repository: BucketRepository, val userId: String)

    private fun register(name: String): User = runBlocking {
        var token: String? = null
        val client = ApiClientFactory.okHttp(baseUrl.toHttpUrl(), { token }, {}, logRequests = false)
        val api = ApiClientFactory.api(baseUrl, client)
        val suffix = UUID.randomUUID().toString().take(6)
        val response = (apiCall { api.register(RegisterRequest("$name-$suffix@test.de", "$name$suffix", "password123", "de")) } as ApiResult.Success).value
        token = checkNotNull(response.token) { "registration needs email-disabled mode" }
        User(api, BucketRepository { api }, response.userId)
    }

    private fun <T> ApiResult<T>.ok(): T = (this as? ApiResult.Success)?.value ?: error("expected success, got $this")

    @Test
    fun `shared space, lists, items, conflicts and images`() = runBlocking {
        val tobias = register("tobias")
        val eva = register("eva")

        // Personal space on first call, then a shared space with an invite.
        assertTrue(tobias.repository.refreshSpaces().ok().single().personal)
        val space = tobias.repository.createSpace("Tobias & Eva").ok()
        val invite = tobias.repository.createInvite(space.id).ok()
        assertEquals("Tobias & Eva", eva.repository.previewInvite(invite.token).ok().spaceName)
        eva.repository.acceptInvite(invite.token).ok()
        assertEquals(2, tobias.repository.refreshSpace(space.id).ok().members.size)

        // Lists: create, reorder, versioned update.
        val travel = tobias.repository.createList(space.id, ListFields("Reisen", null, "plane", "sky")).ok()
        val food = tobias.repository.createList(space.id, ListFields("Essen", "Gerichte", "utensils", "coral")).ok()
        tobias.repository.reorderList(space.id, food.list.id, null).ok()
        assertEquals(listOf("Essen", "Reisen"), tobias.repository.refreshSpace(space.id).ok().lists.map { it.title })
        val listKey = ListKey(space.id, travel.list.id)
        tobias.repository.updateList(listKey, travel.list.version, ListFields("Reisen 2027", "", "plane", "mint")).ok()

        // Items: add, move, check off (by Eva).
        val a = tobias.repository.createItem(listKey, "Lissabon").ok()
        val b = tobias.repository.createItem(listKey, "Porto").ok()
        tobias.repository.refreshList(listKey).ok()
        tobias.repository.moveItem(listKey, b.id, null).ok()
        assertEquals(listOf("Porto", "Lissabon"), tobias.repository.refreshList(listKey).ok().list.items.map { it.title })
        val evaKey = ItemKey(space.id, travel.list.id, a.id)
        eva.repository.refreshItem(evaKey).ok()
        val done = eva.repository.setDone(evaKey, a, true).ok()
        assertEquals(eva.userId, done.doneBy)

        // A save based on an old version gets 409 with the current item.
        val fields = ItemFields("Lisbon", "Im Frühling", listOf("Europa"), "2027-04-01", "https://visitlisboa.com", "Lissabon")
        val conflict = tobias.repository.updateItem(evaKey, a.version, fields)
        val current = (conflict as ApiResult.Failure).error.conflictCurrent(Item.serializer())!!
        assertEquals(done.version, current.version)
        val saved = tobias.repository.updateItem(evaKey, current.version, fields).ok()
        assertEquals(listOf("Europa"), saved.tags)
        assertEquals("2027-04-01", saved.targetDate)

        // Images: a JPEG and its thumbnail; the signed URL needs no token.
        tobias.repository.refreshItem(evaKey).ok()
        val withImage = tobias.repository.addImage(evaKey, jpeg(800, 600), jpeg(240, 180)).ok()
        val url = baseUrl.trimEnd('/') + withImage.images.single().thumbnailUrl
        val status = OkHttpClient().newCall(Request.Builder().url(url).build()).execute().use { it.code }
        assertEquals(200, status)
        assertTrue(tobias.repository.removeImage(evaKey, withImage.images.single().id).ok().images.isEmpty())

        // Move the list to the personal space, delete an item, leave the space (owner hands it over).
        val personal = tobias.repository.refreshSpaces().ok().first { it.personal }
        val moved = tobias.repository.moveList(ListKey(space.id, food.list.id), personal.id).ok()
        assertEquals(personal.id, moved.spaceId)
        tobias.repository.deleteItem(ItemKey(space.id, travel.list.id, b.id)).ok()
        assertEquals(400, (tobias.repository.leaveSpace(space.id, null) as ApiResult.Failure).error.let { (it as com.tfassbender.bucketlist.data.remote.ApiError.Server).status })
        tobias.repository.leaveSpace(space.id, eva.userId).ok()
        assertEquals("OWNER", eva.repository.refreshSpace(space.id).ok().myRole)
        assertEquals("SPACE_NOT_FOUND", (tobias.repository.refreshSpace(space.id) as ApiResult.Failure).error.code)
    }

    private fun jpeg(width: Int, height: Int): ByteArray {
        val image = BufferedImage(width, height, BufferedImage.TYPE_INT_RGB)
        val out = ByteArrayOutputStream()
        ImageIO.write(image, "jpg", out)
        return out.toByteArray()
    }
}
