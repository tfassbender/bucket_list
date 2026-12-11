package com.tfassbender.bucketlist.rest

import io.quarkus.test.junit.QuarkusTest
import io.restassured.RestAssured.given
import io.restassured.http.ContentType
import org.hamcrest.Matchers.equalTo
import org.hamcrest.Matchers.notNullValue
import org.junit.jupiter.api.Test

@QuarkusTest
class AuthResourceTest {

    @Test
    fun `register then me returns the account with German as default language`() {
        val user = registerUser()

        user.request().get("/api/auth/me")
            .then().statusCode(200)
            .body("displayName", equalTo(user.name))
            .body("email", equalTo("${user.name}@example.com"))
            .body("language", equalTo("de"))
    }

    @Test
    fun `login with a wrong password returns the error code`() {
        val user = registerUser()

        given().contentType(ContentType.JSON)
            .body(mapOf("email" to "${user.name}@example.com", "password" to "wrong-password"))
            .post("/api/auth/login")
            .then().statusCode(401)
            .body("code", equalTo("INVALID_CREDENTIALS"))
    }

    @Test
    fun `me without a token is unauthorized`() {
        given().get("/api/auth/me").then().statusCode(401)
    }

    @Test
    fun `logout on all devices revokes older tokens but keeps the fresh one`() {
        val user = registerUser()
        // JWT `iat` has second precision; the old token must be from an earlier second.
        Thread.sleep(1100)

        val freshToken: String = user.request().post("/api/auth/logout-all")
            .then().statusCode(200).body("token", notNullValue())
            .extract().path("token")

        user.request().get("/api/auth/me")
            .then().statusCode(401).body("code", equalTo("TOKEN_REVOKED"))
        given().auth().oauth2(freshToken).get("/api/auth/me").then().statusCode(200)
    }

    @Test
    fun `language and display name can be changed`() {
        val user = registerUser()
        val newName = user.name.take(8) + "x"

        user.request().body(mapOf("language" to "en")).put("/api/auth/language")
            .then().statusCode(200).body("language", equalTo("en"))
        user.request().body(mapOf("displayName" to newName)).put("/api/auth/display-name")
            .then().statusCode(200).body("displayName", equalTo(newName))
        user.request().body(mapOf("language" to "xx")).put("/api/auth/language")
            .then().statusCode(400).body("code", equalTo("INVALID_LANGUAGE"))
    }

    @Test
    fun `theme is part of the account and can be changed`() {
        val user = registerUser()

        user.request().get("/api/auth/me").then().statusCode(200).body("theme", equalTo("system"))
        user.request().body(mapOf("theme" to "dark")).put("/api/auth/theme")
            .then().statusCode(200).body("theme", equalTo("dark"))
        user.request().get("/api/auth/me").then().statusCode(200).body("theme", equalTo("dark"))
        user.request().body(mapOf("theme" to "blue")).put("/api/auth/theme")
            .then().statusCode(400).body("code", equalTo("INVALID_THEME"))
    }

    @Test
    fun `email flows are disabled in the test profile`() {
        given().get("/api/auth/config").then().statusCode(200).body("emailDisabled", equalTo(true))
        given().contentType(ContentType.JSON).body(mapOf("email" to "x@example.com"))
            .post("/api/auth/forgot-password")
            .then().statusCode(503).body("code", equalTo("EMAIL_FEATURES_DISABLED"))
    }

    @Test
    fun `health is public`() {
        given().get("/api/health").then().statusCode(200).body("status", equalTo("UP"))
    }
}
