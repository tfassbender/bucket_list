package com.tfassbender.bucketlist.rest

import io.quarkus.test.junit.QuarkusTest
import io.restassured.RestAssured.given
import org.hamcrest.Matchers.equalTo
import org.hamcrest.Matchers.hasSize
import org.junit.jupiter.api.Test

@QuarkusTest
class SpaceResourceTest {

    private val travel = mapOf("title" to "Reisen", "description" to "Orte", "icon" to "plane", "color" to "sky")

    private fun createSpace(user: TestUser, name: String): String =
        user.request().body(mapOf("name" to name)).post("/api/spaces")
            .then().statusCode(201).extract().path("id")

    private fun createList(user: TestUser, spaceId: String): String =
        user.request().body(travel).post("/api/spaces/$spaceId/lists")
            .then().statusCode(201).extract().path("list.id")

    private fun addItem(user: TestUser, spaceId: String, listId: String, body: Map<String, Any?>): String =
        user.request().body(body).post("/api/spaces/$spaceId/lists/$listId/items")
            .then().statusCode(201).extract().path("id")

    @Test
    fun `a new user has a personal space`() {
        val user = registerUser()

        user.request().get("/api/spaces")
            .then().statusCode(200)
            .body("", hasSize<Any>(1))
            .body("[0].personal", equalTo(true))
            .body("[0].name", equalTo(""))
            .body("[0].myRole", equalTo("OWNER"))
            .body("[0].members[0].displayName", equalTo(user.name))
    }

    @Test
    fun `non-members get 404 and requests without a token 401`() {
        val tobias = registerUser()
        val eva = registerUser()
        val spaceId = createSpace(tobias, "Privat")

        eva.request().get("/api/spaces/$spaceId").then().statusCode(404).body("code", equalTo("SPACE_NOT_FOUND"))
        eva.request().body(travel).post("/api/spaces/$spaceId/lists").then().statusCode(404)
        given().get("/api/spaces/$spaceId").then().statusCode(401)
    }

    @Test
    fun `invite flow lets a second user join and see the lists`() {
        val tobias = registerUser()
        val eva = registerUser()
        val spaceId = createSpace(tobias, "Tobias & Eva")
        createList(tobias, spaceId)
        val token: String = tobias.request().post("/api/spaces/$spaceId/invites")
            .then().statusCode(201).extract().path("token")

        eva.request().get("/api/invites/$token")
            .then().statusCode(200)
            .body("spaceName", equalTo("Tobias & Eva"))
            .body("invitedBy", equalTo(tobias.name))
            .body("alreadyMember", equalTo(false))
        eva.request().post("/api/invites/$token/accept")
            .then().statusCode(200)
            .body("myRole", equalTo("MEMBER"))
            .body("lists", hasSize<Any>(1))
            .body("people.${tobias.id}", equalTo(tobias.name))
        eva.request().post("/api/invites/$token/accept").then().statusCode(404).body("code", equalTo("INVITE_NOT_FOUND"))
    }

    @Test
    fun `owner leaving hands over, last member leaving deletes`() {
        val tobias = registerUser()
        val eva = registerUser()
        val spaceId = createSpace(tobias, "Zusammen")
        val token: String = tobias.request().post("/api/spaces/$spaceId/invites").then().extract().path("token")
        eva.request().post("/api/invites/$token/accept").then().statusCode(200)

        tobias.request().body("{}").post("/api/spaces/$spaceId/leave")
            .then().statusCode(400).body("code", equalTo("NEW_OWNER_REQUIRED"))
        tobias.request().body(mapOf("newOwnerId" to eva.id)).post("/api/spaces/$spaceId/leave").then().statusCode(204)
        eva.request().get("/api/spaces/$spaceId").then().statusCode(200).body("myRole", equalTo("OWNER"))
        eva.request().body("{}").post("/api/spaces/$spaceId/leave").then().statusCode(204)
        eva.request().get("/api/spaces/$spaceId").then().statusCode(404)
    }

    @Test
    fun `list update with an outdated version returns 409 with the current list`() {
        val user = registerUser()
        val spaceId = createSpace(user, "Zusammen")
        val listId = createList(user, spaceId)
        val update = travel + ("baseVersion" to 1) + ("title" to "Weltreise")

        user.request().body(update).patch("/api/spaces/$spaceId/lists/$listId")
            .then().statusCode(200).body("list.version", equalTo(2)).body("list.title", equalTo("Weltreise"))
        user.request().body(update + ("title" to "Alt")).patch("/api/spaces/$spaceId/lists/$listId")
            .then().statusCode(409)
            .body("code", equalTo("VERSION_CONFLICT"))
            .body("current.title", equalTo("Weltreise"))
            .body("current.version", equalTo(2))
        user.request().body(travel).patch("/api/spaces/$spaceId/lists/$listId")
            .then().statusCode(400).body("code", equalTo("INVALID_REQUEST"))
    }

    @Test
    fun `item lifecycle with check off, move, edit and delete`() {
        val user = registerUser()
        val spaceId = createSpace(user, "Zusammen")
        val listId = createList(user, spaceId)
        val base = "/api/spaces/$spaceId/lists/$listId"
        val island = addItem(user, spaceId, listId, mapOf("title" to "Island", "tags" to listOf("Natur"), "targetDate" to "2027-06-30"))
        val japan = addItem(user, spaceId, listId, mapOf("title" to "Japan"))

        user.request().body(mapOf("done" to true)).post("$base/items/$island/done")
            .then().statusCode(200).body("done", equalTo(true)).body("doneBy", equalTo(user.id)).body("version", equalTo(2))
        user.request().body(mapOf("afterItemId" to null)).post("$base/items/$japan/move").then().statusCode(204)
        user.request().body(mapOf("baseVersion" to 2, "title" to "Island", "link" to "https://example.com", "tags" to listOf("Natur")))
            .patch("$base/items/$island")
            .then().statusCode(200).body("link", equalTo("https://example.com")).body("targetDate", equalTo(null))
        user.request().body(mapOf("baseVersion" to 2, "title" to "x")).patch("$base/items/$island")
            .then().statusCode(409).body("current.version", equalTo(3))

        user.request().get(base)
            .then().statusCode(200)
            .body("list.items.title", equalTo(listOf("Japan", "Island")))
            .body("list.doneCount", equalTo(1))
            .body("people.${user.id}", equalTo(user.name))
        user.request().get("$base/items/$island")
            .then().statusCode(200).body("listTitle", equalTo("Reisen")).body("item.tags", equalTo(listOf("Natur")))

        user.request().delete("$base/items/$japan").then().statusCode(204)
        user.request().get("$base/items/$japan").then().statusCode(404).body("code", equalTo("ITEM_NOT_FOUND"))
    }

    @Test
    fun `target date is returned as an ISO date and invalid fields give their error code`() {
        val user = registerUser()
        val spaceId = createSpace(user, "Zusammen")
        val listId = createList(user, spaceId)
        val base = "/api/spaces/$spaceId/lists/$listId/items"

        user.request().body(mapOf("title" to "Island", "targetDate" to "2027-06-30")).post(base)
            .then().statusCode(201).body("targetDate", equalTo("2027-06-30"))
        user.request().body(mapOf("title" to "x", "link" to "javascript:alert(1)")).post(base)
            .then().statusCode(400).body("code", equalTo("INVALID_LINK"))
        user.request().body(travel + ("icon" to "rocket")).post("/api/spaces/$spaceId/lists")
            .then().statusCode(400).body("code", equalTo("INVALID_ICON"))
    }

    @Test
    fun `a list can be moved into another space`() {
        val user = registerUser()
        val personalId: String = user.request().get("/api/spaces").then().extract().path("[0].id")
        val sharedId = createSpace(user, "Zusammen")
        val listId = createList(user, personalId)

        user.request().body(mapOf("targetSpaceId" to sharedId)).post("/api/spaces/$personalId/lists/$listId/move")
            .then().statusCode(200).body("spaceId", equalTo(sharedId))
        user.request().get("/api/spaces/$personalId").then().body("lists", hasSize<Any>(0))
        user.request().get("/api/spaces/$sharedId/lists/$listId").then().statusCode(200)
    }

    @Test
    fun `personal space can't be renamed`() {
        val user = registerUser()
        val personalId: String = user.request().get("/api/spaces").then().extract().path("[0].id")

        user.request().body(mapOf("name" to "x")).patch("/api/spaces/$personalId")
            .then().statusCode(400).body("code", equalTo("PERSONAL_SPACE"))
    }

    @Test
    fun `lists can be reordered within the space`() {
        val user = registerUser()
        val spaceId = createSpace(user, "Reihenfolge")
        val first = createList(user, spaceId)
        val second = createList(user, spaceId)

        user.request().body(mapOf("afterListId" to null)).post("/api/spaces/$spaceId/lists/$second/reorder")
            .then().statusCode(204)
        user.request().get("/api/spaces/$spaceId").then().statusCode(200)
            .body("lists.id", equalTo(listOf(second, first)))
        registerUser().request().body(mapOf("afterListId" to null)).post("/api/spaces/$spaceId/lists/$first/reorder")
            .then().statusCode(404)
    }
}
