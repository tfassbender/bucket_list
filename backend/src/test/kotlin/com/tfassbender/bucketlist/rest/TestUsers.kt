package com.tfassbender.bucketlist.rest

import io.restassured.RestAssured.given
import io.restassured.http.ContentType
import io.restassured.specification.RequestSpecification
import java.util.UUID

/** A registered test user (email is disabled in the test profile, so registration returns a token). */
data class TestUser(val id: String, val name: String, val token: String)

fun registerUser(): TestUser {
    val name = "u" + UUID.randomUUID().toString().take(8)
    val response = given()
        .contentType(ContentType.JSON)
        .body(mapOf("email" to "$name@example.com", "displayName" to name, "password" to "secret-password"))
        .post("/api/auth/register")
        .then().statusCode(201)
        .extract()
    return TestUser(response.path("userId"), name, response.path("token"))
}

fun TestUser.request(): RequestSpecification = given().auth().oauth2(token).contentType(ContentType.JSON)
