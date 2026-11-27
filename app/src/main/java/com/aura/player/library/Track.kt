package com.aura.player.library

import android.net.Uri

data class Track(
    val id: Long,
    val title: String,
    val artist: String,
    val album: String,
    val durationMs: Long,
    val uri: Uri,
    val dateAddedSeconds: Long = 0,
    val sizeBytes: Long = 0,
    val albumId: Long = 0,
    val artworkUri: Uri? = null,
)
