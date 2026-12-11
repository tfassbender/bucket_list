package com.tfassbender.bucketlist.rest

import io.quarkus.test.junit.QuarkusTest
import io.restassured.RestAssured.given
import org.hamcrest.Matchers.containsString
import org.hamcrest.Matchers.equalTo
import org.hamcrest.Matchers.hasSize
import org.junit.jupiter.api.Test
import kotlin.test.assertContentEquals

@QuarkusTest
class ImageResourceTest {

    private val jpeg = byteArrayOf(0xFF.toByte(), 0xD8.toByte(), 0xFF.toByte(), 1, 2, 3)
    private val thumbnail = jpeg + 4

    /** Creates a list with one item in the user's personal space and returns the item's base path. */
    private fun itemPath(user: TestUser): String {
        val spaceId: String = user.request().get("/api/spaces").then().statusCode(200).extract().path("[0].id")
        val list = mapOf("title" to "Reisen", "icon" to "plane", "color" to "sky")
        val listId: String = user.request().body(list).post("/api/spaces/$spaceId/lists")
            .then().statusCode(201).extract().path("list.id")
        val itemId: String = user.request().body(mapOf("title" to "Island")).post("/api/spaces/$spaceId/lists/$listId/items")
            .then().statusCode(201).extract().path("id")
        return "/api/spaces/$spaceId/lists/$listId/items/$itemId"
    }

    private fun upload(user: TestUser, itemPath: String, image: ByteArray = jpeg) =
        given().auth().oauth2(user.token)
            .multiPart("image", "image.jpg", image, "image/jpeg")
            .multiPart("thumbnail", "thumbnail.jpg", thumbnail, "image/jpeg")
            .post("$itemPath/images")

    @Test
    fun `an uploaded image is served through its signed urls`() {
        val user = registerUser()
        val itemPath = itemPath(user)

        val response = upload(user, itemPath).then().statusCode(201)
            .body("images", hasSize<Any>(1))
            .body("images[0].createdBy", equalTo(user.id))
            .extract()
        val url: String = response.path("images[0].url")
        val thumbnailUrl: String = response.path("images[0].thumbnailUrl")

        val full = given().get(url).then().statusCode(200)
            .contentType("image/jpeg")
            .header("Cache-Control", containsString("private"))
            .extract().asByteArray()
        assertContentEquals(jpeg, full)
        assertContentEquals(thumbnail, given().get(thumbnailUrl).then().statusCode(200).extract().asByteArray())

        // The urls are also part of the item and the list.
        user.request().get(itemPath).then().statusCode(200).body("item.images[0].url", equalTo(url))
    }

    @Test
    fun `tampered, unsigned and deleted image urls give 404`() {
        val user = registerUser()
        val itemPath = itemPath(user)
        val response = upload(user, itemPath).then().statusCode(201).extract()
        val url: String = response.path("images[0].url")
        val imageId: String = response.path("images[0].id")

        given().get(url.replace("size=full", "size=thumb")).then().statusCode(404)
        given().get(url.substringBefore("&sig=") + "&sig=forged").then().statusCode(404)
        given().get("/api/images/$imageId?size=full").then().statusCode(404)

        user.request().delete("$itemPath/images/$imageId").then().statusCode(200).body("images", hasSize<Any>(0))
        given().get(url).then().statusCode(404)
    }

    @Test
    fun `uploads are checked for type and membership`() {
        val user = registerUser()
        val itemPath = itemPath(user)

        upload(user, itemPath, "<svg/>".toByteArray()).then().statusCode(400).body("code", equalTo("INVALID_IMAGE"))
        upload(registerUser(), itemPath).then().statusCode(404).body("code", equalTo("SPACE_NOT_FOUND"))
        given().multiPart("image", "image.jpg", jpeg, "image/jpeg").post("$itemPath/images").then().statusCode(401)
    }
}
