package com.notifreader.app

import android.content.Context
import android.os.Handler
import android.os.Looper
import android.provider.ContactsContract
import android.net.Uri
import androidx.core.content.ContextCompat
import android.Manifest
import android.content.pm.PackageManager

/** Says "Incoming call from ..." again and again until the call is answered or ends. */
object CallAnnouncer {
    private const val GENERIC = "Incoming call"
    private const val REPEAT_MS = 7000L
    private const val MAX_REPEATS = 20

    private val main = Handler(Looper.getMainLooper())
    private var appContext: Context? = null
    private var ringing = false
    private var current: String? = null
    private var count = 0

    private val repeater = object : Runnable {
        override fun run() {
            val ctx = appContext ?: return
            val text = current ?: return
            if (!ringing || count >= MAX_REPEATS) return
            count++
            val prefs = Prefs(ctx)
            if (prefs.enabled && Gate.canSpeak(ctx, prefs, isCall = true)) {
                Speaker.speak(ctx, text, true)
            }
            main.postDelayed(this, REPEAT_MS)
        }
    }

    fun onRinging(context: Context, number: String?) {
        val app = context.applicationContext
        val sentence = describe(app, number)
        main.post {
            appContext = app
            if (ringing) {
                // The system often sends a second broadcast that carries the number.
                if (sentence == GENERIC || sentence == current) return@post
            }
            ringing = true
            current = sentence
            count = 0
            main.removeCallbacks(repeater)
            main.post(repeater)
        }
    }

    fun stop() {
        main.post {
            if (ringing) Speaker.stopSpeaking()
            ringing = false
            current = null
            main.removeCallbacks(repeater)
        }
    }

    private fun describe(context: Context, number: String?): String {
        if (number.isNullOrBlank()) return GENERIC
        val name = lookupName(context, number)
        if (name != null) return "Incoming call from $name"
        val digits = number.filter { it.isDigit() }.toCharArray().joinToString(" ")
        return if (digits.isEmpty()) GENERIC else "Incoming call from $digits"
    }

    private fun lookupName(context: Context, number: String): String? {
        if (ContextCompat.checkSelfPermission(context, Manifest.permission.READ_CONTACTS)
            != PackageManager.PERMISSION_GRANTED
        ) return null
        return try {
            val uri = Uri.withAppendedPath(
                ContactsContract.PhoneLookup.CONTENT_FILTER_URI,
                Uri.encode(number)
            )
            context.contentResolver.query(
                uri,
                arrayOf(ContactsContract.PhoneLookup.DISPLAY_NAME),
                null, null, null
            )?.use { c -> if (c.moveToFirst()) c.getString(0) else null }
        } catch (e: Exception) {
            null
        }
    }
}
