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
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.appchod.chat.Friend
import app.appchod.chat.ME
import app.appchod.chat.Message
import app.appchod.chat.MessageKind

@Composable
fun FriendsScreen(
    friends: List<Friend>,
    messages: Map<String, List<Message>>,
    onOpen: (String) -> Unit,
    onResetDemo: () -> Unit,
) {
    val c = Appchod.colors
    Column(Modifier.fillMaxSize().background(c.paper)) {
        Row(
            Modifier.fillMaxWidth().padding(start = 16.dp, end = 16.dp, top = 18.dp, bottom = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Text("Appchod", color = c.ink, fontSize = 28.sp, fontWeight = FontWeight.Black)
            Text(
                "PREVIEW",
                modifier = Modifier
                    .border(2.dp, c.muted, RoundedCornerShape(6.dp))
                    .padding(horizontal = 6.dp, vertical = 2.dp),
                color = c.muted, fontSize = 10.sp, fontWeight = FontWeight.ExtraBold,
            )
        }
        Text(
            "These friends are simulated so you can try the app. Real accounts, invite links and QR codes arrive in the next milestone.",
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp),
            color = c.muted, fontSize = 13.sp,
        )
        LazyColumn(
            modifier = Modifier.weight(1f),
            contentPadding = androidx.compose.foundation.layout.PaddingValues(12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            items(friends, key = { it.id }) { friend ->
                FriendRow(friend, messages[friend.id]?.lastOrNull(), onClick = { onOpen(friend.id) })
            }
        }
        InkButton(
            "Restart the demo",
            onClick = onResetDemo,
            modifier = Modifier.fillMaxWidth().padding(16.dp),
        )
    }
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
                    friend.blocked -> "Blocked"
                    last == null -> "Say something weird"
                    else -> (if (last.senderId == ME) "You: " else "") + last.preview()
                },
                color = c.muted, fontSize = 13.sp, maxLines = 1, overflow = TextOverflow.Ellipsis,
            )
        }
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
            friend.name.split(" ").mapNotNull { it.firstOrNull() }.take(2).joinToString(""),
            color = c.onAccent, fontWeight = FontWeight.Black, fontSize = (size / 3).sp,
        )
    }
}

fun Message.preview(): String = when (kind) {
    MessageKind.STICKER -> "[sticker] $text"
    MessageKind.QUOTE -> "“$text”"
    MessageKind.REMIX -> "[remix] $text"
    else -> text
}.let { if (spicy) "🌶 spicy message" else it }
