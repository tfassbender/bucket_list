package com.tfassbender.bucketlist.ui.common

import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.tfassbender.bucketlist.AppContainer

val LocalContainer = staticCompositionLocalOf<AppContainer> { error("no AppContainer provided") }

/**
 * Refetches the page's data when it is entered, when the app comes back to the foreground and when the
 * network comes back (doc/sync.md, "Android app").
 */
@Composable
fun RefreshOnResume(refresh: () -> Unit) {
    val current by rememberUpdatedState(refresh)
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    DisposableEffect(lifecycle) {
        val observer = LifecycleEventObserver { _, event -> if (event == Lifecycle.Event.ON_RESUME) current() }
        lifecycle.addObserver(observer) // fires ON_RESUME at once when the page is entered in a resumed app
        onDispose { lifecycle.removeObserver(observer) }
    }
    val connectivity = LocalContainer.current.connectivity
    LaunchedEffect(connectivity) { connectivity.onlineAgain.collect { current() } }
}

/** Sends pending saves when the app goes to the background (ON_STOP) and when the page goes away. */
@Composable
fun FlushWhenLeaving(flush: () -> Unit) {
    val current by rememberUpdatedState(flush)
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    DisposableEffect(lifecycle) {
        val observer = LifecycleEventObserver { _, event -> if (event == Lifecycle.Event.ON_STOP) current() }
        lifecycle.addObserver(observer)
        onDispose {
            lifecycle.removeObserver(observer)
            current()
        }
    }
}
