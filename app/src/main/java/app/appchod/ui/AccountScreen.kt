package app.appchod.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.material3.OutlinedSecureTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.appchod.matrix.FriendLinks
import kotlinx.coroutines.launch

@Composable
fun AccountScreen(
    userId: String,
    onBack: () -> Unit,
    onShareLink: () -> Unit,
    onSignOut: () -> Unit,
    onDeleteAccount: suspend (password: String) -> String?,
) {
    val c = Appchod.colors
    var confirmSignOut by remember { mutableStateOf(false) }
    var deleting by remember { mutableStateOf(false) }

    Column(Modifier.fillMaxSize().background(c.paper)) {
        Row(Modifier.fillMaxWidth().background(c.card).padding(8.dp), verticalAlignment = Alignment.CenterVertically) {
            Text("←", fontSize = 24.sp, color = c.ink, modifier = Modifier.clickable(role = Role.Button, onClickLabel = "Back", onClick = onBack).padding(8.dp))
            Text("You", color = c.ink, fontWeight = FontWeight.Black, fontSize = 20.sp)
        }
        Column(
            Modifier.verticalScroll(rememberScrollState()).padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Column(Modifier.fillMaxWidth().inked(c.card, c.ink, c.shadow).padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text("Your username", color = c.muted, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                Text(userId, color = c.ink, fontSize = 18.sp, fontWeight = FontWeight.Black)
                Text(FriendLinks.shareLink(userId), color = c.muted, fontSize = 12.sp)
            }
            InkButton("Share my invite link", onClick = onShareLink, background = c.yellow, textColor = c.onAccent, modifier = Modifier.fillMaxWidth())
            Text(
                "Anyone with your link or username can send you a friend request. You choose who to accept, and you can block anyone.",
                color = c.muted, fontSize = 13.sp,
            )
            InkButton("Sign out of this phone", onClick = { confirmSignOut = true }, modifier = Modifier.fillMaxWidth())
            InkButton("Delete my account", onClick = { deleting = true }, background = c.pink, textColor = c.onAccent, modifier = Modifier.fillMaxWidth())
        }
    }

    if (confirmSignOut) {
        AlertDialog(
            onDismissRequest = { confirmSignOut = false },
            title = { Text("Sign out?") },
            text = { Text("This phone forgets your account, chats and encryption keys. Messages sent before you sign in again on a new phone can't be read there.") },
            confirmButton = { TextButton(onClick = { confirmSignOut = false; onSignOut() }) { Text("Sign out") } },
            dismissButton = { TextButton(onClick = { confirmSignOut = false }) { Text("Cancel") } },
            shape = RoundedCornerShape(16.dp),
        )
    }
    if (deleting) DeleteAccountDialog(onDismiss = { deleting = false }, onDelete = onDeleteAccount)
}

@Composable
private fun DeleteAccountDialog(onDismiss: () -> Unit, onDelete: suspend (String) -> String?) {
    val scope = rememberCoroutineScope()
    val passwordState = rememberTextFieldState()
    val password = passwordState.text.toString()
    var busy by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }
    AlertDialog(
        onDismissRequest = { if (!busy) onDismiss() },
        title = { Text("Delete your account for good?") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text("Your account is closed and everything you sent is erased from the server. Nobody can use your username again. This can't be undone.")
                OutlinedSecureTextField(
                    state = passwordState, label = { Text("Password") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                )
                error?.let { Text(it, color = Appchod.colors.pink) }
            }
        },
        confirmButton = {
            TextButton(enabled = !busy && password.isNotEmpty(), onClick = {
                busy = true
                scope.launch { error = onDelete(password); busy = false }
            }) { Text(if (busy) "Deleting…" else "Delete forever") }
        },
        dismissButton = { TextButton(enabled = !busy, onClick = onDismiss) { Text("Cancel") } },
        shape = RoundedCornerShape(16.dp),
    )
}
