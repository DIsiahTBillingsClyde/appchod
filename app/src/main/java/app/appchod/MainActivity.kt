package app.appchod

import android.os.Bundle
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import app.appchod.ui.AgeGateScreen
import app.appchod.ui.Appchod
import app.appchod.ui.AppchodTheme
import app.appchod.ui.ChatScreen
import app.appchod.ui.Composer
import app.appchod.ui.FriendsScreen

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            AppchodTheme {
                Box(Modifier.fillMaxSize().background(Appchod.colors.paper).windowInsetsPadding(WindowInsets.safeDrawing)) {
                    AppchodApp()
                }
            }
        }
    }
}

@Composable
private fun AppchodApp(vm: AppViewModel = viewModel()) {
    val context = LocalContext.current
    val notice: (String) -> Unit = { Toast.makeText(context, it, Toast.LENGTH_SHORT).show() }
    val ageConfirmed by vm.ageConfirmed.collectAsStateWithLifecycle()
    val friends by vm.repository.friends.collectAsStateWithLifecycle()
    val messages by vm.repository.messages.collectAsStateWithLifecycle()
    val typing by vm.repository.typing.collectAsStateWithLifecycle()
    var openChat by rememberSaveable { mutableStateOf<String?>(null) }

    when (ageConfirmed) {
        null -> Unit // Loading the stored age check; show nothing for a frame.
        false -> AgeGateScreen(onSubmit = vm::submitAge)
        true -> {
            val friend = friends.firstOrNull { it.id == openChat }
            if (friend == null) {
                FriendsScreen(friends, messages, onOpen = { openChat = it }, onResetDemo = { vm.resetDemo() })
            } else {
                BackHandler { openChat = null }
                ChatScreen(
                    friend = friend,
                    messages = messages[friend.id].orEmpty(),
                    typing = friend.id in typing,
                    onBack = { openChat = null },
                    onToggleSpicy = {
                        vm.repository.setMySpicy(friend.id, !friend.spicy.mine)
                        notice(
                            when {
                                friend.spicy.mine -> "Spicy mode is off for this chat."
                                friend.spicy.theirs -> "🌶 Spicy mode is on for both of you."
                                else -> "You turned spicy on. It starts when ${friend.name.substringBefore(' ')} turns it on too."
                            },
                        )
                    },
                    onToggleBlock = {
                        vm.repository.setBlocked(friend.id, !friend.blocked)
                        notice(if (friend.blocked) "Unblocked." else "Blocked. They can't message you.")
                    },
                    onReport = { ids, note ->
                        vm.repository.report(friend.id, ids, note)
                        notice("Report saved. In this preview it stays on your phone.")
                    },
                    composer = {
                        Composer(
                            packs = vm.packs,
                            spicyActive = friend.spicy.active,
                            onSend = { draft -> vm.sendChecked(friend.id, draft, friend.spicy.active) },
                            onRemix = vm::remix,
                            onNotice = notice,
                        )
                    },
                )
            }
        }
    }
}
