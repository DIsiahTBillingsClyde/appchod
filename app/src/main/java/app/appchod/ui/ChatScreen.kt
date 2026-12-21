package app.appchod.ui

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.appchod.chat.Friend
import app.appchod.chat.ME
import app.appchod.chat.Message
import app.appchod.chat.MessageKind
import app.appchod.chat.FriendRequest
import app.appchod.chat.SpicyStatus
import app.appchod.chat.Sticker
import app.appchod.packs.StickerAnimation

@Composable
fun ChatScreen(
    friend: Friend,
    messages: List<Message>,
    typing: Boolean,
    onBack: () -> Unit,
    onToggleSpicy: () -> Unit,
    onToggleBlock: () -> Unit,
    onReport: (List<String>, String) -> Unit,
    onAnswerRequest: (Boolean) -> Unit = {},
    composer: @Composable () -> Unit,
) {
    val c = Appchod.colors
    val listState = rememberLazyListState()
    val revealed = remember { mutableStateListOf<String>() }
    var reportTarget by remember { mutableStateOf<List<Message>?>(null) }

    LaunchedEffect(messages.size, typing) {
        val count = messages.size + 1 + (if (typing) 1 else 0)
        listState.animateScrollToItem(count - 1)
    }

    Column(Modifier.fillMaxSize().background(c.paper)) {
        ChatTopBar(friend, onBack, onToggleSpicy, onToggleBlock, onReportChat = { reportTarget = messages.filter { it.senderId != ME }.takeLast(20) })
        LazyColumn(
            state = listState,
            modifier = Modifier.weight(1f).fillMaxWidth(),
            contentPadding = androidx.compose.foundation.layout.PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            item {
                Text(
                    "Plain text is banned in here. Use the drawer below to talk to ${friend.name.substringBefore(' ')}. Long-press a message to report it.",
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp),
                    color = c.muted, fontSize = 13.sp, textAlign = TextAlign.Center,
                )
            }
            items(messages, key = { it.id }) { m ->
                val hidden = m.spicy && !friend.spicy.active && m.id !in revealed
                MessageRow(
                    message = m,
                    friend = friend,
                    hidden = hidden,
                    onReveal = { revealed += m.id },
                    onLongPress = { if (m.senderId != ME) reportTarget = listOf(m) },
                )
            }
            if (typing) item { TypingBubble() }
        }
        if (friend.request == FriendRequest.INCOMING) {
            Column(Modifier.fillMaxWidth().background(c.card).padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text("${friend.handle} wants to be friends. They can't message you until you accept.", color = c.ink, textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth())
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    InkButton("Accept", onClick = { onAnswerRequest(true) }, background = c.mint, textColor = c.onAccent, modifier = Modifier.weight(1f))
                    InkButton("Decline", onClick = { onAnswerRequest(false) }, modifier = Modifier.weight(1f))
                }
            }
        } else if (friend.request == FriendRequest.OUTGOING) {
            Text(
                "Friend request sent. You can chat once ${friend.handle} accepts.",
                modifier = Modifier.fillMaxWidth().background(c.card).padding(16.dp),
                color = c.muted, textAlign = TextAlign.Center,
            )
        } else if (friend.blocked) {
            Text(
                "You blocked ${friend.name.substringBefore(' ')}. Unblock from the menu to chat again.",
                modifier = Modifier.fillMaxWidth().background(c.card).padding(16.dp),
                color = c.muted, textAlign = TextAlign.Center,
            )
        } else {
            composer()
        }
    }

    reportTarget?.let { target ->
        ReportDialog(
            friend = friend,
            count = target.size,
            onDismiss = { reportTarget = null },
            onSend = { note -> onReport(target.map { it.id }, note); reportTarget = null },
        )
    }
}

@Composable
private fun ChatTopBar(
    friend: Friend,
    onBack: () -> Unit,
    onToggleSpicy: () -> Unit,
    onToggleBlock: () -> Unit,
    onReportChat: () -> Unit,
) {
    val c = Appchod.colors
    var menu by remember { mutableStateOf(false) }
    val first = friend.name.substringBefore(' ')
    Row(
        Modifier.fillMaxWidth().background(c.card).padding(horizontal = 8.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Text("←", fontSize = 24.sp, color = c.ink, modifier = Modifier.clickable(role = Role.Button, onClickLabel = "Back", onClick = onBack).padding(8.dp))
        Avatar(friend, size = 38)
        Column(Modifier.weight(1f)) {
            Text(friend.name, color = c.ink, fontWeight = FontWeight.Black, fontSize = 17.sp, maxLines = 1)
            Text(friend.handle, color = c.muted, fontSize = 12.sp)
        }
        val (label, bg) = when (friend.spicy.status) {
            SpicyStatus.ON -> "🌶 On" to c.pink
            SpicyStatus.WAITING_FOR_THEM -> "🌶 Waiting" to c.yellow
            SpicyStatus.THEY_WANT_IT -> "🌶 $first wants it" to c.card
            SpicyStatus.OFF -> "🌶 Off" to c.card
        }
        InkButton(
            label, onClick = onToggleSpicy, background = bg,
            textColor = if (bg == c.card) c.ink else c.onAccent,
            padding = androidx.compose.foundation.layout.PaddingValues(horizontal = 10.dp, vertical = 6.dp),
        )
        Box {
            Text("⋮", fontSize = 24.sp, color = c.ink, modifier = Modifier.clickable(role = Role.Button, onClickLabel = "Chat menu") { menu = true }.padding(8.dp))
            DropdownMenu(expanded = menu, onDismissRequest = { menu = false }) {
                DropdownMenuItem(text = { Text("Report $first") }, onClick = { menu = false; onReportChat() })
                DropdownMenuItem(text = { Text(if (friend.blocked) "Unblock $first" else "Block $first") }, onClick = { menu = false; onToggleBlock() })
            }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun MessageRow(message: Message, friend: Friend, hidden: Boolean, onReveal: () -> Unit, onLongPress: () -> Unit) {
    val c = Appchod.colors
    val mine = message.senderId == ME
    Column(
        Modifier.fillMaxWidth(),
        horizontalAlignment = if (mine) Alignment.End else Alignment.Start,
        verticalArrangement = Arrangement.spacedBy(3.dp),
    ) {
        Box(
            Modifier
                .widthIn(max = 300.dp)
                .combinedClickable(onClick = { if (hidden) onReveal() }, onLongClick = onLongPress, onLongClickLabel = "Report"),
        ) {
            if (hidden) {
                Text(
                    "🌶 Spicy message · tap to reveal",
                    modifier = Modifier.inked(c.card, c.ink, c.shadow).padding(14.dp),
                    color = c.muted, fontWeight = FontWeight.Bold,
                )
            } else {
                Bubble(message, mine)
            }
        }
        Text(
            (if (mine) "You" else friend.name.substringBefore(' ')) + if (message.kind == MessageKind.REMIX) " · AI remix" else "",
            color = c.muted, fontSize = 11.sp, fontWeight = FontWeight.SemiBold,
        )
    }
}

@Composable
private fun Bubble(m: Message, mine: Boolean) {
    val c = Appchod.colors
    val bg = if (mine) c.yellow else c.card
    val fg = if (mine) c.onAccent else c.ink
    when (m.kind) {
        MessageKind.STICKER -> m.sticker?.let { StickerCard(it, mine) }
        MessageKind.EMOJI -> Column {
            Text(m.text, fontSize = 44.sp)
        }
        MessageKind.SWEAR -> Text(
            m.text.uppercase(),
            modifier = Modifier.inked(if (mine) c.yellow else c.pink, c.ink, c.shadow).padding(14.dp),
            color = c.onAccent, fontSize = 22.sp, fontWeight = FontWeight.Black, lineHeight = 24.sp,
        )
        MessageKind.QUOTE -> Column(Modifier.inked(bg, c.ink, c.shadow).padding(14.dp)) {
            Text("“${m.text}”", color = fg, fontSize = 16.sp, fontStyle = FontStyle.Italic)
            m.detail?.let { Text("— $it", color = fg.copy(alpha = 0.75f), fontSize = 12.sp, fontWeight = FontWeight.ExtraBold) }
        }
        MessageKind.INSULT -> Text(
            m.text,
            modifier = Modifier.rotate(if (mine) 1.2f else -1.2f).inked(bg, c.ink, c.shadow).padding(14.dp),
            color = fg, fontSize = 16.sp, fontWeight = FontWeight.ExtraBold,
        )
        MessageKind.NORMIE -> Text(
            if (mine) "📵 You tried to talk normally" else "📵 Tried to talk normally. Appchod hid it.",
            modifier = Modifier.inked(c.card, c.ink, c.shadow).padding(14.dp),
            color = c.muted, fontWeight = FontWeight.Bold, fontStyle = FontStyle.Italic,
        )
        MessageKind.BLOCKED -> Text(
            "🚫 Message hidden" + (m.detail?.let { ": $it" } ?: ""),
            modifier = Modifier.inked(c.card, c.ink, c.shadow).padding(14.dp),
            color = c.muted, fontWeight = FontWeight.Bold,
        )
        MessageKind.LOCKED -> Text(
            "🔒 Locked. This phone doesn't have the key for this message yet.",
            modifier = Modifier.inked(c.card, c.ink, c.shadow).padding(14.dp),
            color = c.muted, fontWeight = FontWeight.Bold,
        )
        MessageKind.MADLIB, MessageKind.REMIX -> Column(Modifier.inked(if (mine) c.mint else c.card, c.ink, c.shadow).padding(14.dp)) {
            Label(if (m.kind == MessageKind.REMIX) "AI remix · ${m.detail ?: ""}" else "Mad lib")
            Spacer(Modifier.height(4.dp))
            Text(m.text, color = if (mine) c.onAccent else c.ink, fontSize = 16.sp, fontWeight = FontWeight.SemiBold)
        }
    }
}

@Composable
fun StickerCard(sticker: Sticker, mine: Boolean = false, compact: Boolean = false) {
    val c = Appchod.colors
    val t = rememberInfiniteTransition(label = "sticker")
    val phase by t.animateFloat(
        0f, 1f,
        infiniteRepeatable(tween(if (sticker.animation == StickerAnimation.SPIN) 1400 else 800, easing = LinearEasing), RepeatMode.Reverse),
        label = "phase",
    )
    val spin by t.animateFloat(0f, 360f, infiniteRepeatable(tween(1400, easing = LinearEasing)), label = "spin")
    Column(
        Modifier
            .width(if (compact) 110.dp else 190.dp)
            .inked(if (mine) c.pink else c.blue, c.ink, c.shadow),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(
            sticker.emoji,
            fontSize = if (compact) 32.sp else 60.sp,
            modifier = Modifier
                .padding(top = if (compact) 8.dp else 18.dp)
                .graphicsLayer {
                    when (sticker.animation) {
                        StickerAnimation.PULSE -> { scaleX = 1f + phase * 0.25f; scaleY = scaleX }
                        StickerAnimation.SHAKE -> { translationX = (phase - 0.5f) * 16f; rotationZ = (phase - 0.5f) * 12f }
                        StickerAnimation.SPIN -> rotationZ = spin
                        StickerAnimation.SLIDE -> translationX = (phase - 0.5f) * (if (compact) 30f else 90f)
                        StickerAnimation.BOUNCE -> translationY = -phase * 18f
                        StickerAnimation.TILT -> rotationZ = (phase - 0.5f) * 28f
                    }
                },
        )
        Text(
            sticker.caption.uppercase(),
            modifier = Modifier.padding(8.dp),
            color = if (mine) c.onAccent else c.onBlue,
            fontSize = if (compact) 10.sp else 14.sp,
            fontWeight = FontWeight.Black,
            textAlign = TextAlign.Center,
            lineHeight = if (compact) 11.sp else 15.sp,
        )
    }
}

@Composable
private fun TypingBubble() {
    val c = Appchod.colors
    Text("•••", modifier = Modifier.inked(c.card, c.ink, c.shadow).padding(horizontal = 16.dp, vertical = 10.dp), color = c.ink, fontWeight = FontWeight.Black)
}

@Composable
private fun ReportDialog(friend: Friend, count: Int, onDismiss: () -> Unit, onSend: (String) -> Unit) {
    var note by remember { mutableStateOf("") }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Report ${friend.name.substringBefore(' ')}") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text("$count message${if (count == 1) "" else "s"} will be shared with moderators, along with your note. Moderators can't see anything else in your chats.")
                OutlinedTextField(note, { note = it.take(500) }, label = { Text("What's wrong? (optional)") }, minLines = 2)
            }
        },
        confirmButton = { TextButton(onClick = { onSend(note) }) { Text("Send report") } },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } },
        shape = RoundedCornerShape(16.dp),
    )
}
