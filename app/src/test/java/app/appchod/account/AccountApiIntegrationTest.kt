package app.appchod.account

import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Assume.assumeTrue
import org.junit.Before
import org.junit.Test
import kotlin.random.Random

/**
 * Runs against a real Synapse started by `server/dev/run-local-synapse.sh`, with the same
 * configuration as production. Skipped unless APPCHOD_TEST_HOMESERVER and
 * APPCHOD_TEST_INVITE_TOKEN are set (CI sets them in the integration job).
 */
class AccountApiIntegrationTest {

    private lateinit var api: MatrixAccountApi
    private lateinit var token: String

    @Before
    fun setUp() {
        val server = System.getenv("APPCHOD_TEST_HOMESERVER")
        val invite = System.getenv("APPCHOD_TEST_INVITE_TOKEN")
        assumeTrue("No test homeserver configured", !server.isNullOrBlank() && !invite.isNullOrBlank())
        api = MatrixAccountApi(Homeserver.parse(server!!))
        token = invite!!
    }

    private fun name() = "t" + Random.nextLong(1L shl 40).toString(36)
    private val password = "correct horse battery"

    @Test
    fun registerChecksTheInviteToken() = runBlocking {
        val user = name()
        assertTrue(api.isUsernameAvailable(user))
        assertTrue(api.isInviteTokenValid(token))
        assertFalse(api.isInviteTokenValid("not-a-real-token"))

        val bad = runCatching { api.register(user, password, "not-a-real-token") }.exceptionOrNull()
        assertTrue("expected a Matrix error, got $bad", bad is MatrixException)

        val reg = api.register(user, password, token)
        assertTrue(reg.userId.startsWith("@$user:"))
        assertEquals(null, reg.accessToken) // inhibit_login: the SDK signs in afterwards.

        val taken = runCatching { api.isUsernameAvailable(user) }.exceptionOrNull() as MatrixException
        assertEquals("M_USER_IN_USE", taken.errcode)
    }

    @Test
    fun reportAndEraseAccount() = runBlocking {
        val alice = name()
        val bob = name()
        api.register(bob, password, token)
        val a = api.register(alice, password, token, login = true)
        assertNotNull(a.accessToken)

        api.reportUser(a.accessToken!!, "@$bob:localhost", "Appchod test report")

        val wrong = runCatching { api.deactivate(a.accessToken!!, a.userId, "wrong password!") }.exceptionOrNull()
        assertTrue("expected a Matrix error, got $wrong", wrong is MatrixException)

        api.deactivate(a.accessToken!!, a.userId, password, erase = true)
        val login = runCatching { api.login(alice, password) }.exceptionOrNull() as MatrixException
        // Erasing removes the password, so Synapse refuses the login outright.
        assertTrue(login.errcode, login.errcode in setOf("M_FORBIDDEN", "M_USER_DEACTIVATED"))
        // The old session is gone too.
        val reuse = runCatching { api.reportUser(a.accessToken!!, "@$bob:localhost", "after deletion") }.exceptionOrNull() as MatrixException
        assertEquals(401, reuse.httpStatus)
    }
}
