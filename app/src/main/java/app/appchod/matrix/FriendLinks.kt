package app.appchod.matrix

import java.net.URI
import java.net.URLDecoder

/**
 * Adding friends without a contact list or user directory (SPEC.md D5).
 *
 * - **Username**: type `tasha` (same server) or `@tasha:chat.example.org`.
 * - **Invite link**: `https://matrix.to/#/@tasha:chat.example.org`, the standard Matrix link,
 *   shared through the Android share sheet or shown as a QR code. Anyone with the link can send
 *   a friend request; nobody is added until the other person accepts.
 *   `appchod://add/@tasha:chat.example.org` opens the app directly.
 *
 * Links can't expire or be revoked, because no server component tracks them. Requests from
 * strangers are rate-limited by the server, and blocking stops them.
 */
object FriendLinks {
    private val LOCALPART = Regex("^[a-z0-9._=/+-]{1,64}$")
    private val SERVER = Regex("^[a-z0-9.-]{1,253}(:[0-9]{1,5})?$|^\\[[0-9a-f:.]+](:[0-9]{1,5})?$")

    fun shareLink(userId: String): String = "https://matrix.to/#/$userId"
    fun appLink(userId: String): String = "appchod://add/$userId"

    fun shareText(userId: String): String =
        "Talk to me on Appchod. No texting allowed, only stickers, quotes and insults. Add me: ${shareLink(userId)}"

    /** Turns whatever the person typed, pasted or scanned into a Matrix user ID, or null. */
    fun parse(input: String, myServer: String): String? {
        val s = input.trim()
        if (s.isEmpty()) return null
        val candidate = when {
            s.startsWith("appchod://add/", ignoreCase = true) -> s.substring("appchod://add/".length)
            s.startsWith("https://matrix.to/", ignoreCase = true) -> fromMatrixTo(s) ?: return null
            s.startsWith("matrix:u/", ignoreCase = true) -> "@" + s.substring("matrix:u/".length).substringBefore('?')
            s.startsWith("@") -> s
            ':' !in s -> "@${s.lowercase()}:$myServer"
            else -> return null
        }
        return normalise(candidate)
    }

    fun isValidUserId(userId: String): Boolean = normalise(userId) == userId

    private fun fromMatrixTo(link: String): String? {
        val fragment = runCatching { URI(link).rawFragment }.getOrNull() ?: return null
        val id = URLDecoder.decode(fragment.removePrefix("/").substringBefore('?').substringBefore('/'), "UTF-8")
        return id.takeIf { it.startsWith("@") }
    }

    private fun normalise(candidate: String): String? {
        val id = candidate.trim()
        if (!id.startsWith("@") || id.length > 255) return null
        val local = id.substring(1).substringBefore(':')
        val server = id.substringAfter(':', "")
        if (!LOCALPART.matches(local) || server.isEmpty()) return null
        if (!SERVER.matches(server.lowercase())) return null
        return "@$local:${server.lowercase()}"
    }
}
