package com.tfassbender.bucketlist

import android.os.Bundle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.appcompat.app.AppCompatActivity
import com.tfassbender.bucketlist.ui.AppRoot

/** The only activity. AppCompat, because the account's language is applied as a per-app locale. */
class MainActivity : AppCompatActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        val container = (application as BucketListApp).container
        setContent { AppRoot(container) }
    }
}
