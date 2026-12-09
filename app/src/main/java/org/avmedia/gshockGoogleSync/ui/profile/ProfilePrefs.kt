package org.avmedia.gshockGoogleSync.ui.profile

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import org.avmedia.gshockGoogleSync.utils.LocalDataStorage
import java.io.File

/** The owner's name and picture, kept on the phone only. Reading a property in a composable recomposes it on change. */
object ProfilePrefs {
    private const val KEY_NAME = "ProfileName"
    private const val FILE = "profile_avatar.jpg"

    var name by mutableStateOf("")
        private set
    /** Changes each time the picture is replaced, so images reload. */
    var avatarVersion by mutableIntStateOf(0)
        private set

    private var loaded = false

    fun load(context: Context) {
        if (loaded) return
        loaded = true
        name = LocalDataStorage.get(context, KEY_NAME, "") ?: ""
    }

    fun setName(context: Context, value: String) {
        name = value.trim()
        LocalDataStorage.put(context, KEY_NAME, name)
    }

    fun avatar(context: Context): Bitmap? {
        val f = File(context.filesDir, FILE)
        return if (f.exists()) runCatching { BitmapFactory.decodeFile(f.path) }.getOrNull() else null
    }

    /** Copies the chosen picture into app storage as a 512 px square. */
    fun saveAvatar(context: Context, uri: Uri) {
        runCatching {
            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            context.contentResolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, bounds) }
            var sample = 1
            while (bounds.outWidth / (sample * 2) >= 512 && bounds.outHeight / (sample * 2) >= 512) sample *= 2
            val bmp = context.contentResolver.openInputStream(uri)?.use {
                BitmapFactory.decodeStream(it, null, BitmapFactory.Options().apply { inSampleSize = sample })
            } ?: return
            val side = minOf(bmp.width, bmp.height)
            val square = Bitmap.createBitmap(bmp, (bmp.width - side) / 2, (bmp.height - side) / 2, side, side)
            val out = Bitmap.createScaledBitmap(square, 512, 512, true)
            File(context.filesDir, FILE).outputStream().use { out.compress(Bitmap.CompressFormat.JPEG, 90, it) }
            avatarVersion++
        }
    }

    fun removeAvatar(context: Context) {
        File(context.filesDir, FILE).delete()
        avatarVersion++
    }
}
