package app.appchod.matrix

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class FriendLinksTest {
    private val server = "chat.example.org"

    @Test
    fun parsesEveryWayOfNamingAFriend() {
        val id = "@tasha:chat.example.org"
        assertEquals(id, FriendLinks.parse("tasha", server))
        assertEquals(id, FriendLinks.parse("  Tasha ", server))
        assertEquals(id, FriendLinks.parse(id, server))
        assertEquals(id, FriendLinks.parse("@tasha:Chat.Example.org", server))
        assertEquals(id, FriendLinks.parse(FriendLinks.shareLink(id), server))
        assertEquals(id, FriendLinks.parse("https://matrix.to/#/%40tasha%3Achat.example.org", server))
        assertEquals(id, FriendLinks.parse(FriendLinks.appLink(id), server))
        assertEquals(id, FriendLinks.parse("matrix:u/tasha:chat.example.org?action=chat", server))
        assertEquals("@a:localhost:8448", FriendLinks.parse("@a:localhost:8448", server))
    }

    @Test
    fun rejectsJunk() {
        for (bad in listOf("", "   ", "@:x", "@tasha", "tasha:x", "https://evil.example/#/@a:b", "https://matrix.to/#/!room:x",
            "@ta sha:x", "@tasha:ex ample.org", "@tasha:x/../y", "appchod://add/@a:b/c", "@" + "a".repeat(300) + ":x")) {
            assertNull(bad, FriendLinks.parse(bad, server))
        }
    }

    @Test
    fun shareTextContainsTheLink() {
        assert(FriendLinks.shareText("@a:b").contains("https://matrix.to/#/@a:b"))
    }
}
