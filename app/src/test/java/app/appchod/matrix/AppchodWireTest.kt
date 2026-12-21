package app.appchod.matrix

import app.appchod.chat.MessageDraft
import app.appchod.chat.MessageKind
import app.appchod.chat.Sticker
import app.appchod.packs.StickerAnimation
import app.appchod.safety.SafetyFilter
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class AppchodWireTest {
    private val filter = SafetyFilter()

    /** Builds the event JSON the SDK would hand back for what we sent. */
    private fun roundTrip(draft: MessageDraft, spicyActive: Boolean = false): AppchodWire.Incoming {
        val out = AppchodWire.encode(draft)
        val extra = Json.parseToJsonElement(out.extraContentJson).jsonObject
        val content = """{"msgtype":"m.text","body":${Json.encodeToString(out.fallbackBody)},"${AppchodWire.KEY}":${extra[AppchodWire.KEY]}}"""
        val event = """{"type":"m.room.message","sender":"@a:x","content":$content}"""
        return AppchodWire.decode(event, spicyActive, filter)
    }

    @Test
    fun everySendableKindSurvivesTheTrip() {
        val drafts = listOf(
            MessageDraft(MessageKind.QUOTE, "Hell is other people.", detail = "Sartre"),
            MessageDraft(MessageKind.INSULT, "Your vibe is a loading screen."),
            MessageDraft(MessageKind.EMOJI, "🍕❓", detail = "Pizza?"),
            MessageDraft(MessageKind.MADLIB, "My cat is a sentient spoon."),
            MessageDraft(MessageKind.REMIX, "Thy vibe doth buffer.", detail = "Shakespeare"),
            MessageDraft(MessageKind.STICKER, "Grabs popcorn", sticker = Sticker("🍿", "Grabs popcorn", StickerAnimation.BOUNCE)),
        )
        for (d in drafts) {
            val r = roundTrip(d)
            assertTrue("$d -> $r", r is AppchodWire.Incoming.Appchod)
            assertEquals(d, (r as AppchodWire.Incoming.Appchod).draft)
        }
    }

    @Test
    fun fallbackIsReadableAndHidesSpicy() {
        assertEquals("[Appchod quote] “Hi” — Me", AppchodWire.encode(MessageDraft(MessageKind.QUOTE, "Hi", detail = "Me")).fallbackBody)
        val spicy = AppchodWire.encode(MessageDraft(MessageKind.SWEAR, "Shitballs!", spicy = true)).fallbackBody
        assertFalse(spicy.contains("Shit"))
    }

    @Test
    fun plainTextFromOtherAppsIsNormie() {
        val e = """{"type":"m.room.message","content":{"msgtype":"m.text","body":"hey what's up"}}"""
        assertEquals(AppchodWire.Incoming.Normie, AppchodWire.decode(e, false, filter))
        assertEquals(AppchodWire.Incoming.Normie, AppchodWire.decode("not json", false, filter))
    }

    @Test
    fun untrustedPayloadsAreChecked() {
        fun ev(payload: String) = """{"content":{"msgtype":"m.text","body":"x","app.appchod.message":$payload}}"""
        assertTrue(AppchodWire.decode(ev("""{"v":1,"kind":"text","text":"hi"}"""), false, filter) is AppchodWire.Incoming.Blocked)
        assertTrue(AppchodWire.decode(ev("""{"v":99,"kind":"quote","text":"hi"}"""), false, filter) is AppchodWire.Incoming.Blocked)
        assertTrue(AppchodWire.decode(ev("""{"v":1,"kind":"quote","text":"${"a".repeat(501)}"}"""), false, filter) is AppchodWire.Incoming.Blocked)
        assertTrue(AppchodWire.decode(ev("""{"v":1,"kind":"sticker","text":"no sticker"}"""), false, filter) is AppchodWire.Incoming.Blocked)
        assertTrue(AppchodWire.decode(ev("""{"v":1,"kind":"insult","text":"I will kill you"}"""), true, filter) is AppchodWire.Incoming.Blocked)
        assertTrue(AppchodWire.decode(ev("""[1,2]"""), false, filter) is AppchodWire.Incoming.Normie)
    }

    @Test
    fun swearsAreSpicyEvenIfTheSenderSaysNot() {
        val e = """{"content":{"app.appchod.message":{"v":1,"kind":"insult","text":"You absolute shit","spicy":false}}}"""
        val r = AppchodWire.decode(e, spicyActive = false, filter = filter) as AppchodWire.Incoming.Appchod
        assertTrue(r.draft.spicy)
    }

    @Test
    fun spicyConsentTrustsOnlyEachPersonsOwnEvent() {
        val me = "@me:x"
        val them = "@them:x"
        fun e(key: String, sender: String, on: Boolean) = SpicyWire.StateEntry(key, sender, SpicyWire.content(on))
        assertEquals(false to false, SpicyWire.consent(emptyList(), me, listOf(them)))
        assertEquals(true to false, SpicyWire.consent(listOf(e(me, me, true)), me, listOf(them)))
        assertEquals(true to true, SpicyWire.consent(listOf(e(me, me, true), e(them, them, true)), me, listOf(them)))
        // They can't switch it on for me.
        assertEquals(false to true, SpicyWire.consent(listOf(e(me, them, true), e(them, them, true)), me, listOf(them)))
        assertEquals(false to false, SpicyWire.consent(listOf(SpicyWire.StateEntry(them, them, "garbage")), me, listOf(them)))
    }
}
