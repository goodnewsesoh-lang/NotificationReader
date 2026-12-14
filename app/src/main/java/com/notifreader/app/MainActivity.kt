package com.notifreader.app

import android.Manifest
import android.app.TimePickerDialog
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Typeface
import android.net.Uri
import android.os.Bundle
import android.os.PowerManager
import android.provider.Settings
import android.speech.tts.TextToSpeech
import android.view.View
import android.widget.AdapterView
import android.widget.ArrayAdapter
import android.widget.Button
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.SeekBar
import android.widget.Spinner
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import androidx.appcompat.widget.SwitchCompat
import androidx.core.app.ActivityCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import java.util.Locale
import kotlin.math.roundToInt

class MainActivity : AppCompatActivity() {

    private lateinit var prefs: Prefs
    private lateinit var accessStatus: TextView
    private lateinit var callStatus: TextView
    private lateinit var accessibilityStatus: TextView
    private lateinit var appsButton: Button
    private lateinit var languageSpinner: Spinner
    private lateinit var voiceSpinner: Spinner
    private lateinit var rateLabel: TextView
    private lateinit var volumeLabel: TextView
    private lateinit var startButton: Button
    private lateinit var endButton: Button

    private var languageTags: List<String> = listOf("")
    private var voiceNames: List<String> = listOf("")

    private fun dp(v: Int) = (v * resources.displayMetrics.density).toInt()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        prefs = Prefs(this)
        setContentView(buildUi())
        Speaker.withTts(this) { t -> fillLanguages(t) }
    }

    override fun onResume() {
        super.onResume()
        refresh()
    }

    // ---------- UI building ----------

    private fun heading(text: String): TextView = TextView(this).apply {
        this.text = text
        textSize = 18f
        setTypeface(typeface, Typeface.BOLD)
        setPadding(0, dp(20), 0, dp(4))
    }

    private fun plain(text: String): TextView = TextView(this).apply {
        this.text = text
        textSize = 16f
        setPadding(0, dp(6), 0, dp(2))
    }

    private fun button(text: String, onClick: () -> Unit): Button = Button(this).apply {
        this.text = text
        isAllCaps = false
        setOnClickListener { onClick() }
    }

    private fun switchRow(text: String, checked: Boolean, onChange: (Boolean) -> Unit): SwitchCompat =
        SwitchCompat(this).apply {
            this.text = text
            textSize = 16f
            isChecked = checked
            setPadding(0, dp(8), 0, dp(8))
            setOnCheckedChangeListener { _, v -> onChange(v) }
        }

    private fun seekBar(max: Int, progress: Int, onChange: (Int) -> Unit): SeekBar = SeekBar(this).apply {
        this.max = max
        this.progress = progress
        setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
            override fun onProgressChanged(seekBar: SeekBar?, p: Int, fromUser: Boolean) {
                if (fromUser) onChange(p)
            }
            override fun onStartTrackingTouch(seekBar: SeekBar?) {}
            override fun onStopTrackingTouch(seekBar: SeekBar?) {}
        })
    }

    private fun buildUi(): View {
        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(20), dp(20), dp(20), dp(40))
        }

        root.addView(TextView(this).apply {
            text = "Notification Reader"
            textSize = 26f
            setTypeface(typeface, Typeface.BOLD)
        })

        // Setup
        root.addView(heading("Setup"))
        accessStatus = plain("")
        root.addView(accessStatus)
        root.addView(button("Open notification access") {
            startActivity(Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS))
        })
        root.addView(plain("If notification access will not switch on, use Accessibility instead (one of the two is enough):"))
        accessibilityStatus = plain("")
        root.addView(accessibilityStatus)
        root.addView(button("Open accessibility settings") {
            startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS))
        })
        callStatus = plain("")
        root.addView(callStatus)
        root.addView(button("Allow call announcements") { requestCallPermissions() })
        root.addView(plain("Battery limits can stop this app in the background."))
        root.addView(button("Turn off battery limits for this app") { openBatterySettings() })

        // What to read
        root.addView(heading("What to read"))
        root.addView(switchRow("Read notifications aloud", prefs.enabled) { prefs.enabled = it })
        appsButton = button("Choose apps") {
            startActivity(Intent(this, AppsActivity::class.java))
        }
        root.addView(appsButton)

        // Voice
        root.addView(heading("Voice"))
        root.addView(plain("Language"))
        languageSpinner = Spinner(this)
        root.addView(languageSpinner)
        root.addView(plain("Voice"))
        voiceSpinner = Spinner(this)
        root.addView(voiceSpinner)

        rateLabel = plain("")
        root.addView(rateLabel)
        val rateProgress = ((prefs.rate - 0.5f) / 0.05f).roundToInt().coerceIn(0, 30)
        updateRateLabel()
        root.addView(seekBar(30, rateProgress) { p ->
            prefs.rate = 0.5f + p * 0.05f
            updateRateLabel()
        })

        volumeLabel = plain("")
        root.addView(volumeLabel)
        updateVolumeLabel()
        root.addView(seekBar(100, (prefs.volume * 100).roundToInt().coerceIn(0, 100)) { p ->
            prefs.volume = p / 100f
            updateVolumeLabel()
        })

        root.addView(button("Test the voice") {
            Speaker.speak(
                this,
                "Hello. This is how I will read your notifications. WhatsApp message from John.",
                true
            )
        })

        // Privacy and quiet
        root.addView(heading("Privacy"))
        root.addView(switchRow("Headphones only (stay silent unless headphones are connected)", prefs.headphonesOnly) {
            prefs.headphonesOnly = it
        })

        root.addView(heading("Quiet hours"))
        root.addView(switchRow("Stay silent during quiet hours", prefs.quietEnabled) { prefs.quietEnabled = it })
        startButton = button("") { pickTime(true) }
        endButton = button("") { pickTime(false) }
        root.addView(startButton)
        root.addView(endButton)
        updateTimeButtons()
        root.addView(switchRow("Still announce calls during quiet hours", prefs.callsInQuiet) {
            prefs.callsInQuiet = it
        })

        return ScrollView(this).apply { addView(root) }
    }

    // ---------- Language and voice pickers ----------

    private fun fillLanguages(t: TextToSpeech) {
        val locales = (t.availableLanguages ?: emptySet<Locale>())
            .filter { it.language.isNotEmpty() }
            .sortedBy { it.displayName }
        languageTags = listOf("") + locales.map { it.toLanguageTag() }
        val names = listOf("Phone default") + locales.map { it.displayName }
        languageSpinner.adapter = ArrayAdapter(this, android.R.layout.simple_spinner_dropdown_item, names)
        languageSpinner.setSelection(languageTags.indexOf(prefs.languageTag).coerceAtLeast(0))
        languageSpinner.onItemSelectedListener = object : AdapterView.OnItemSelectedListener {
            override fun onItemSelected(parent: AdapterView<*>?, view: View?, position: Int, id: Long) {
                val tag = languageTags.getOrElse(position) { "" }
                if (tag != prefs.languageTag) {
                    prefs.languageTag = tag
                    prefs.voiceName = ""
                    fillVoices(t)
                }
            }
            override fun onNothingSelected(parent: AdapterView<*>?) {}
        }
        fillVoices(t)
    }

    private fun fillVoices(t: TextToSpeech) {
        val tag = prefs.languageTag
        val lang = if (tag.isEmpty()) Locale.getDefault().language else Locale.forLanguageTag(tag).language
        val voices = (t.voices ?: emptySet())
            .filter { it.locale.language == lang }
            .sortedWith(compareBy({ it.isNetworkConnectionRequired }, { it.name }))
        voiceNames = listOf("") + voices.map { it.name }
        val names = listOf("Default voice") + voices.mapIndexed { i, v ->
            val place = v.locale.displayCountry.ifEmpty { v.locale.displayLanguage }
            "Voice ${i + 1} ($place)" + if (v.isNetworkConnectionRequired) " - online" else ""
        }
        voiceSpinner.adapter = ArrayAdapter(this, android.R.layout.simple_spinner_dropdown_item, names)
        voiceSpinner.setSelection(voiceNames.indexOf(prefs.voiceName).coerceAtLeast(0))
        voiceSpinner.onItemSelectedListener = object : AdapterView.OnItemSelectedListener {
            override fun onItemSelected(parent: AdapterView<*>?, view: View?, position: Int, id: Long) {
                prefs.voiceName = voiceNames.getOrElse(position) { "" }
            }
            override fun onNothingSelected(parent: AdapterView<*>?) {}
        }
    }

    // ---------- Labels ----------

    private fun updateRateLabel() {
        rateLabel.text = String.format(Locale.US, "Speed: %.2fx", prefs.rate)
    }

    private fun updateVolumeLabel() {
        volumeLabel.text = "Volume: ${(prefs.volume * 100).roundToInt()}%"
    }

    private fun formatTime(minutes: Int) = String.format(Locale.US, "%02d:%02d", minutes / 60, minutes % 60)

    private fun updateTimeButtons() {
        startButton.text = "Quiet from: ${formatTime(prefs.quietStart)}"
        endButton.text = "Quiet until: ${formatTime(prefs.quietEnd)}"
    }

    private fun pickTime(isStart: Boolean) {
        val current = if (isStart) prefs.quietStart else prefs.quietEnd
        TimePickerDialog(this, { _, h, m ->
            if (isStart) prefs.quietStart = h * 60 + m else prefs.quietEnd = h * 60 + m
            updateTimeButtons()
        }, current / 60, current % 60, true).show()
    }

    // ---------- Permissions and status ----------

    private val callPermissions = arrayOf(
        Manifest.permission.READ_PHONE_STATE,
        Manifest.permission.READ_CALL_LOG,
        Manifest.permission.READ_CONTACTS
    )

    private fun callPermissionsGranted() = callPermissions.all {
        ContextCompat.checkSelfPermission(this, it) == PackageManager.PERMISSION_GRANTED
    }

    private fun requestCallPermissions() {
        if (callPermissionsGranted()) {
            Toast.makeText(this, "Call announcements are already allowed", Toast.LENGTH_SHORT).show()
        } else {
            ActivityCompat.requestPermissions(this, callPermissions, 100)
        }
    }

    override fun onRequestPermissionsResult(
        requestCode: Int, permissions: Array<out String>, grantResults: IntArray
    ) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults)
        refresh()
    }

    private fun openBatterySettings() {
        val pm = getSystemService(POWER_SERVICE) as PowerManager
        if (pm.isIgnoringBatteryOptimizations(packageName)) {
            Toast.makeText(this, "Battery limits are already off for this app", Toast.LENGTH_SHORT).show()
            return
        }
        try {
            startActivity(
                Intent(Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS)
                    .setData(Uri.parse("package:$packageName"))
            )
        } catch (e: Exception) {
            startActivity(Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS))
        }
    }

    private fun accessibilityEnabled(): Boolean {
        val enabled = Settings.Secure.getString(contentResolver, Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES)
            ?: return false
        return enabled.split(':').any {
            it.contains(packageName) && it.contains("ReaderAccessibilityService")
        }
    }

    private fun refresh() {
        val access = NotificationManagerCompat.getEnabledListenerPackages(this).contains(packageName)
        accessStatus.text = if (access) "Notification access: ON" else "Notification access: OFF (tap the button below)"
        accessibilityStatus.text =
            if (accessibilityEnabled()) "Accessibility access: ON" else "Accessibility access: OFF"
        callStatus.text = if (callPermissionsGranted()) "Call announcements: ON" else "Call announcements: OFF (tap the button below)"
        appsButton.text = "Choose apps (${prefs.enabledApps.size} selected)"
    }
}
