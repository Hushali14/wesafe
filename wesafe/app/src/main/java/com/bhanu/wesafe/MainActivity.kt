package com.bhanu.wesafe

import android.Manifest
import android.app.Activity
import android.bluetooth.BluetoothManager
import android.content.Intent
import android.content.pm.PackageManager
import android.location.LocationManager
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import android.widget.Button
import android.widget.EditText
import android.widget.TextView
import android.widget.Toast
import java.io.File

class MainActivity : Activity() {

    private lateinit var txtConnection: TextView
    private lateinit var txtEvent: TextView
    private lateinit var txtPhotos: TextView
    private lateinit var txtWarnings: TextView
    private lateinit var txtFolder: TextView
    private lateinit var btnToggle: Button
    private lateinit var contactFields: List<EditText>
    private lateinit var editScriptUrl: EditText

    private val permissionRequest = 100

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_main)

        txtConnection = findViewById(R.id.txtConnection)
        txtEvent = findViewById(R.id.txtEvent)
        txtPhotos = findViewById(R.id.txtPhotos)
        txtWarnings = findViewById(R.id.txtWarnings)
        txtFolder = findViewById(R.id.txtFolder)
        btnToggle = findViewById(R.id.btnToggle)
        editScriptUrl = findViewById(R.id.editScriptUrl)
        contactFields = listOf(
            findViewById(R.id.editContact1),
            findViewById(R.id.editContact2),
            findViewById(R.id.editContact3)
        )

        val saved = Prefs.contacts(this)
        contactFields.forEachIndexed { i, field -> field.setText(saved.getOrNull(i) ?: "") }
        editScriptUrl.setText(Prefs.scriptUrl(this))

        val photoDir = File(getExternalFilesDir(null) ?: filesDir, "emergency_images")
        txtFolder.text = "Photos are saved on this phone in:\n${photoDir.absolutePath}"

        findViewById<Button>(R.id.btnSave).setOnClickListener {
            if (saveSettings()) Toast.makeText(this, "Saved", Toast.LENGTH_SHORT).show()
        }
        btnToggle.setOnClickListener {
            if (BleService.isRunning) {
                BleService.stop(this)
                AppState.showConnection("Protection is off")
            } else if (saveSettings()) {
                requestPermissionsThenStart()
            }
        }
        findViewById<Button>(R.id.btnTestSms).setOnClickListener { sendTestSms() }
        findViewById<Button>(R.id.btnBattery).setOnClickListener {
            startActivity(Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS))
        }
    }

    override fun onResume() {
        super.onResume()
        AppState.listener = { render() }
        render()
    }

    override fun onPause() {
        AppState.listener = null
        super.onPause()
    }

    private fun render() {
        txtConnection.text = AppState.connection
        txtEvent.text = "Last event: ${AppState.lastEvent}"
        txtPhotos.text = "Photos received: ${AppState.photosReceived}   uploaded to Drive: ${AppState.photosUploaded}"
        btnToggle.text = if (BleService.isRunning) "Stop protection" else "Start protection"

        val warnings = mutableListOf<String>()
        val bt = getSystemService(BluetoothManager::class.java)?.adapter
        if (bt != null && !bt.isEnabled) warnings.add("Bluetooth is off.")
        val lm = getSystemService(LocationManager::class.java)
        if (Build.VERSION.SDK_INT >= 28 && !lm.isLocationEnabled) {
            warnings.add("Location is off - turn it on (needed for GPS link and the hotspot).")
        }
        if (Prefs.contacts(this).isEmpty()) warnings.add("No emergency contact saved.")
        txtWarnings.text = warnings.joinToString("\n")
    }

    /** Validates and stores contacts + script URL. Returns false if something is wrong. */
    private fun saveSettings(): Boolean {
        val numbers = contactFields
            .map { it.text.toString().replace(Regex("[\\s()-]"), "") }
            .filter { it.isNotEmpty() }
        for (n in numbers) {
            if (!Regex("^\\+?[0-9]{5,15}$").matches(n)) {
                Toast.makeText(this, "Invalid phone number: $n", Toast.LENGTH_LONG).show()
                return false
            }
        }
        val url = editScriptUrl.text.toString().trim()
        if (url.isNotEmpty() && !url.startsWith("https://")) {
            Toast.makeText(this, "Drive URL must start with https://", Toast.LENGTH_LONG).show()
            return false
        }
        Prefs.setContacts(this, numbers)
        Prefs.setScriptUrl(this, url)
        render()
        return true
    }

    private fun neededPermissions(): List<String> {
        val p = mutableListOf(
            Manifest.permission.SEND_SMS,
            Manifest.permission.ACCESS_FINE_LOCATION,
            Manifest.permission.ACCESS_COARSE_LOCATION
        )
        if (Build.VERSION.SDK_INT >= 31) {
            p.add(Manifest.permission.BLUETOOTH_SCAN)
            p.add(Manifest.permission.BLUETOOTH_CONNECT)
        }
        if (Build.VERSION.SDK_INT >= 33) {
            p.add(Manifest.permission.NEARBY_WIFI_DEVICES)
            p.add(Manifest.permission.POST_NOTIFICATIONS)
        }
        return p
    }

    private fun missing(): List<String> =
        neededPermissions().filter { checkSelfPermission(it) != PackageManager.PERMISSION_GRANTED }

    private fun requestPermissionsThenStart() {
        val m = missing()
        if (m.isEmpty()) startProtection() else requestPermissions(m.toTypedArray(), permissionRequest)
    }

    override fun onRequestPermissionsResult(requestCode: Int, permissions: Array<out String>, grantResults: IntArray) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults)
        if (requestCode != permissionRequest) return
        val m = missing()
        // notifications are nice to have; everything else is needed for the alert to work
        val critical = m.filter { it != Manifest.permission.POST_NOTIFICATIONS }
        if (critical.isEmpty()) {
            startProtection()
        } else {
            val names = critical.joinToString { it.substringAfterLast('.') }
            Toast.makeText(this, "Permission needed: $names", Toast.LENGTH_LONG).show()
            AppState.showConnection("Permissions missing - protection is off")
        }
    }

    private fun startProtection() {
        BleService.start(this)
        AppState.showConnection("Starting...")
        render()
    }

    private fun sendTestSms() {
        if (!saveSettings()) return
        val contacts = Prefs.contacts(this)
        if (contacts.isEmpty()) {
            Toast.makeText(this, "Save at least one phone number first", Toast.LENGTH_LONG).show()
            return
        }
        if (checkSelfPermission(Manifest.permission.SEND_SMS) != PackageManager.PERMISSION_GRANTED) {
            requestPermissions(arrayOf(Manifest.permission.SEND_SMS), permissionRequest + 1)
            Toast.makeText(this, "Allow SMS, then tap the button again", Toast.LENGTH_LONG).show()
            return
        }
        val n = SmsSender.send(this, contacts, "WeSafe test message. If you got this, my emergency alerts will reach you.")
        Toast.makeText(this, "Test SMS sent to $n contact(s)", Toast.LENGTH_LONG).show()
    }
}
