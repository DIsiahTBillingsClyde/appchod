package app.appchod.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.appchod.chat.MessageDraft
import app.appchod.chat.MessageKind
import app.appchod.chat.Sticker
import app.appchod.chat.toMessageKind
import app.appchod.packs.ContentPacks
import app.appchod.packs.MadLibTemplate
import app.appchod.packs.PackKind
import app.appchod.remix.RemixRequest
import app.appchod.remix.RemixResult
import app.appchod.remix.RemixStyle
import app.appchod.safety.SafetyCategory
import kotlinx.coroutines.launch

private enum class Tab(val label: String) {
    STICKERS("Stickers"), QUOTES("Quotes"), INSULTS("Insults"), SWEARS("Swears"),
    EMOJI("Emoji riddles"), MADLIBS("Mad libs"), REMIX("✨ Remix"),
}

@Composable
fun Composer(
    packs: ContentPacks,
    spicyActive: Boolean,
    onSend: (MessageDraft) -> Boolean,
    onRemix: suspend (RemixRequest) -> RemixResult,
    onNotice: (String) -> Unit,
) {
    val c = Appchod.colors
    var tab by rememberSaveable { mutableStateOf(Tab.STICKERS) }
    Column(Modifier.fillMaxWidth().background(c.card)) {
        LazyRow(
            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 10.dp),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            items(Tab.entries) { t ->
                val selected = t == tab
                Text(
                    t.label,
                    modifier = Modifier
                        .background(if (selected) c.ink else c.paper, RoundedCornerShape(50))
                        .border(2.dp, c.ink, RoundedCornerShape(50))
                        .clickable(role = Role.Tab) { tab = t }
                        .padding(horizontal = 12.dp, vertical = 5.dp),
                    color = if (selected) c.paper else c.ink,
                    fontWeight = FontWeight.ExtraBold, fontSize = 13.sp,
                )
            }
        }
        Column(Modifier.fillMaxWidth().height(260.dp).padding(horizontal = 12.dp)) {
            when (tab) {
                Tab.STICKERS -> StickerGrid(packs) { onSend(it) }
                Tab.QUOTES -> TextGrid(packs, PackKind.QUOTE, spicyActive, onSend)
                Tab.INSULTS -> TextGrid(packs, PackKind.INSULT, spicyActive, onSend)
                Tab.SWEARS -> TextGrid(packs, PackKind.SWEAR, spicyActive, onSend)
                Tab.EMOJI -> TextGrid(packs, PackKind.EMOJI, spicyActive, onSend)
                Tab.MADLIBS -> MadLibPanel(packs.madLibs) { text ->
                    if (!onSend(MessageDraft(MessageKind.MADLIB, text))) onNotice("That combination was blocked by the safety filter.")
                }
                Tab.REMIX -> RemixPanel(spicyActive, onRemix, onSend, onNotice)
            }
        }
    }
}

@Composable
private fun StickerGrid(packs: ContentPacks, onSend: (MessageDraft) -> Unit) {
    LazyVerticalGrid(GridCells.Adaptive(110.dp), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp), contentPadding = PaddingValues(bottom = 12.dp, end = 4.dp)) {
        item(span = { GridItemSpan(maxLineSpan) }) {
            Note("Built-in stickers for now. GIF search arrives in a later milestone.")
        }
        items(packs.stickers) { s ->
            val sticker = Sticker(s.emoji, s.caption, s.animation)
            androidx.compose.foundation.layout.Box(Modifier.clickable(role = Role.Button, onClickLabel = "Send ${s.caption}") {
                onSend(MessageDraft(MessageKind.STICKER, s.caption, sticker = sticker))
            }) { StickerCard(sticker, compact = true) }
        }
    }
}

@Composable
private fun TextGrid(packs: ContentPacks, kind: PackKind, spicyActive: Boolean, onSend: (MessageDraft) -> Boolean) {
    val c = Appchod.colors
    val entries = packs.entries(kind, spicyActive)
    val hasSpicy = packs.entries(kind, true).any { it.spicy }
    LazyVerticalGrid(
        GridCells.Adaptive(if (kind == PackKind.EMOJI) 120.dp else 150.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
        contentPadding = PaddingValues(bottom = 12.dp, end = 4.dp),
    ) {
        if (hasSpicy && !spicyActive) {
            item(span = { GridItemSpan(maxLineSpan) }) { Note("Turn on 🌶 spicy mode with your friend to unlock the real swears.") }
        }
        items(entries) { e ->
            Column(
                Modifier
                    .fillMaxWidth()
                    .inked(c.paper, c.ink, c.shadow, RoundedCornerShape(12.dp), 12.dp, 2.dp)
                    .clickable(role = Role.Button) {
                        onSend(MessageDraft(kind.toMessageKind(), e.text, detail = e.by ?: e.meaning, spicy = e.spicy))
                    }
                    .padding(10.dp),
            ) {
                Text(e.text, color = c.ink, fontSize = if (kind == PackKind.EMOJI) 26.sp else 13.sp)
                (e.by ?: e.meaning)?.let { Text(it, color = c.muted, fontSize = 11.sp) }
                if (e.spicy) Text("18+", color = c.pink, fontSize = 10.sp, fontWeight = FontWeight.Black)
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun MadLibPanel(templates: List<MadLibTemplate>, onSend: (String) -> Unit) {
    val c = Appchod.colors
    var index by rememberSaveable { mutableIntStateOf(0) }
    val template = templates[index % templates.size]
    val values = remember(index) { mutableStateMapOf<String, String>().apply { template.slots.forEach { (k, v) -> put(k, v.random()) } } }
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Note("Tap a highlighted word to swap it.")
        FlowRow(
            Modifier.fillMaxWidth().inked(c.paper, c.ink, c.shadow).padding(14.dp),
            horizontalArrangement = Arrangement.spacedBy(4.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            template.template.split(MadLibTemplate.SLOT).let { parts ->
                val names = template.slotNames
                parts.forEachIndexed { i, part ->
                    part.split(" ").filter { it.isNotEmpty() }.forEach { Text(it, color = c.ink, fontSize = 17.sp, fontWeight = FontWeight.SemiBold) }
                    names.getOrNull(i)?.let { slot ->
                        Text(
                            values[slot].orEmpty(),
                            modifier = Modifier
                                .background(c.yellow, RoundedCornerShape(8.dp))
                                .border(2.dp, c.ink, RoundedCornerShape(8.dp))
                                .clickable(role = Role.Button, onClickLabel = "Swap word") {
                                    val options = template.slots.getValue(slot)
                                    values[slot] = options[(options.indexOf(values[slot]) + 1) % options.size]
                                }
                                .padding(horizontal = 8.dp),
                            color = c.onAccent, fontSize = 17.sp, fontWeight = FontWeight.ExtraBold,
                        )
                    }
                }
            }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            InkButton("Send it", onClick = { onSend(template.fill(values)); index++ }, background = c.pink, textColor = c.onAccent)
            InkButton("New template", onClick = { index++ })
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun RemixPanel(
    spicyActive: Boolean,
    onRemix: suspend (RemixRequest) -> RemixResult,
    onSend: (MessageDraft) -> Boolean,
    onNotice: (String) -> Unit,
) {
    val c = Appchod.colors
    val scope = rememberCoroutineScope()
    var input by rememberSaveable { mutableStateOf("") }
    var style by rememberSaveable { mutableStateOf(RemixStyle.SHAKESPEARE) }
    var output by rememberSaveable { mutableStateOf<String?>(null) }
    var busy by remember { mutableStateOf(false) }

    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        OutlinedTextField(
            value = input,
            onValueChange = { input = it.take(280); output = null },
            modifier = Modifier.fillMaxWidth(),
            label = { Text("Say what you mean. This is never sent.") },
            minLines = 2,
        )
        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            RemixStyle.entries.forEach { s ->
                val on = s == style
                Text(
                    s.label,
                    modifier = Modifier
                        .background(if (on) c.blue else c.paper, RoundedCornerShape(50))
                        .border(2.dp, c.ink, RoundedCornerShape(50))
                        .clickable(role = Role.RadioButton) { style = s; output = null }
                        .padding(horizontal = 10.dp, vertical = 3.dp),
                    color = if (on) c.onBlue else c.ink, fontSize = 12.sp, fontWeight = FontWeight.Bold,
                )
            }
        }
        Column(
            Modifier.fillMaxWidth().border(2.dp, c.muted, RoundedCornerShape(14.dp)).padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Label("What they'll see")
            Text(
                output ?: if (busy) "Remixing…" else "Pick a style, then remix your message.",
                color = if (output == null) c.muted else c.ink,
                fontWeight = if (output == null) FontWeight.Normal else FontWeight.Bold,
            )
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                InkButton(
                    if (output == null) "Remix it" else "Reroll",
                    enabled = !busy,
                    background = c.blue, textColor = c.onBlue,
                    onClick = {
                        busy = true
                        scope.launch {
                            when (val r = onRemix(RemixRequest(input, style, spicyActive))) {
                                is RemixResult.Ok -> output = r.text
                                is RemixResult.Blocked -> onNotice(blockedMessage(r.categories))
                                RemixResult.RateLimited -> onNotice("That's a lot of remixes. Wait a minute and try again.")
                                RemixResult.EmptyInput -> onNotice("Type what you mean first.")
                            }
                            busy = false
                        }
                    },
                )
                InkButton(
                    "Send", enabled = output != null && !busy, background = c.pink, textColor = c.onAccent,
                    onClick = {
                        output?.let { text ->
                            if (onSend(MessageDraft(MessageKind.REMIX, text, detail = style.label, spicy = spicyActive))) {
                                input = ""; output = null
                            } else {
                                onNotice("That remix was blocked by the safety filter. Try a reroll.")
                            }
                        }
                    },
                )
            }
        }
        Note("Preset remixes for now. The on-device AI model arrives in a later milestone; nothing you type leaves your phone.")
    }
}

private fun blockedMessage(categories: Set<SafetyCategory>): String = when {
    SafetyCategory.HATE in categories || SafetyCategory.THREAT in categories ->
        "That can't be sent: Appchod blocks hate and threats."
    SafetyCategory.PROFANITY in categories -> "Real swears need 🌶 spicy mode on for both of you."
    else -> "That remix was too long. Try again."
}

@Composable
private fun Note(text: String) {
    Text(text, color = Appchod.colors.muted, fontSize = 12.sp, modifier = Modifier.padding(bottom = 4.dp))
}
