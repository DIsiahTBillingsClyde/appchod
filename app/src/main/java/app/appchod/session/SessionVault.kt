package app.appchod.session

import android.content.Context
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import java.io.File
import java.security.KeyStore
import java.security.SecureRandom
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

/** What we need to sign back in without the password. Kept only inside [SessionVault]. */
@Serializable
data class StoredSession(
    val homeserverUrl: String,
    val userId: String,
    val deviceId: String,
    val accessToken: String,
    val refreshToken: String? = null,
    val slidingSyncVersion: String,
    /** Random passphrase that encrypts the Matrix SDK's SQLite stores (keys and messages). */
    val storePassphrase: String,
) {
    override fun toString() = "StoredSession(userId=$userId, deviceId=$deviceId, <secrets redacted>)"
}

/**
 * Encrypts the session with an AES-256-GCM key that lives in the Android Keystore (in
 * hardware where the phone has it) and never leaves it. The file sits in `noBackupFilesDir`,
 * and backups are off anyway (data_extraction_rules.xml), so the session never reaches the cloud.
 */
class SessionVault(context: Context) {
    private val file = File(context.noBackupFilesDir, "session.v1")
    private val json = Json { ignoreUnknownKeys = true }

    fun load(): StoredSession? = runCatching {
        if (!file.exists()) return null
        val bytes = file.readBytes()
        val iv = bytes.copyOfRange(0, IV_BYTES)
        val cipher = Cipher.getInstance(TRANSFORM).apply { init(Cipher.DECRYPT_MODE, key(), GCMParameterSpec(128, iv)) }
        json.decodeFromString<StoredSession>(String(cipher.doFinal(bytes, IV_BYTES, bytes.size - IV_BYTES)))
    }.getOrNull()

    fun save(session: StoredSession) {
        val cipher = Cipher.getInstance(TRANSFORM).apply { init(Cipher.ENCRYPT_MODE, key()) }
        val sealed = cipher.iv + cipher.doFinal(json.encodeToString(StoredSession.serializer(), session).toByteArray())
        val tmp = File(file.parentFile, file.name + ".tmp")
        tmp.writeBytes(sealed)
        if (!tmp.renameTo(file)) { file.delete(); tmp.renameTo(file) }
    }

    /** Deletes the session and the key, so even a leftover copy of the file can't be read. */
    fun clear() {
        file.delete()
        runCatching { keyStore().deleteEntry(ALIAS) }
    }

    private fun keyStore() = KeyStore.getInstance(KEYSTORE).apply { load(null) }

    private fun key(): SecretKey {
        (keyStore().getEntry(ALIAS, null) as? KeyStore.SecretKeyEntry)?.let { return it.secretKey }
        val spec = KeyGenParameterSpec.Builder(ALIAS, KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT)
            .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
            .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
            .setKeySize(256)
            .setRandomizedEncryptionRequired(true)
            .build()
        return KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, KEYSTORE).apply { init(spec) }.generateKey()
    }

    companion object {
        private const val KEYSTORE = "AndroidKeyStore"
        private const val ALIAS = "appchod.session.v1"
        private const val TRANSFORM = "AES/GCM/NoPadding"
        private const val IV_BYTES = 12

        fun newStorePassphrase(): String {
            val bytes = ByteArray(32).also { SecureRandom().nextBytes(it) }
            return bytes.joinToString("") { "%02x".format(it) }
        }
    }
}
