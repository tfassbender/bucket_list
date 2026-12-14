package com.tfassbender.bucketlist

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.preferencesDataStore
import coil3.ImageLoader
import coil3.network.okhttp.OkHttpNetworkFetcherFactory
import com.tfassbender.bucketlist.data.Connectivity
import com.tfassbender.bucketlist.data.ImagePreparer
import com.tfassbender.bucketlist.data.local.DevicePreferences
import com.tfassbender.bucketlist.data.local.SessionStore
import com.tfassbender.bucketlist.data.local.TokenCipher
import com.tfassbender.bucketlist.data.remote.ApiClientFactory
import com.tfassbender.bucketlist.data.remote.BucketListApi
import com.tfassbender.bucketlist.data.repo.AuthRepository
import com.tfassbender.bucketlist.data.repo.BucketRepository
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import okhttp3.HttpUrl.Companion.toHttpUrl
import okhttp3.OkHttpClient

private val Context.dataStore: DataStore<Preferences> by preferencesDataStore(name = "bucketlist")

/** Manual dependency injection (as in the sibling apps): everything the screens need, created once. */
class AppContainer(context: Context) {
    /** Outlives the screens: pending saves are finished here when a screen goes away. */
    val appScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)

    val baseUrl: String = BuildConfig.API_BASE_URL

    val preferences = DevicePreferences(context.dataStore)

    private lateinit var api: BucketListApi

    val repository = BucketRepository { api }

    val auth = AuthRepository(
        api = { api },
        sessionStore = SessionStore(context.dataStore, TokenCipher(context)),
        scope = appScope,
        onSignedOut = { repository.clear() },
    )

    init {
        val client = ApiClientFactory.okHttp(baseUrl.toHttpUrl(), auth, auth, logRequests = BuildConfig.DEBUG)
        api = ApiClientFactory.api(baseUrl, client)
    }

    val imagePreparer = ImagePreparer(context.contentResolver)

    val connectivity = Connectivity(context)

    /** Image URLs are signed and need no token (doc/design.md, "Serving: signed URLs"). */
    val imageLoader: ImageLoader = ImageLoader.Builder(context)
        .components { add(OkHttpNetworkFetcherFactory(callFactory = { OkHttpClient() })) }
        .build()

    /** The API returns image URLs relative to the server (`/api/images/…`). */
    fun absoluteUrl(path: String): String = if (path.startsWith("http")) path else baseUrl.trimEnd('/') + path
}
