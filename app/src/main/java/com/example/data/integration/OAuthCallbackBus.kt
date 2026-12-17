package com.example.data.integration

import android.net.Uri
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.asSharedFlow

data class OAuthCallbackEvent(
    val provider: String,
    val code: String?,
    val state: String?,
    val error: String?
)

object OAuthCallbackBus {
    private val _events = MutableSharedFlow<OAuthCallbackEvent>(extraBufferCapacity = 4)
    val events = _events.asSharedFlow()

    fun handleRedirectUri(uri: Uri?) {
        if (uri == null || uri.scheme != "sonicpsyche") return
        val provider = when (uri.host) {
            "spotify-callback" -> "spotify"
            "pinterest-callback" -> "pinterest"
            else -> return
        }
        _events.tryEmit(
            OAuthCallbackEvent(
                provider = provider,
                code = uri.getQueryParameter("code"),
                state = uri.getQueryParameter("state"),
                error = uri.getQueryParameter("error")
            )
        )
    }
}
