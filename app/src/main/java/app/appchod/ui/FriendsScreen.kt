package app.appchod.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.appchod.chat.Friend
import app.appchod.chat.FriendRequest
import kotlinx.coroutines.launch
import app.appchod.chat.ME
import app.appchod.chat.Message
import app.appchod.chat.MessageKind

@Composable
fun FriendsScreen(
    friends: List<Friend>,
    messages: Map<String, List<Message>>,
    demo: Boolean,
    onOpen: (String) -> Unit,
    onLeaveDemo: () -> Unit,
    onAddFriend: suspend (String) -> String?,
    onOpenAccount: () -> Unit,
    onShareLink: () -> Unit,
    pendingAdd: String? = null,
    onPendingAddShown: () -> Unit = {},
) {
    val c = Appchod.colors
    var adding by remember { mutableStateOf(false) }
    var prefill by remember { mutableStateOf("") }
    LaunchedEffect(pendingAdd) {
        if (pendingAdd != null) { prefill = pendingAdd; adding = true; onPendingAddShown() }
    }
    Column(Modifier.fillMaxSize().background(c.paper)) {
        Row(
            Modifier.fillMaxWidth().padding(start = 16.dp, end = 16.dp, top = 18.dp, bottom = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Text("Appchod", color = c.ink, fontSize = 28.sp, fontWeight = FontWeight.Black)
            if (demo) {
                Text(
                    "DEMO",
                    modifier = Modifier
                        .border(2.dp, c.muted, RoundedCornerShape(6.dp))
                        .padding(horizontal = 6.dp, vertical = 2.dp),
                    color = c.muted, fontSize = 10.sp, fontWeight = FontWeight.ExtraBold,
                )
            } else {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    InkButton("+ Friend", onClick = { prefill = ""; adding = true }, background = c.yellow, textColor = c.onAccent,
                        padding = androidx.compose.foundation.layout.PaddingValues(horizontal = 10.dp, vertical = 6.dp))
                    InkButton("You", onClick = onOpenAccount,
                        padding = androidx.compose.foundation.layout.PaddingValues(horizontal = 10.dp, vertical = 6.dp))
                }
            }
        }
        if (demo) {
            Text(
                "These friends are pretend, so you can try the app. Nothing leaves your phone.",
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp),
                color = c.muted, fontSize = 13.sp,
            )
        } else if (friends.isEmpty()) {
            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text("No friends yet. Send someone your invite link, or add them by username.", color = c.muted)
                InkButton("Share my invite link", onClick = onShareLink, modifier = Modifier.fillMaxWidth())
            }
        }
        LazyColumn(
            modifier = Modifier.weight(1f),
            contentPadding = androidx.compose.foundation.layout.PaddingValues(12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            items(friends, key = { it.id }) { friend ->
                FriendRow(friend, messages[friend.id]?.lastOrNull(), onClick = { onOpen(friend.id) })
            }
        }
        if (demo) {
            InkButton(
                "Leave the demo",
                onClick = onLeaveDemo,
                modifier = Modifier.fillMaxWidth().padding(16.dp),
            )
        }
    }
    if (adding) AddFriendDialog(prefill, onDismiss = { adding = false }, onAdd = onAddFriend)
}

@Composable
private fun AddFriendDialog(prefill: String, onDismiss: () -> Unit, onAdd: suspend (String) -> String?) {
    val scope = rememberCoroutineScope()
    var input by remember { mutableStateOf(prefill) }
    var busy by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }
    AlertDialog(
        onDismissRequest = { if (!busy) onDismiss() },
        title = { Text("Add a friend") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text("Type their username, or paste the invite link they sent you. They'll get a friend request.")
                OutlinedTextField(input, { input = it.take(300) }, label = { Text("Username or link") }, singleLine = true)
                error?.let { Text(it, color = Appchod.colors.pink) }
            }
        },
        confirmButton = {
            TextButton(enabled = !busy && input.isNotBlank(), onClick = {
                busy = true
                scope.launch {
                    error = onAdd(input)
                    busy = false
                    if (error == null) onDismiss()
                }
            }) { Text(if (busy) "Sending…" else "Send request") }
        },
        dismissButton = { TextButton(enabled = !busy, onClick = onDismiss) { Text("Cancel") } },
        shape = RoundedCornerShape(16.dp),
    )
}

@Composable
private fun FriendRow(friend: Friend, last: Message?, onClick: () -> Unit) {
    val c = Appchod.colors
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .inked(c.card, c.ink, c.shadow)
            .clickable(onClick = onClick)
            .padding(12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Avatar(friend)
        Column(Modifier.weight(1f)) {
            Text(friend.name, color = c.ink, fontWeight = FontWeight.ExtraBold, fontSize = 16.sp)
            Text(
                when {
                    friend.request == FriendRequest.INCOMING -> "Wants to be friends · tap to answer"
                    friend.request == FriendRequest.OUTGOING -> "Request sent"
                    friend.blocked -> "Blocked"
                    last == null -> "Say something weird"
                    else -> (if (last.senderId == ME) "You: " else "") + last.preview()
                },
                color = c.muted, fontSize = 13.sp, maxLines = 1, overflow = TextOverflow.Ellipsis,
            )
        }
        if (friend.request == FriendRequest.INCOMING) Text("NEW", color = c.pink, fontWeight = FontWeight.Black, fontSize = 12.sp)
        if (friend.spicy.active) Text("🌶", fontSize = 18.sp)
    }
}

@Composable
fun Avatar(friend: Friend, size: Int = 44) {
    val c = Appchod.colors
    Box(
        Modifier
            .size(size.dp)
            .background(c.avatar[friend.colorIndex % c.avatar.size], CircleShape)
            .border(2.dp, c.ink, CircleShape),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            friend.name.removePrefix("@").split(" ").mapNotNull { it.firstOrNull()?.uppercaseChar() }.take(2).joinToString(""),
            color = c.onAccent, fontWeight = FontWeight.Black, fontSize = (size / 3).sp,
        )
    }
}

fun Message.preview(): String = when (kind) {
    MessageKind.STICKER -> "[sticker] $text"
    MessageKind.QUOTE -> "“$text”"
    MessageKind.REMIX -> "[remix] $text"
    MessageKind.NORMIE -> "📵 tried to talk normally"
    MessageKind.BLOCKED -> "🚫 message hidden"
    MessageKind.LOCKED -> "🔒 locked message"
    else -> text
}.let { if (spicy) "🌶 spicy message" else it }
