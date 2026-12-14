package com.tfassbender.bucketlist.data.remote

import okhttp3.MultipartBody
import retrofit2.Response
import retrofit2.http.Body
import retrofit2.http.DELETE
import retrofit2.http.GET
import retrofit2.http.Multipart
import retrofit2.http.PATCH
import retrofit2.http.POST
import retrofit2.http.PUT
import retrofit2.http.Part
import retrofit2.http.Path

/** The endpoints of doc/api.md (the same as frontend/src/api/auth.ts and spaces.ts). */
interface BucketListApi {

    // --- Auth ---
    @GET("api/auth/config") suspend fun config(): Response<AuthConfig>
    @GET("api/auth/me") suspend fun me(): Response<Me>
    @POST("api/auth/login") suspend fun login(@Body body: LoginRequest): Response<AuthResponse>
    @POST("api/auth/register") suspend fun register(@Body body: RegisterRequest): Response<AuthResponse>
    @POST("api/auth/resend-verification") suspend fun resendVerification(@Body body: EmailRequest): Response<Unit>
    @POST("api/auth/forgot-password") suspend fun forgotPassword(@Body body: EmailRequest): Response<Unit>
    @POST("api/auth/change-password") suspend fun changePassword(@Body body: ChangePasswordRequest): Response<AuthResponse>
    @POST("api/auth/logout-all") suspend fun logoutAll(): Response<AuthResponse>
    @PUT("api/auth/language") suspend fun updateLanguage(@Body body: LanguageRequest): Response<Me>
    @PUT("api/auth/theme") suspend fun updateTheme(@Body body: ThemeRequest): Response<Me>
    @PUT("api/auth/display-name") suspend fun updateDisplayName(@Body body: DisplayNameRequest): Response<Me>

    // --- Spaces ---
    @GET("api/spaces") suspend fun spaces(): Response<List<SpaceSummary>>
    @POST("api/spaces") suspend fun createSpace(@Body body: NameRequest): Response<SpaceDetail>
    @GET("api/spaces/{spaceId}") suspend fun space(@Path("spaceId") spaceId: String): Response<SpaceDetail>
    @PATCH("api/spaces/{spaceId}") suspend fun renameSpace(@Path("spaceId") spaceId: String, @Body body: NameRequest): Response<SpaceDetail>
    @POST("api/spaces/{spaceId}/leave") suspend fun leaveSpace(@Path("spaceId") spaceId: String, @Body body: LeaveRequest): Response<Unit>
    @POST("api/spaces/{spaceId}/invites") suspend fun createInvite(@Path("spaceId") spaceId: String): Response<InviteCreated>
    @GET("api/invites/{token}") suspend fun previewInvite(@Path("token") token: String): Response<InvitePreview>
    @POST("api/invites/{token}/accept") suspend fun acceptInvite(@Path("token") token: String): Response<SpaceDetail>

    // --- Lists ---
    @POST("api/spaces/{spaceId}/lists")
    suspend fun createList(@Path("spaceId") spaceId: String, @Body body: ListFields): Response<ListDetail>

    @GET("api/spaces/{spaceId}/lists/{listId}")
    suspend fun list(@Path("spaceId") spaceId: String, @Path("listId") listId: String): Response<ListDetail>

    @PATCH("api/spaces/{spaceId}/lists/{listId}")
    suspend fun updateList(@Path("spaceId") spaceId: String, @Path("listId") listId: String, @Body body: UpdateListRequest): Response<ListDetail>

    @DELETE("api/spaces/{spaceId}/lists/{listId}")
    suspend fun deleteList(@Path("spaceId") spaceId: String, @Path("listId") listId: String): Response<Unit>

    @POST("api/spaces/{spaceId}/lists/{listId}/move")
    suspend fun moveList(@Path("spaceId") spaceId: String, @Path("listId") listId: String, @Body body: MoveListRequest): Response<ListDetail>

    @POST("api/spaces/{spaceId}/lists/{listId}/reorder")
    suspend fun reorderList(@Path("spaceId") spaceId: String, @Path("listId") listId: String, @Body body: ReorderListRequest): Response<Unit>

    // --- Items ---
    @POST("api/spaces/{spaceId}/lists/{listId}/items")
    suspend fun createItem(@Path("spaceId") spaceId: String, @Path("listId") listId: String, @Body body: CreateItemRequest): Response<Item>

    @GET("api/spaces/{spaceId}/lists/{listId}/items/{itemId}")
    suspend fun item(@Path("spaceId") spaceId: String, @Path("listId") listId: String, @Path("itemId") itemId: String): Response<ItemDetail>

    @PATCH("api/spaces/{spaceId}/lists/{listId}/items/{itemId}")
    suspend fun updateItem(
        @Path("spaceId") spaceId: String, @Path("listId") listId: String, @Path("itemId") itemId: String,
        @Body body: UpdateItemRequest,
    ): Response<Item>

    @POST("api/spaces/{spaceId}/lists/{listId}/items/{itemId}/done")
    suspend fun setDone(
        @Path("spaceId") spaceId: String, @Path("listId") listId: String, @Path("itemId") itemId: String,
        @Body body: DoneRequest,
    ): Response<Item>

    @POST("api/spaces/{spaceId}/lists/{listId}/items/{itemId}/move")
    suspend fun moveItem(
        @Path("spaceId") spaceId: String, @Path("listId") listId: String, @Path("itemId") itemId: String,
        @Body body: MoveItemRequest,
    ): Response<Unit>

    @DELETE("api/spaces/{spaceId}/lists/{listId}/items/{itemId}")
    suspend fun deleteItem(@Path("spaceId") spaceId: String, @Path("listId") listId: String, @Path("itemId") itemId: String): Response<Unit>

    @Multipart
    @POST("api/spaces/{spaceId}/lists/{listId}/items/{itemId}/images")
    suspend fun addImage(
        @Path("spaceId") spaceId: String, @Path("listId") listId: String, @Path("itemId") itemId: String,
        @Part image: MultipartBody.Part, @Part thumbnail: MultipartBody.Part,
    ): Response<Item>

    @DELETE("api/spaces/{spaceId}/lists/{listId}/items/{itemId}/images/{imageId}")
    suspend fun removeImage(
        @Path("spaceId") spaceId: String, @Path("listId") listId: String, @Path("itemId") itemId: String,
        @Path("imageId") imageId: String,
    ): Response<Item>
}
