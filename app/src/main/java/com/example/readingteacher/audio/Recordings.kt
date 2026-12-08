package com.example.readingteacher.audio

import android.content.Context
import java.io.File

/** Parent-made voice recordings, stored in app-private storage. */
object Recordings {
    fun file(context: Context, alphabetId: String, key: String): File =
        File(context.filesDir, "recordings/$alphabetId/$key.m4a")

    fun exists(context: Context, alphabetId: String, key: String): Boolean =
        file(context, alphabetId, key).exists()

    fun delete(context: Context, alphabetId: String, key: String) {
        file(context, alphabetId, key).delete()
    }
}
