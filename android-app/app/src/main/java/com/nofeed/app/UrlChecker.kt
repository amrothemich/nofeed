package com.nofeed.app

/**
 * Utility class to check if a Reddit URL should be blocked or allowed.
 * Blocks: Feeds (homepage, subreddits, popular, all, search, user profiles)
 * Allows: Individual posts (containing /comments/), wiki pages, settings, messages
 */
object UrlChecker {

    fun isPostUrl(url: String): Boolean {
        if (!isRedditUrl(url)) {
            return false
        }
        val path = extractPath(url)
        return path.contains("/comments/")
    }

    fun isBlockedUrl(url: String): Boolean {
        if (!isRedditUrl(url)) {
            return false
        }

        val path = extractPath(url)

        // Allow: Individual posts (contain /comments/)
        if (path.contains("/comments/")) {
            return false
        }

        // Allow: Media subdomains
        if (url.contains("://i.reddit") ||
            url.contains("://v.reddit") ||
            url.contains("://preview.reddit")) {
            return false
        }

        // Allow: API calls
        if (path.startsWith("/api/") || path.startsWith("/svc/")) {
            return false
        }

        // Allow: Login/account pages
        if (path.startsWith("/login") ||
            path.startsWith("/register") ||
            path.startsWith("/account")) {
            return false
        }

        // Allow: Settings
        if (path.startsWith("/settings") || path.startsWith("/prefs")) {
            return false
        }

        // Allow: Messages
        if (path.startsWith("/message/")) {
            return false
        }

        // Allow: Wiki pages
        if (path.contains("/wiki/")) {
            return false
        }

        // Allow: About pages
        if (path.contains("/about")) {
            return false
        }

        // Block: Homepage
        if (path == "/" || path.isEmpty()) {
            return true
        }

        // Block: Popular and All feeds
        if (path == "/r/popular" || path.startsWith("/r/popular/") ||
            path == "/r/all" || path.startsWith("/r/all/")) {
            return true
        }

        // Block: Search
        if (path.startsWith("/search")) {
            return true
        }

        // Block: User profile feeds
        val userProfileRegex = Regex("^/(user|u)/[^/]+/?$")
        val userProfileSubpageRegex = Regex("^/(user|u)/[^/]+/(posts|comments|submitted|gilded|overview)/?")
        if (userProfileRegex.matches(path) || userProfileSubpageRegex.matches(path)) {
            return true
        }

        // Block: Subreddit feeds (not posts)
        val subredditFeedRegex = Regex("^/r/[^/]+/?$")
        val subredditSortRegex = Regex("^/r/[^/]+/(hot|new|top|rising|controversial|best)/?")
        if (subredditFeedRegex.matches(path) || subredditSortRegex.matches(path)) {
            return true
        }

        // Block: Multireddits
        val multiredditRegex = Regex("^/r/[^/]+\\+[^/]+")
        if (multiredditRegex.matches(path)) {
            return true
        }

        // Default: allow
        return false
    }

    private fun isRedditUrl(url: String): Boolean {
        return url.contains("reddit.com")
    }

    private fun extractPath(url: String): String {
        return try {
            val withoutProtocol = url.substringAfter("://")
            val pathStart = withoutProtocol.indexOf("/")
            if (pathStart >= 0) {
                val pathWithQuery = withoutProtocol.substring(pathStart)
                pathWithQuery.substringBefore("?").substringBefore("#")
            } else {
                "/"
            }
        } catch (e: Exception) {
            "/"
        }
    }
}
