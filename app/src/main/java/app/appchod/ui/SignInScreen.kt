package app.appchod.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.text.input.InputTransformation
import androidx.compose.foundation.text.input.clearText
import androidx.compose.foundation.text.input.maxLengthTrim
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.material3.OutlinedSecureTextField
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.appchod.account.MatrixAccountApi
import app.appchod.account.Usernames
import kotlinx.coroutines.launch

/** What the sign-in form hands to the view model. */
data class SignInForm(
    val server: String,
    val username: String,
    val password: String,
    /** Non-null when creating an account. */
    val inviteToken: String?,
)

@Composable
fun SignInScreen(
    defaultServer: String,
    onSubmit: suspend (SignInForm) -> String?,
    onTryDemo: () -> Unit,
) {
    val c = Appchod.colors
    val scope = rememberCoroutineScope()
    var creating by rememberSaveable { mutableStateOf(false) }
    var server by rememberSaveable { mutableStateOf(defaultServer) }
    var username by rememberSaveable { mutableStateOf("") }
    // Passwords are deliberately not saved across configuration changes.
    val passwordState = rememberTextFieldState()
    val password = passwordState.text.toString()
    var invite by rememberSaveable { mutableStateOf("") }
    var busy by rememberSaveable { mutableStateOf(false) }
    var error by rememberSaveable { mutableStateOf<String?>(null) }

    val usernameProblem = if (creating && username.isNotEmpty()) Usernames.problem(username) else null
    val ready = !busy && server.isNotBlank() && username.isNotBlank() &&
        password.length >= (if (creating) MatrixAccountApi.MIN_PASSWORD_LENGTH else 1) &&
        (!creating || (invite.isNotBlank() && usernameProblem == null))

    Column(
        Modifier.fillMaxSize().background(c.paper).verticalScroll(rememberScrollState()).padding(20.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Text("Appchod", color = c.ink, fontSize = 34.sp, fontWeight = FontWeight.Black)
        Text(
            if (creating) "Make an account. You need an invite code from whoever runs your server. No email or phone number needed."
            else "Sign in to chat with your real friends.",
            color = c.muted,
        )
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            InkButton("Sign in", onClick = { creating = false; error = null }, background = if (!creating) c.yellow else c.card, textColor = if (!creating) c.onAccent else c.ink)
            InkButton("New account", onClick = { creating = true; error = null }, background = if (creating) c.yellow else c.card, textColor = if (creating) c.onAccent else c.ink)
        }
        OutlinedTextField(
            server, { server = it.trim() }, label = { Text("Server") }, singleLine = true,
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Uri, imeAction = ImeAction.Next),
            modifier = Modifier.fillMaxWidth(),
        )
        OutlinedTextField(
            username, { username = it.trim().lowercase().take(32) }, label = { Text("Username") }, singleLine = true,
            isError = usernameProblem != null,
            supportingText = usernameProblem?.let { { Text(it) } },
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Ascii, autoCorrectEnabled = false, imeAction = ImeAction.Next),
            modifier = Modifier.fillMaxWidth(),
        )
        OutlinedSecureTextField(
            state = passwordState, label = { Text("Password") },
            inputTransformation = InputTransformation.maxLengthTrim(256),
            supportingText = if (creating) { { Text("At least ${MatrixAccountApi.MIN_PASSWORD_LENGTH} characters. A short sentence works well.") } } else null,
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password, imeAction = if (creating) ImeAction.Next else ImeAction.Done),
            modifier = Modifier.fillMaxWidth(),
        )
        if (creating) {
            OutlinedTextField(
                invite, { invite = it.trim().take(64) }, label = { Text("Invite code") }, singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Ascii, autoCorrectEnabled = false, imeAction = ImeAction.Done),
                modifier = Modifier.fillMaxWidth(),
            )
            Text(
                "By creating an account you confirm you're 18 or older and agree to the Terms of Use and Community Guidelines.",
                color = c.muted, fontSize = 12.sp,
            )
        }
        error?.let { Text(it, color = c.pink, fontWeight = FontWeight.Bold) }
        InkButton(
            when {
                busy -> "Working…"
                creating -> "Create account"
                else -> "Sign in"
            },
            enabled = ready,
            background = c.yellow, textColor = c.onAccent,
            modifier = Modifier.fillMaxWidth(),
            onClick = {
                busy = true
                error = null
                scope.launch {
                    error = onSubmit(SignInForm(server, username, password, if (creating) invite else null))
                    busy = false
                    if (error == null) passwordState.clearText()
                }
            },
        )
        InkButton("Just look around (demo with pretend friends)", onClick = onTryDemo, modifier = Modifier.fillMaxWidth())
    }
}
