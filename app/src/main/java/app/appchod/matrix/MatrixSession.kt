package app.appchod.matrix

import android.content.Context
import app.appchod.account.Homeserver
import app.appchod.account.MatrixAccountApi
import app.appchod.session.SessionVault
import app.appchod.session.StoredSession
import org.matrix.rustcomponents.sdk.Client
import org.matrix.rustcomponents.sdk.ClientBuilder
import org.matrix.rustcomponents.sdk.Session
import org.matrix.rustcomponents.sdk.SlidingSyncVersion
import org.matrix.rustcomponents.sdk.SlidingSyncVersionBuilder
import org.matrix.rustcomponents.sdk.SqliteStoreBuilder
import java.io.File

/**
 * Signs in, restores and signs out a Matrix session with the Matrix Rust SDK, which does the
 * end-to-end encryption (Olm/Megolm through vodozemac).
 *
 * The SDK's stores hold encryption keys and decrypted messages. They live in app-private
 * storage, are encrypted with a random passphrase kept in [SessionVault], and are deleted on
 * sign-out and account deletion.
 */
class MatrixSession(private val context: Context, private val vault: SessionVault = SessionVault(context)) {

    /** Restores the saved session, or returns null if there is none (or it can't be read). */
    suspend fun restore(): Client? {
        val saved = vault.load() ?: return null
        return runCatching {
            val client = builder(saved.storePassphrase).homeserverUrl(saved.homeserverUrl).build()
            client.restoreSession(
                Session(
                    accessToken = saved.accessToken,
                    refreshToken = saved.refreshToken,
                    userId = saved.userId,
                    deviceId = saved.deviceId,
                    homeserverUrl = saved.homeserverUrl,
                    oauthData = null,
                    slidingSyncVersion = runCatching { SlidingSyncVersion.valueOf(saved.slidingSyncVersion) }.getOrDefault(SlidingSyncVersion.STABLE),
                ),
            )
            client
        }.getOrNull()
    }

    /** Password sign-in. The SDK creates this phone's device and its encryption keys. */
    suspend fun signIn(homeserver: Homeserver, username: String, password: String): Client {
        wipeStores()
        val passphrase = SessionVault.newStorePassphrase()
        val client = builder(passphrase).homeserverUrl(homeserver.baseUrl).build()
        client.login(username, password, MatrixAccountApi.DEVICE_NAME, null)
        val s = client.session()
        vault.save(
            StoredSession(
                homeserverUrl = s.homeserverUrl,
                userId = s.userId,
                deviceId = s.deviceId,
                accessToken = s.accessToken,
                refreshToken = s.refreshToken,
                slidingSyncVersion = s.slidingSyncVersion.name,
                storePassphrase = passphrase,
            ),
        )
        return client
    }

    /** Signs out on the server (best effort) and deletes everything on this phone. */
    suspend fun signOut(client: Client?) {
        runCatching { client?.logout() }
        forget()
    }

    /** Deletes the account on the server, with erasure, then everything on this phone. */
    suspend fun deleteAccount(client: Client, password: String) {
        val s = client.session()
        MatrixAccountApi(Homeserver.parse(s.homeserverUrl)).deactivate(s.accessToken, s.userId, password, erase = true)
        forget()
    }

    fun forget() {
        vault.clear()
        wipeStores()
    }

    private fun builder(passphrase: String): ClientBuilder {
        val data = File(context.noBackupFilesDir, "matrix").apply { mkdirs() }
        val cache = File(context.cacheDir, "matrix").apply { mkdirs() }
        return ClientBuilder()
            .sqliteStore(SqliteStoreBuilder(data.absolutePath, cache.absolutePath).passphrase(passphrase))
            .slidingSyncVersionBuilder(SlidingSyncVersionBuilder.DISCOVER)
            // Server-side key backup needs a recovery key flow; it arrives with multi-device support.
            .autoEnableBackups(false)
            .autoEnableCrossSigning(true)
    }

    private fun wipeStores() {
        File(context.noBackupFilesDir, "matrix").deleteRecursively()
        File(context.cacheDir, "matrix").deleteRecursively()
    }
}
