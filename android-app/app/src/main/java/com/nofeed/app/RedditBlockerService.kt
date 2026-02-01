package com.nofeed.app

import android.accessibilityservice.AccessibilityService
import android.content.Intent
import android.graphics.PixelFormat
import android.os.Build
import android.provider.Settings
import android.view.Gravity
import android.view.LayoutInflater
import android.view.View
import android.view.WindowManager
import android.view.accessibility.AccessibilityEvent
import android.view.accessibility.AccessibilityNodeInfo

/**
 * Accessibility Service that monitors browser URL bars for Reddit feeds.
 * When a blocked URL is detected, it shows a blocking overlay.
 * When viewing a post, it shows a bottom overlay to block the feed below.
 */
class RedditBlockerService : AccessibilityService() {

    companion object {
        var isRunning = false
            private set

        fun isAccessibilityServiceEnabled(context: android.content.Context): Boolean {
            val serviceName = "${context.packageName}/${RedditBlockerService::class.java.canonicalName}"
            val enabledServices = Settings.Secure.getString(
                context.contentResolver,
                Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES
            ) ?: ""
            return enabledServices.contains(serviceName)
        }
    }

    private var lastBlockedUrl: String? = null
    private var lastBlockTime: Long = 0

    private var windowManager: WindowManager? = null
    private var bottomOverlayView: View? = null
    private var currentPostUrl: String? = null

    override fun onServiceConnected() {
        super.onServiceConnected()
        isRunning = true
        windowManager = getSystemService(WINDOW_SERVICE) as WindowManager
    }

    override fun onDestroy() {
        super.onDestroy()
        isRunning = false
        hideBottomOverlay()
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent?) {
        if (event == null) return

        when (event.eventType) {
            AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED,
            AccessibilityEvent.TYPE_WINDOW_CONTENT_CHANGED -> {
                checkForBlockedUrl(event)
            }
        }
    }

    private fun checkForBlockedUrl(event: AccessibilityEvent) {
        val source = event.source ?: return

        // Look for URL bar in browser and check if page has loaded
        val (url, urlBarFocused) = findUrlInNode(source)
        val hasRedditContent = hasRedditPageContent(source)
        source.recycle()

        if (url == null) {
            return
        }

        // Check if this is a post page on new Reddit - redirect to old.reddit.com
        if (UrlChecker.isPostUrl(url) && !urlBarFocused && !url.contains("old.reddit.com")) {
            if (currentPostUrl != url) {
                currentPostUrl = url
                redirectToOldReddit(url)
            }
            return
        }

        // Reset tracking when not on a new Reddit post
        if (currentPostUrl != null && (url.contains("old.reddit.com") || !UrlChecker.isPostUrl(url))) {
            currentPostUrl = null
        }

        // Check if this is a blocked feed page
        val shouldBlock = UrlChecker.isBlockedUrl(url) && (!urlBarFocused || hasRedditContent)

        if (shouldBlock) {
            // Debounce to avoid multiple triggers - give user 5s to navigate away
            val now = System.currentTimeMillis()
            if (url != lastBlockedUrl || now - lastBlockTime > 5000) {
                lastBlockedUrl = url
                lastBlockTime = now
                showBlockingOverlay(url)
            }
        }
    }

    private fun findUrlInNode(node: AccessibilityNodeInfo): Pair<String?, Boolean> {
        // Look for nodes with common URL bar IDs
        val urlBarIds = listOf(
            "com.android.chrome:id/url_bar",
            "com.android.chrome:id/omnibox_text_field",
            "org.mozilla.firefox:id/url_bar_title",
            "org.mozilla.firefox:id/mozac_browser_toolbar_url_view",
            "com.opera.browser:id/url_field",
            "com.brave.browser:id/url_bar",
            "com.microsoft.emmx:id/url_bar"
        )

        for (urlBarId in urlBarIds) {
            val nodes = node.findAccessibilityNodeInfosByViewId(urlBarId)
            if (nodes.isNotEmpty()) {
                val urlNode = nodes[0]
                val urlText = urlNode.text?.toString()
                val isFocused = urlNode.isFocused
                nodes.forEach { it.recycle() }
                if (urlText != null && isLikelyUrl(urlText)) {
                    return Pair(normalizeUrl(urlText), isFocused)
                }
            }
        }

        return Pair(null, false)
    }

    private fun hasRedditPageContent(node: AccessibilityNodeInfo): Boolean {
        // Check window/content description for Reddit indicators
        val contentDesc = node.contentDescription?.toString()?.lowercase() ?: ""
        if (contentDesc.contains("reddit")) {
            return true
        }

        // Look for Reddit-specific content in the page
        // Check for text nodes that indicate Reddit UI has loaded
        val redditIndicators = listOf(
            "r/", "u/", "Posted by", "Comments", "Share", "Award",
            "Top posts", "Hot posts", "New posts", "Rising"
        )

        return findTextInNode(node, redditIndicators, maxDepth = 5)
    }

    private fun findTextInNode(node: AccessibilityNodeInfo, indicators: List<String>, maxDepth: Int): Boolean {
        if (maxDepth <= 0) return false

        val text = node.text?.toString() ?: ""
        for (indicator in indicators) {
            if (text.contains(indicator, ignoreCase = true)) {
                return true
            }
        }

        for (i in 0 until node.childCount) {
            val child = node.getChild(i) ?: continue
            val found = findTextInNode(child, indicators, maxDepth - 1)
            child.recycle()
            if (found) return true
        }

        return false
    }

    private fun isLikelyUrl(text: String): Boolean {
        val normalized = text.lowercase().trim()
        // Match URLs containing reddit.com
        return normalized.contains("reddit.com")
    }

    private fun normalizeUrl(text: String): String {
        var url = text.trim()
        if (!url.startsWith("http")) {
            url = "https://$url"
        }
        return url
    }

    private fun showBlockingOverlay(url: String) {
        // Launch full-screen blocked activity to cover the feed
        val intent = Intent(this, BlockedActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        startActivity(intent)
    }

    private fun redirectToOldReddit(url: String) {
        // Convert www.reddit.com or reddit.com to old.reddit.com
        val oldRedditUrl = url
            .replace("://www.reddit.com", "://old.reddit.com")
            .replace("://reddit.com", "://old.reddit.com")

        val intent = Intent(Intent.ACTION_VIEW, android.net.Uri.parse(oldRedditUrl)).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK
        }
        startActivity(intent)
    }

    private fun showBottomOverlay() {
        if (bottomOverlayView != null) {
            return // Already showing
        }

        // Check for overlay permission
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M && !Settings.canDrawOverlays(this)) {
            return
        }

        val overlayHeight = (resources.displayMetrics.heightPixels * 0.45).toInt() // Cover bottom 45% of screen

        val layoutParams = WindowManager.LayoutParams(
            WindowManager.LayoutParams.MATCH_PARENT,
            overlayHeight,
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY
            } else {
                @Suppress("DEPRECATION")
                WindowManager.LayoutParams.TYPE_SYSTEM_ALERT
            },
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                    WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE or
                    WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
            PixelFormat.TRANSLUCENT
        ).apply {
            gravity = Gravity.BOTTOM
        }

        bottomOverlayView = LayoutInflater.from(this).inflate(R.layout.overlay_bottom_blocker, null)

        try {
            windowManager?.addView(bottomOverlayView, layoutParams)
        } catch (e: Exception) {
            e.printStackTrace()
            bottomOverlayView = null
        }
    }

    private fun hideBottomOverlay() {
        bottomOverlayView?.let {
            try {
                windowManager?.removeView(it)
            } catch (e: Exception) {
                // View might already be removed
            }
            bottomOverlayView = null
        }
    }

    override fun onInterrupt() {
        // Required override
    }
}
