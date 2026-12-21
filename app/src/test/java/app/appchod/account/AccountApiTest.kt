package app.appchod.account

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertThrows
import org.junit.Test

class AccountApiTest {

    @Test
    fun homeserverNeedsHttpsExceptOnThisMachine() {
        assertEquals("https://chat.example.org", Homeserver.parse("chat.example.org").baseUrl)
        assertEquals("https://chat.example.org", Homeserver.parse(" https://Chat.Example.org/ ").baseUrl)
        assertEquals("http://127.0.0.1:8008", Homeserver.parse("http://127.0.0.1:8008").baseUrl)
        assertThrows(IllegalArgumentException::class.java) { Homeserver.parse("http://chat.example.org") }
        assertThrows(IllegalArgumentException::class.java) { Homeserver.parse("ftp://chat.example.org") }
        assertThrows(IllegalArgumentException::class.java) { Homeserver.parse("https://me:pw@chat.example.org") }
        assertThrows(IllegalArgumentException::class.java) { Homeserver.parse("https://chat.example.org/?x=1") }
    }

    @Test
    fun usernameRules() {
        assertNull(Usernames.problem("tasha"))
        assertNull(Usernames.problem("dev.nair_99"))
        assertNotNull(Usernames.problem("ab"))
        assertNotNull(Usernames.problem("Tasha"))
        assertNotNull(Usernames.problem("-tasha"))
        assertNotNull(Usernames.problem("tasha@x"))
        assertNotNull(Usernames.problem("admin"))
        assertNotNull(Usernames.problem("appchod-support"))
        assertNotNull(Usernames.problem("shit.head"))
    }

    @Test
    fun registrationNeverPrintsTheToken() {
        val r = Registration("@a:b", "secret-token", "DEV")
        assert("secret-token" !in r.toString())
    }
}
