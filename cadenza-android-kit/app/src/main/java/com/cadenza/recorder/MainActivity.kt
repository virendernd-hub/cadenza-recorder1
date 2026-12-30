package com.cadenza.recorder

import android.Manifest
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.PackageManager
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.media.MediaPlayer
import android.os.Build
import android.os.Bundle
import android.os.Environment
import android.util.TypedValue
import android.view.Gravity
import android.widget.Button
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import android.widget.Toast
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity
import androidx.appcompat.widget.SwitchCompat
import androidx.core.content.ContextCompat
import androidx.core.content.FileProvider
import java.io.File

class MainActivity : AppCompatActivity() {
    private lateinit var statusLabel: TextView
    private lateinit var recordButton: Button
    private lateinit var permissionButton: Button
    private lateinit var listContainer: LinearLayout
    private var mediaPlayer: MediaPlayer? = null

    private val permissionLauncher = registerForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) {
        updateStatusUi()
    }

    private val stateReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context?, intent: Intent?) {
            updateStatusUi()
            refreshRecordings()
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        NotificationHelper.ensureChannels(this)
        window.statusBarColor = Color.parseColor("#0B0B0C")
        window.navigationBarColor = Color.parseColor("#0B0B0C")

        val prefs = getSharedPreferences(CallStateReceiver.PREFS_NAME, Context.MODE_PRIVATE)

        val root = ScrollView(this).apply {
            setBackgroundColor(Color.parseColor("#0B0B0C"))
        }

        val container = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            val pad = dp(20)
            setPadding(pad, dp(28), pad, dp(32))
        }

        val title = TextView(this).apply {
            text = "Cadenza"
            setTextColor(Color.parseColor("#F3EFE7"))
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 34f)
            typeface = Typeface.SERIF
        }
        val subtitle = TextView(this).apply {
            text = "Private native call recorder with automatic incoming-call prompts."
            setTextColor(Color.parseColor("#8F897E"))
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 13f)
            setPadding(0, dp(4), 0, dp(20))
        }

        val card = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            background = roundedBox("#141416", "#2E2920")
            val pad = dp(18)
            setPadding(pad, pad, pad, pad)
        }

        statusLabel = TextView(this).apply {
            setTextColor(Color.parseColor("#D6B985"))
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 13f)
            setPadding(0, 0, 0, dp(12))
        }

        val autoPromptSwitch = SwitchCompat(this).apply {
            text = "Prompt automatically on incoming calls"
            setTextColor(Color.parseColor("#F3EFE7"))
            isChecked = prefs.getBoolean(CallStateReceiver.KEY_AUTO_PROMPT, true)
            setPadding(0, dp(4), 0, dp(14))
            setOnCheckedChangeListener { _, checked ->
                prefs.edit().putBoolean(CallStateReceiver.KEY_AUTO_PROMPT, checked).apply()
                Toast.makeText(
                    this@MainActivity,
                    if (checked) "Auto call prompts enabled" else "Auto call prompts paused",
                    Toast.LENGTH_SHORT
                ).show()
            }
        }

        permissionButton = makeSecondaryButton("Grant Phone & Mic Permissions").apply {
            setOnClickListener { requestAllPermissions() }
        }

        recordButton = makeGoldButton("Start Manual Recording").apply {
            setOnClickListener { toggleRecording() }
        }

        val testNotifButton = makeSecondaryButton("Test Incoming Call Notification").apply {
            setOnClickListener {
                if (hasPermission(Manifest.permission.POST_NOTIFICATIONS) || Build.VERSION.SDK_INT < 33) {
                    NotificationHelper.showPrompt(
                        this@MainActivity,
                        "Incoming Call",
                        "Record this call? Tap Start Recording to begin."
                    )
                } else {
                    requestAllPermissions()
                }
            }
        }

        card.addView(statusLabel)
        card.addView(autoPromptSwitch)
        card.addView(recordButton, marginTop(8))
        card.addView(testNotifButton, marginTop(10))
        card.addView(permissionButton, marginTop(10))

        val listHeader = TextView(this).apply {
            text = "Saved Recordings"
            setTextColor(Color.parseColor("#F3EFE7"))
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 22f)
            typeface = Typeface.SERIF
            setPadding(0, dp(26), 0, dp(10))
        }

        listContainer = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
        }

        container.addView(title)
        container.addView(subtitle)
        container.addView(card)
        container.addView(listHeader)
        container.addView(listContainer)
        root.addView(container)
        setContentView(root)
    }

    override fun onStart() {
        super.onStart()
        val filter = IntentFilter(RecordingService.ACTION_STATE_CHANGED)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            registerReceiver(stateReceiver, filter, Context.RECEIVER_NOT_EXPORTED)
        } else {
            @Suppress("DEPRECATION")
            registerReceiver(stateReceiver, filter)
        }
        updateStatusUi()
        refreshRecordings()
    }

    override fun onStop() {
        super.onStop()
        try {
            unregisterReceiver(stateReceiver)
        } catch (_: Exception) {
        }
    }

    override fun onDestroy() {
        mediaPlayer?.release()
        super.onDestroy()
    }

    private fun toggleRecording() {
        if (!hasPermission(Manifest.permission.RECORD_AUDIO)) {
            requestAllPermissions()
            return
        }
        val intent = Intent(this, RecordingService::class.java).apply {
            action = if (RecordingService.isRecording) RecordingService.ACTION_STOP else RecordingService.ACTION_START
        }
        if (RecordingService.isRecording) {
            startService(intent)
        } else if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            startForegroundService(intent)
        } else {
            startService(intent)
        }
    }

    private fun requestAllPermissions() {
        val list = mutableListOf(
            Manifest.permission.READ_PHONE_STATE,
            Manifest.permission.RECORD_AUDIO
        )
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            list.add(Manifest.permission.POST_NOTIFICATIONS)
        }
        permissionLauncher.launch(list.toTypedArray())
    }

    private fun hasPermission(perm: String): Boolean {
        return ContextCompat.checkSelfPermission(this, perm) == PackageManager.PERMISSION_GRANTED
    }

    private fun updateStatusUi() {
        val allGranted = hasPermission(Manifest.permission.READ_PHONE_STATE) &&
            hasPermission(Manifest.permission.RECORD_AUDIO) &&
            (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU ||
                hasPermission(Manifest.permission.POST_NOTIFICATIONS))

        permissionButton.visibility = if (allGranted) Button.GONE else Button.VISIBLE

        if (RecordingService.isRecording) {
            statusLabel.text = "Recording active — saves automatically when the call ends"
            recordButton.text = "Stop & Save Recording"
        } else if (allGranted) {
            statusLabel.text = "Ready — incoming calls will trigger a record prompt"
            recordButton.text = "Start Manual Recording"
        } else {
            statusLabel.text = "Grant phone, microphone & notification permissions to enable prompts"
            recordButton.text = "Start Manual Recording"
        }
    }

    private fun refreshRecordings() {
        listContainer.removeAllViews()
        val dir = File(
            getExternalFilesDir(Environment.DIRECTORY_MUSIC) ?: filesDir,
            "CadenzaRecordings"
        )
        val files = dir.listFiles { f -> f.extension.equals("m4a", ignoreCase = true) }
            ?.sortedByDescending { it.lastModified() }
            ?: emptyList()

        if (files.isEmpty()) {
            val empty = TextView(this).apply {
                text = "No call recordings saved yet."
                setTextColor(Color.parseColor("#8F897E"))
                setTextSize(TypedValue.COMPLEX_UNIT_SP, 13f)
                setPadding(0, dp(8), 0, dp(8))
            }
            listContainer.addView(empty)
            return
        }

        files.forEach { file ->
            val row = LinearLayout(this).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER_VERTICAL
                background = roundedBox("#141416", "#25221C")
                val pad = dp(14)
                setPadding(pad, pad, pad, pad)
            }

            val nameView = TextView(this).apply {
                text = file.nameWithoutExtension
                setTextColor(Color.parseColor("#F3EFE7"))
                setTextSize(TypedValue.COMPLEX_UNIT_SP, 13f)
                layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
            }

            val playBtn = makeCompactButton("Play").apply {
                setOnClickListener { playFile(file) }
            }
            val shareBtn = makeCompactButton("Share").apply {
                setOnClickListener { shareFile(file) }
            }

            row.addView(nameView)
            row.addView(playBtn, marginLeft(8))
            row.addView(shareBtn, marginLeft(6))
            listContainer.addView(row, marginTop(8))
        }
    }

    private fun playFile(file: File) {
        try {
            mediaPlayer?.release()
            mediaPlayer = MediaPlayer().apply {
                setDataSource(file.absolutePath)
                prepare()
                start()
            }
            Toast.makeText(this, "Playing ${file.nameWithoutExtension}", Toast.LENGTH_SHORT).show()
        } catch (_: Exception) {
            Toast.makeText(this, "Unable to play this file", Toast.LENGTH_SHORT).show()
        }
    }

    private fun shareFile(file: File) {
        val uri = FileProvider.getUriForFile(this, "${packageName}.fileprovider", file)
        val shareIntent = Intent(Intent.ACTION_SEND).apply {
            type = "audio/mp4"
            putExtra(Intent.EXTRA_STREAM, uri)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        startActivity(Intent.createChooser(shareIntent, "Share recording"))
    }

    private fun makeGoldButton(label: String): Button {
        return Button(this).apply {
            text = label
            isAllCaps = false
            setTextColor(Color.parseColor("#0B0B0C"))
            typeface = Typeface.DEFAULT_BOLD
            background = roundedBox("#D6B985", "#D6B985")
            minimumHeight = dp(48)
        }
    }

    private fun makeSecondaryButton(label: String): Button {
        return Button(this).apply {
            text = label
            isAllCaps = false
            setTextColor(Color.parseColor("#E4CCA0"))
            background = roundedBox("#1C1A16", "#4A402E")
            minimumHeight = dp(44)
        }
    }

    private fun makeCompactButton(label: String): Button {
        return Button(this).apply {
            text = label
            isAllCaps = false
            setTextColor(Color.parseColor("#E4CCA0"))
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 12f)
            background = roundedBox("#1E1C18", "#4A402E")
            setPadding(dp(12), dp(6), dp(12), dp(6))
            minHeight = dp(36)
            minimumHeight = dp(36)
        }
    }

    private fun roundedBox(fillHex: String, strokeHex: String): GradientDrawable {
        return GradientDrawable().apply {
            setColor(Color.parseColor(fillHex))
            setStroke(dp(1), Color.parseColor(strokeHex))
            cornerRadius = dp(14).toFloat()
        }
    }

    private fun dp(value: Int): Int {
        return TypedValue.applyDimension(
            TypedValue.COMPLEX_UNIT_DIP,
            value.toFloat(),
            resources.displayMetrics
        ).toInt()
    }

    private fun marginTop(dpValue: Int): LinearLayout.LayoutParams {
        return LinearLayout.LayoutParams(
            LinearLayout.LayoutParams.MATCH_PARENT,
            LinearLayout.LayoutParams.WRAP_CONTENT
        ).apply { topMargin = dp(dpValue) }
    }

    private fun marginLeft(dpValue: Int): LinearLayout.LayoutParams {
        return LinearLayout.LayoutParams(
            LinearLayout.LayoutParams.WRAP_CONTENT,
            LinearLayout.LayoutParams.WRAP_CONTENT
        ).apply { leftMargin = dp(dpValue) }
    }
}
