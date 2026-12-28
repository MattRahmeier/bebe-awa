package com.cemcakmak.hydrotracker.presentation.drink

import android.content.Intent
import android.webkit.WebResourceRequest
import android.webkit.WebViewClient
import android.annotation.SuppressLint
import android.content.Context
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.view.ViewGroup
import android.webkit.WebView
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.material3.MaterialTheme

internal fun isOnline(context: Context): Boolean {
    val manager = context.getSystemService(ConnectivityManager::class.java)
    return manager.getNetworkCapabilities(manager.activeNetwork)
        ?.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET) == true
}

/** YouTube's own embedded player. It waits for her to press play. */
@SuppressLint("SetJavaScriptEnabled")
@Composable
internal fun TipVideo(id: String, modifier: Modifier = Modifier) {
    AndroidView(
        modifier = modifier.fillMaxWidth().aspectRatio(16f / 9f).clip(MaterialTheme.shapes.medium),
        factory = { context ->
            WebView(context).apply {
                layoutParams = ViewGroup.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT)
                settings.javaScriptEnabled = true
                webViewClient = object : WebViewClient() {
                    // The player's own links open in YouTube, not inside the card.
                    override fun shouldOverrideUrlLoading(view: WebView, request: WebResourceRequest): Boolean {
                        if (!request.isForMainFrame) return false
                        runCatching { context.startActivity(Intent(Intent.ACTION_VIEW, request.url)) }
                        return true
                    }
                }
                // YouTube refuses players that do not say which app or site they are in (error 153).
                loadDataWithBaseURL(
                    "https://${context.packageName}/",
                    """<html><head><meta name="viewport" content="width=device-width"><meta name="referrer" content="strict-origin-when-cross-origin"></head>
                    <body style="margin:0;background:#000"><iframe style="border:0;width:100vw;height:100vh"
                    src="https://www.youtube-nocookie.com/embed/$id?playsinline=1&rel=0"
                    allow="encrypted-media" referrerpolicy="strict-origin-when-cross-origin"></iframe></body></html>""",
                    "text/html", "utf-8", null
                )
            }
        },
        onRelease = { it.destroy() }
    )
}
