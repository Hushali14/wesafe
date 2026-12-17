package com.bhanu.wesafe

import android.os.Handler
import android.os.Looper
import android.util.Log
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/** Tiny shared state so the service can tell the screen what is happening. */
object AppState {
    @Volatile var connection: String = "Protection is off"
    @Volatile var lastEvent: String = "-"
    @Volatile var photosReceived: Int = 0
    @Volatile var photosUploaded: Int = 0
    @Volatile var listener: (() -> Unit)? = null

    private val main = Handler(Looper.getMainLooper())

    private fun changed() {
        main.post { listener?.invoke() }
    }

    fun showConnection(text: String) {
        connection = text
        changed()
    }

    fun event(text: String) {
        val time = SimpleDateFormat("HH:mm:ss", Locale.US).format(Date())
        lastEvent = "$time  $text"
        Log.i("WeSafe", text)
        changed()
    }

    @Synchronized
    fun photoReceived() {
        photosReceived++
        changed()
    }

    @Synchronized
    fun photoUploaded() {
        photosUploaded++
        changed()
    }
}
