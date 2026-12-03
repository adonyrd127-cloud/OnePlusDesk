package com.oneplusdesk.app.data

import java.net.URI

data class DesktopWebApp(
    val id: String,
    val name: String,
    val url: String,
    val useDesktopUserAgent: Boolean = true,
    val isCustom: Boolean = false,
    val sourcePackageNames: List<String> = emptyList()
)

object DesktopWebAppCatalog {

    val YOUTUBE = DesktopWebApp(
        id = "webapp_youtube",
        name = "YouTube",
        url = "https://www.youtube.com",
        useDesktopUserAgent = true,
        sourcePackageNames = listOf("com.google.android.youtube")
    )

    val WHATSAPP = DesktopWebApp(
        id = "webapp_whatsapp",
        name = "WhatsApp Web",
        url = "https://web.whatsapp.com",
        useDesktopUserAgent = true,
        sourcePackageNames = listOf("com.whatsapp", "com.whatsapp.w4b")
    )

    val GMAIL = DesktopWebApp(
        id = "webapp_gmail",
        name = "Gmail",
        url = "https://mail.google.com",
        useDesktopUserAgent = true,
        sourcePackageNames = listOf("com.google.android.gm")
    )

    val DRIVE = DesktopWebApp(
        id = "webapp_drive",
        name = "Google Drive",
        url = "https://drive.google.com",
        useDesktopUserAgent = true,
        sourcePackageNames = listOf(
            "com.google.android.apps.docs",
            "com.google.android.apps.docs.editors.docs"
        )
    )

    val YOUTUBE_MUSIC = DesktopWebApp(
        id = "webapp_ytmusic",
        name = "YouTube Music",
        url = "https://music.youtube.com",
        useDesktopUserAgent = true,
        sourcePackageNames = listOf("com.google.android.apps.youtube.music")
    )

    val CHATGPT = DesktopWebApp(
        id = "webapp_chatgpt",
        name = "ChatGPT",
        url = "https://chatgpt.com",
        useDesktopUserAgent = true,
        sourcePackageNames = listOf("com.openai.chatgpt")
    )

    val TELEGRAM = DesktopWebApp(
        id = "webapp_telegram",
        name = "Telegram Web",
        url = "https://web.telegram.org",
        useDesktopUserAgent = true,
        sourcePackageNames = listOf("org.telegram.messenger", "org.telegram.messenger.web")
    )

    val SPOTIFY = DesktopWebApp(
        id = "webapp_spotify",
        name = "Spotify Web",
        url = "https://open.spotify.com",
        useDesktopUserAgent = true,
        sourcePackageNames = listOf("com.spotify.music")
    )

    val OUTLOOK = DesktopWebApp(
        id = "webapp_outlook",
        name = "Outlook",
        url = "https://outlook.live.com",
        useDesktopUserAgent = true,
        sourcePackageNames = listOf("com.microsoft.office.outlook")
    )

    val X_APP = DesktopWebApp(
        id = "webapp_x",
        name = "X",
        url = "https://x.com",
        useDesktopUserAgent = true,
        sourcePackageNames = listOf("com.twitter.android")
    )

    val REDDIT = DesktopWebApp(
        id = "webapp_reddit",
        name = "Reddit",
        url = "https://www.reddit.com",
        useDesktopUserAgent = true,
        sourcePackageNames = listOf("com.reddit.frontpage")
    )

    val DEFAULT_WEB_APPS: List<DesktopWebApp> = listOf(
        YOUTUBE,
        WHATSAPP,
        GMAIL,
        DRIVE,
        YOUTUBE_MUSIC,
        CHATGPT,
        TELEGRAM,
        SPOTIFY
    )

    fun resolveForPackage(packageName: String): DesktopWebApp? {
        val pkg = packageName.trim().lowercase()
        return when (pkg) {
            "com.google.android.youtube" -> YOUTUBE
            "com.whatsapp", "com.whatsapp.w4b" -> WHATSAPP
            "com.google.android.gm" -> GMAIL
            "com.google.android.apps.docs",
            "com.google.android.apps.docs.editors.docs",
            "com.google.android.apps.docs.editors.sheets",
            "com.google.android.apps.docs.editors.slides" -> DRIVE
            "com.google.android.apps.youtube.music" -> YOUTUBE_MUSIC
            "com.openai.chatgpt" -> CHATGPT
            "org.telegram.messenger", "org.telegram.messenger.web" -> TELEGRAM
            "com.spotify.music" -> SPOTIFY
            "com.microsoft.office.outlook" -> OUTLOOK
            "com.twitter.android" -> X_APP
            "com.reddit.frontpage" -> REDDIT
            else -> null
        }
    }

    fun sanitizeCustomWebApp(name: String, rawUrl: String): DesktopWebApp? {
        val cleanName = name.trim().replace("|", " ").replace("\n", " ").take(32)
        val trimmedUrl = rawUrl.trim()
        if (cleanName.isEmpty() || trimmedUrl.isEmpty()) return null
        val lower = trimmedUrl.lowercase()
        val safeUrl = when {
            lower.startsWith("https://") -> trimmedUrl
            lower.startsWith("http://") -> "https://" + trimmedUrl.substring(7)
            lower.contains("://") || lower.startsWith("javascript:") || lower.startsWith("file:") ||
                lower.startsWith("data:") || lower.startsWith("intent:") -> return null
            trimmedUrl.contains(' ') || !trimmedUrl.contains('.') -> return null
            else -> "https://$trimmedUrl"
        }
        val slug = cleanName.lowercase().replace(Regex("[^a-z0-9]+"), "_").trim('_').ifEmpty { "site" }
        val id = "custom_${slug}_${safeUrl.hashCode().toUInt()}"
        return DesktopWebApp(
            id = id,
            name = cleanName,
            url = safeUrl,
            useDesktopUserAgent = true,
            isCustom = true
        )
    }

    fun encodeCustomList(apps: List<DesktopWebApp>): String {
        return apps
            .filter { it.isCustom }
            .distinctBy { it.url.lowercase() }
            .joinToString("\n") { app ->
                "${app.id}|${app.name.replace("|", " ")}|${app.url}|${if (app.useDesktopUserAgent) "1" else "0"}"
            }
    }

    fun decodeCustomList(raw: String?): List<DesktopWebApp> {
        if (raw.isNullOrBlank()) return emptyList()
        return raw.lineSequence()
            .map { it.trim() }
            .filter { it.isNotEmpty() }
            .mapNotNull { line ->
                val parts = line.split("|")
                if (parts.size < 3) return@mapNotNull null
                val id = parts[0].trim()
                val name = parts[1].trim()
                val url = parts[2].trim()
                val desktopUa = parts.getOrNull(3)?.trim() != "0"
                if (id.isEmpty() || name.isEmpty() || !url.startsWith("https://")) return@mapNotNull null
                DesktopWebApp(
                    id = id,
                    name = name,
                    url = url,
                    useDesktopUserAgent = desktopUa,
                    isCustom = true
                )
            }
            .distinctBy { it.id }
            .toList()
    }

    /**
     * Extracts a strictly validated public hostname from an HTTPS URL and builds a
     * high-resolution favicon URL, rejecting private/localhost/IP targets and non-HTTPS schemes.
     */
    fun extractSafeFaviconHost(siteUrl: String): String? {
        val trimmed = siteUrl.trim()
        if (!trimmed.startsWith("https://", ignoreCase = true)) return null
        val host = try {
            URI(trimmed).host?.lowercase()?.trimEnd('.')
        } catch (_: Exception) {
            null
        } ?: return null

        if (host.isEmpty() || host.length > 253 || !host.contains('.')) return null
        if (host == "localhost" || host.endsWith(".local") || host.endsWith(".internal")) return null
        // Reject raw IPv4 / IPv6 literals
        if (host.all { it.isDigit() || it == '.' } || host.contains(':')) return null
        if (!SAFE_HOST_REGEX.matches(host)) return null
        return host
    }

    fun extractSafeFaviconEndpoint(siteUrl: String): String? {
        val host = extractSafeFaviconHost(siteUrl) ?: return null
        return "https://www.google.com/s2/favicons?domain=$host&sz=128"
    }

    private val SAFE_HOST_REGEX = Regex("^[a-z0-9](?:[a-z0-9-]{0,61}[a-z0-9])?(?:\\.[a-z0-9](?:[a-z0-9-]{0,61}[a-z0-9])?)+$")
}
