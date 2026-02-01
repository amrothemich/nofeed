package com.nofeed.app

import android.content.Intent
import android.graphics.drawable.GradientDrawable
import android.net.Uri
import android.os.Bundle
import android.provider.Settings
import android.view.View
import android.widget.Button
import android.widget.TextView
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.ContextCompat

class MainActivity : AppCompatActivity() {

    private lateinit var statusIndicator: View
    private lateinit var statusText: TextView
    private lateinit var enableButton: Button

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_main)

        statusIndicator = findViewById(R.id.statusIndicator)
        statusText = findViewById(R.id.statusText)
        enableButton = findViewById(R.id.enableButton)

        enableButton.setOnClickListener {
            if (!RedditBlockerService.isAccessibilityServiceEnabled(this)) {
                // Open accessibility settings
                val intent = Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS)
                startActivity(intent)
            } else if (!Settings.canDrawOverlays(this)) {
                // Request overlay permission
                val intent = Intent(
                    Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
                    Uri.parse("package:$packageName")
                )
                startActivity(intent)
            }
        }
    }

    override fun onResume() {
        super.onResume()
        updateStatus()
    }

    private fun updateStatus() {
        val accessibilityEnabled = RedditBlockerService.isAccessibilityServiceEnabled(this)
        val overlayEnabled = Settings.canDrawOverlays(this)
        val fullyEnabled = accessibilityEnabled && overlayEnabled

        // Update status indicator color
        val drawable = statusIndicator.background as? GradientDrawable
        if (fullyEnabled) {
            drawable?.setColor(ContextCompat.getColor(this, R.color.success))
            statusText.text = "Protected"
            statusText.setTextColor(ContextCompat.getColor(this, R.color.success))
            enableButton.text = "Protection Active"
            enableButton.isEnabled = false
            enableButton.alpha = 0.5f
        } else {
            drawable?.setColor(ContextCompat.getColor(this, R.color.error))
            statusText.text = "Not Protected"
            statusText.setTextColor(ContextCompat.getColor(this, R.color.error))
            enableButton.isEnabled = true
            enableButton.alpha = 1f

            when {
                !accessibilityEnabled -> {
                    enableButton.text = "Enable Accessibility Service"
                }
                !overlayEnabled -> {
                    enableButton.text = "Grant Overlay Permission"
                }
            }
        }
    }
}
