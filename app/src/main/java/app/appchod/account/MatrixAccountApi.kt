package app.appchod.account

import app.appchod.safety.SafetyFilter
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.longOrNull
import kotlinx.serialization.json.put
import kotlinx.serialization.json.putJsonObject
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URI
import java.net.URL
import java.net.URLEncoder

/**
 * The few Matrix client-server calls Appchod makes directly over HTTPS rather than through
 * the Matrix Rust SDK: sign-up with an invite token, account deletion with erase, and reports.
 * Kept in plain Kotlin so they can be tested on the JVM against a real Synapse
 * (`AccountApiIntegrationTest`).
 */
class MatrixAccountApi(val homeserver: Homeserver, private val timeoutMs: Int = 20_000) {

    /** GET /register/available. Throws [MatrixException] (M_USER_IN_USE, M_INVALID_USERNAME). */
    suspend fun isUsernameAvailable(username: String): Boolean {
        val reply = call("GET", "/_matrix/client/v3/register/available?username=${enc(username)}")
        return reply.body["available"]?.jsonPrimitive?.booleanOrNull == true
    }

    /** GET /register/m.login.registration_token/validity. */
    suspend fun isInviteTokenValid(token: String): Boolean {
        val reply = call("GET", "/_matrix/client/v1/register/m.login.registration_token/validity?token=${enc(token)}")
        return reply.body["valid"]?.jsonPrimitive?.booleanOrNull == true
    }

    /**
     * Creates an account. Walks the user-interactive auth flow the Appchod server offers:
     * `m.login.registration_token`, then `m.login.dummy`. With [login] false the server creates
     * no device; the app then signs in through the Matrix SDK, which sets up encryption keys.
     */
    suspend fun register(username: String, password: String, inviteToken: String, login: Boolean = false): Registration {
        Usernames.requireValid(username)
        require(password.length >= MIN_PASSWORD_LENGTH) { "Password must be at least $MIN_PASSWORD_LENGTH characters" }
        val base = buildJsonObject {
            put("username", username)
            put("password", password)
            put("inhibit_login", !login)
            put("initial_device_display_name", DEVICE_NAME)
        }
        val reply = interactiveAuth("POST", "/_matrix/client/v3/register", base, null) { stage, session ->
            when (stage) {
                "m.login.registration_token" -> buildJsonObject {
                    put("type", stage); put("token", inviteToken); put("session", session)
                }
                "m.login.dummy" -> buildJsonObject { put("type", stage); put("session", session) }
                else -> throw MatrixException(401, "M_UNSUPPORTED_FLOW", "Server asked for $stage, which Appchod doesn't support")
            }
        }
        return Registration(
            userId = reply.string("user_id") ?: throw IOException("No user_id in reply"),
            accessToken = reply.string("access_token"),
            deviceId = reply.string("device_id"),
        )
    }

    /** Password login. The app normally signs in through the SDK; this is for tests and tools. */
    suspend fun login(username: String, password: String): Registration {
        val reply = call(
            "POST", "/_matrix/client/v3/login", null,
            buildJsonObject {
                put("type", "m.login.password")
                putJsonObject("identifier") { put("type", "m.id.user"); put("user", username) }
                put("password", password)
                put("initial_device_display_name", DEVICE_NAME)
            },
        ).body
        return Registration(reply.string("user_id")!!, reply.string("access_token"), reply.string("device_id"))
    }

    /**
     * Deletes the account for good. With [erase] the server also hides everything the user sent
     * from anyone who joins later (Matrix "erasure"; GDPR Art. 17, DPDP s.12). Asks for the
     * password again so that a stolen unlocked phone can't do it silently.
     */
    suspend fun deactivate(accessToken: String, userId: String, password: String, erase: Boolean = true) {
        val base = buildJsonObject { put("erase", erase) }
        interactiveAuth("POST", "/_matrix/client/v3/account/deactivate", base, accessToken) { stage, session ->
            if (stage != "m.login.password") throw MatrixException(401, "M_UNSUPPORTED_FLOW", "Server asked for $stage")
            buildJsonObject {
                put("type", stage)
                putJsonObject("identifier") { put("type", "m.id.user"); put("user", userId) }
                put("password", password)
                put("session", session)
            }
        }
    }

    /** POST /users/{userId}/report: report a person to the server's moderators. */
    suspend fun reportUser(accessToken: String, userId: String, reason: String) {
        call("POST", "/_matrix/client/v3/users/${encPath(userId)}/report", accessToken, buildJsonObject { put("reason", reason.take(MAX_REASON)) })
    }

    /** POST /rooms/{roomId}/report/{eventId}: report one message. */
    suspend fun reportEvent(accessToken: String, roomId: String, eventId: String, reason: String) {
        call(
            "POST", "/_matrix/client/v3/rooms/${encPath(roomId)}/report/${encPath(eventId)}", accessToken,
            buildJsonObject { put("reason", reason.take(MAX_REASON)) },
        )
    }

    private suspend fun interactiveAuth(
        method: String,
        path: String,
        base: JsonObject,
        accessToken: String?,
        stageAuth: (stage: String, session: String) -> JsonObject,
    ): JsonObject {
        var auth: JsonObject? = null
        repeat(MAX_UIA_STEPS) {
            val body = if (auth == null) base else JsonObject(base + ("auth" to auth))
            val reply = call(method, path, accessToken, body, acceptUia = true)
            if (reply.status in 200..299) return reply.body
            val uia = reply.body
            // An errcode alongside the flows means the stage we just sent was rejected (wrong token or password).
            if (uia.string("errcode") != null) throw MatrixException.from(reply.status, uia)
            val session = uia.string("session") ?: throw MatrixException.from(reply.status, uia)
            val completed = uia["completed"]?.jsonArray?.mapNotNull { it.jsonPrimitive.contentOrNull }.orEmpty()
            val flows = uia["flows"]?.jsonArray?.map { flow -> flow.jsonObject["stages"]!!.jsonArray.map { it.jsonPrimitive.content } }.orEmpty()
            val flow = flows.firstOrNull { it.containsAll(completed) } ?: throw MatrixException.from(reply.status, uia)
            val next = flow.firstOrNull { it !in completed } ?: throw MatrixException.from(reply.status, uia)
            auth = stageAuth(next, session)
        }
        throw IOException("Too many authentication steps")
    }

    private data class Reply(val status: Int, val body: JsonObject)

    private suspend fun call(method: String, path: String, accessToken: String? = null, body: JsonObject? = null, acceptUia: Boolean = false): Reply =
        withContext(Dispatchers.IO) {
            val conn = (URL(homeserver.baseUrl + path).openConnection() as HttpURLConnection).apply {
                requestMethod = method
                connectTimeout = timeoutMs
                readTimeout = timeoutMs
                instanceFollowRedirects = false // Never forward credentials to another host.
                useCaches = false
                setRequestProperty("Accept", "application/json")
                accessToken?.let { setRequestProperty("Authorization", "Bearer $it") }
                if (body != null) {
                    doOutput = true
                    setRequestProperty("Content-Type", "application/json")
                }
            }
            try {
                body?.let { b -> conn.outputStream.use { it.write(b.toString().toByteArray()) } }
                val status = conn.responseCode
                val stream = if (status >= 400) conn.errorStream else conn.inputStream
                val text = stream?.use { readCapped(it) }.orEmpty()
                val json = runCatching { JSON.parseToJsonElement(text).jsonObject }.getOrElse { JsonObject(emptyMap()) }
                when {
                    status in 200..299 -> Reply(status, json)
                    status == 401 && acceptUia && "flows" in json -> Reply(status, json)
                    else -> throw MatrixException.from(status, json)
                }
            } finally {
                conn.disconnect()
            }
        }

    companion object {
        const val DEVICE_NAME = "Appchod (Android)"
        const val MIN_PASSWORD_LENGTH = 10
        private const val MAX_REASON = 2_000
        private const val MAX_UIA_STEPS = 5
        private const val MAX_RESPONSE_BYTES = 256 * 1024
        private val JSON = Json { ignoreUnknownKeys = true }

        /** Reads at most [MAX_RESPONSE_BYTES], so a hostile server can't exhaust memory. */
        private fun readCapped(input: java.io.InputStream): String {
            val out = java.io.ByteArrayOutputStream()
            val buf = ByteArray(8 * 1024)
            while (out.size() < MAX_RESPONSE_BYTES) {
                val n = input.read(buf, 0, minOf(buf.size, MAX_RESPONSE_BYTES - out.size()))
                if (n < 0) break
                out.write(buf, 0, n)
            }
            return out.toString("UTF-8")
        }

        private fun enc(s: String) = URLEncoder.encode(s, "UTF-8")
        private fun encPath(s: String) = enc(s).replace("+", "%20")
        private fun JsonObject.string(key: String) = (this[key] as? JsonPrimitive)?.contentOrNull
    }
}

data class Registration(val userId: String, val accessToken: String?, val deviceId: String?) {
    override fun toString() = "Registration(userId=$userId, accessToken=${if (accessToken == null) "null" else "<redacted>"}, deviceId=$deviceId)"
}

class MatrixException(val httpStatus: Int, val errcode: String, message: String, val retryAfterMs: Long? = null) :
    IOException("$errcode: $message") {
    companion object {
        fun from(status: Int, body: JsonObject): MatrixException = MatrixException(
            status,
            (body["errcode"] as? JsonPrimitive)?.contentOrNull ?: "HTTP_$status",
            (body["error"] as? JsonPrimitive)?.contentOrNull ?: "Request failed",
            (body["retry_after_ms"] as? JsonPrimitive)?.longOrNull,
        )
    }
}

/**
 * A homeserver base URL. HTTPS only, except plain HTTP to this machine for development and tests
 * (Android's network security config blocks cleartext in the app anyway).
 */
class Homeserver private constructor(val baseUrl: String) {
    val host: String get() = URI(baseUrl).host

    override fun toString() = baseUrl
    override fun equals(other: Any?) = other is Homeserver && other.baseUrl == baseUrl
    override fun hashCode() = baseUrl.hashCode()

    companion object {
        private val LOOPBACK = setOf("localhost", "127.0.0.1", "[::1]", "::1", "10.0.2.2")

        fun parse(input: String): Homeserver {
            val trimmed = input.trim().trimEnd('/')
            val withScheme = if ("://" in trimmed) trimmed else "https://$trimmed"
            val uri = runCatching { URI(withScheme) }.getOrNull() ?: throw IllegalArgumentException("Not a server address")
            val host = uri.host ?: throw IllegalArgumentException("Not a server address")
            require(uri.userInfo == null) { "Server address can't contain a user name" }
            require(uri.query == null && uri.fragment == null) { "Server address can't contain ? or #" }
            when (uri.scheme) {
                "https" -> Unit
                "http" -> require(host in LOOPBACK) { "Only https:// servers are allowed" }
                else -> throw IllegalArgumentException("Only https:// servers are allowed")
            }
            val port = if (uri.port == -1) "" else ":${uri.port}"
            val path = uri.rawPath.orEmpty().trimEnd('/')
            return Homeserver("${uri.scheme}://${host.lowercase()}$port$path")
        }
    }
}

/** Appchod usernames: a strict subset of Matrix localparts, checked by the same safety filter as messages. */
object Usernames {
    private val PATTERN = Regex("^[a-z0-9][a-z0-9._-]{2,31}$")
    private val RESERVED = setOf("admin", "administrator", "appchod", "moderator", "mod", "support", "root", "system", "security", "abuse")
    private val filter = SafetyFilter()

    fun problem(username: String): String? = when {
        !PATTERN.matches(username) -> "3–32 characters: a–z, 0–9, dot, dash or underscore, starting with a letter or digit"
        username.substringBefore('.').substringBefore('-').substringBefore('_') in RESERVED || username in RESERVED -> "That name is reserved"
        !filter.check(username.replace(Regex("[._-]"), " "), spicyAllowed = false).isAllowed -> "Pick a name without swears or slurs"
        else -> null
    }

    fun requireValid(username: String) {
        problem(username)?.let { throw IllegalArgumentException(it) }
    }
}

