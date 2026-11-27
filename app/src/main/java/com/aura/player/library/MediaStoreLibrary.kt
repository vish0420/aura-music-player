package com.aura.player.library

import android.content.ContentResolver
import android.content.ContentUris
import android.net.Uri
import android.os.Build
import android.provider.MediaStore

class MediaStoreLibrary(private val resolver: ContentResolver) {
    fun loadTracks(): List<Track> {
        val collection = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            MediaStore.Audio.Media.getContentUri(MediaStore.VOLUME_EXTERNAL)
        } else {
            MediaStore.Audio.Media.EXTERNAL_CONTENT_URI
        }
        val projection = arrayOf(
            MediaStore.Audio.Media._ID, MediaStore.Audio.Media.TITLE, MediaStore.Audio.Media.ARTIST,
            MediaStore.Audio.Media.ALBUM, MediaStore.Audio.Media.DURATION, MediaStore.Audio.Media.DATE_ADDED,
            MediaStore.Audio.Media.SIZE, MediaStore.Audio.Media.ALBUM_ID,
        )
        val order = "${MediaStore.Audio.Media.DATE_ADDED} DESC"
        return buildList {
            resolver.query(collection, projection, "${MediaStore.Audio.Media.IS_MUSIC} != 0", null, order)?.use { cursor ->
                val id = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media._ID); val title = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.TITLE)
                val artist = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.ARTIST); val album = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.ALBUM); val duration = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.DURATION)
                val dateAdded = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.DATE_ADDED); val size = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.SIZE)
                val albumId = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.ALBUM_ID)
                while (cursor.moveToNext()) {
                    val audioId = cursor.getLong(id)
                    val mediaAlbumId = cursor.getLong(albumId)
                    val artUri = mediaAlbumId.takeIf { it > 0 }?.let { ContentUris.withAppendedId(Uri.parse("content://media/external/audio/albumart"), it) }
                    add(Track(audioId, cursor.getString(title) ?: "Unknown title", cursor.getString(artist) ?: "Unknown artist", cursor.getString(album) ?: "Unknown album", cursor.getLong(duration), ContentUris.withAppendedId(collection, audioId), cursor.getLong(dateAdded), cursor.getLong(size), mediaAlbumId, artUri))
                }
            }
        }
    }
}
