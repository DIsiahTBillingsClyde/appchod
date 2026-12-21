package app.appchod

import android.content.Intent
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
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import app.appchod.chat.ChatRepository
import app.appchod.matrix.FriendLinks
import app.appchod.ui.AccountScreen
import app.appchod.ui.AgeGateScreen
import app.appchod.ui.Appchod
import app.appchod.ui.AppchodTheme
import app.appchod.ui.ChatScreen
import app.appchod.ui.Composer
import app.appchod.ui.FriendsScreen
import app.appchod.ui.SignInScreen
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.launch

class MainActivity : ComponentActivity() {

    /** A friend link the app was opened with (appchod://add/@user:server), waiting to be shown. */
    private val pendingAdd = MutableStateFlow<String?>(null)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        if (savedInstanceState == null) takeLink(intent)
        setContent {
            AppchodTheme {
                Box(Modifier.fillMaxSize().background(Appchod.colors.paper).windowInsetsPadding(WindowInsets.safeDrawing)) {
                    val pending by pendingAdd.collectAsStateWithLifecycle()
                    AppchodApp(pending, onPendingShown = { pendingAdd.value = null })
                }
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        takeLink(intent)
    }

    private fun takeLink(intent: Intent?) {
        val link = intent?.takeIf { it.action == Intent.ACTION_VIEW }?.dataString ?: return
        // Only prefills the add-friend box: nothing is sent until the person taps Send.
        if (link.startsWith("appchod://add/")) pendingAdd.value = link.take(300)
    }
}

@Composable
private fun AppchodApp(pendingAdd: String?, onPendingShown: () -> Unit, vm: AppViewModel = viewModel()) {
    val context = LocalContext.current
    val notice: (String) -> Unit = { Toast.makeText(context, it, Toast.LENGTH_SHORT).show() }
    val ageConfirmed by vm.ageConfirmed.collectAsStateWithLifecycle()
    val mode by vm.mode.collectAsStateWithLifecycle()

    when (ageConfirmed) {
        null -> Unit // Loading the stored age check; show nothing for a frame.
        false -> AgeGateScreen(onSubmit = vm::submitAge)
        true -> when (val m = mode) {
            AppViewModel.Mode.Loading -> Unit
            AppViewModel.Mode.SignedOut -> SignInScreen(
                defaultServer = AppViewModel.DEFAULT_SERVER,
                onSubmit = vm::signIn,
                onTryDemo = vm::startDemo,
            )
            is AppViewModel.Mode.Demo -> Chats(vm, m.repository, demo = true, pendingAdd = null, onPendingShown = {}, notice = notice)
            is AppViewModel.Mode.SignedIn -> Chats(vm, m.repository, demo = false, pendingAdd, onPendingShown, notice)
        }
    }
}

@Composable
private fun Chats(
    vm: AppViewModel,
    repository: ChatRepository,
    demo: Boolean,
    pendingAdd: String?,
    onPendingShown: () -> Unit,
    notice: (String) -> Unit,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val friends by repository.friends.collectAsStateWithLifecycle()
    val messages by repository.messages.collectAsStateWithLifecycle()
    val typing by repository.typing.collectAsStateWithLifecycle()
    var openChat by rememberSaveable { mutableStateOf<String?>(null) }
    var showAccount by rememberSaveable { mutableStateOf(false) }

    LaunchedEffect(repository) { repository.notices.collect { notice(it) } }

    val shareLink: () -> Unit = {
        repository.myUserId?.let { me ->
            val send = Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT, FriendLinks.shareText(me))
            context.startActivity(Intent.createChooser(send, "Share your Appchod link"))
        }
    }

    val me = repository.myUserId
    val friend = friends.firstOrNull { it.id == openChat }
    when {
        showAccount && me != null -> {
            BackHandler { showAccount = false }
            AccountScreen(
                userId = me,
                onBack = { showAccount = false },
                onShareLink = shareLink,
                onSignOut = { vm.signOut() },
                onDeleteAccount = vm::deleteAccount,
            )
        }
        friend == null -> FriendsScreen(
            friends = friends,
            messages = messages,
            demo = demo,
            onOpen = { openChat = it },
            onLeaveDemo = vm::leaveDemo,
            onAddFriend = vm::addFriend,
            onOpenAccount = { showAccount = true },
            onShareLink = shareLink,
            pendingAdd = pendingAdd,
            onPendingAddShown = onPendingShown,
        )
        else -> {
            BackHandler { openChat = null }
            val first = friend.name.substringBefore(' ')
            ChatScreen(
                friend = friend,
                messages = messages[friend.id].orEmpty(),
                typing = friend.id in typing,
                onBack = { openChat = null },
                onToggleSpicy = {
                    repository.setMySpicy(friend.id, !friend.spicy.mine)
                    notice(
                        when {
                            friend.spicy.mine -> "Spicy mode is off for this chat."
                            friend.spicy.theirs -> "🌶 Spicy mode is on for both of you."
                            else -> "You turned spicy on. It starts when $first turns it on too."
                        },
                    )
                },
                onToggleBlock = {
                    repository.setBlocked(friend.id, !friend.blocked)
                    notice(if (friend.blocked) "Unblocked." else "Blocked. They can't message you.")
                },
                onReport = { ids, note ->
                    scope.launch {
                        val receipt = repository.report(friend.id, ids, note)
                        notice(
                            when {
                                receipt.submittedLocally -> "Report saved. In the demo it stays on your phone."
                                receipt.messageCount > 0 || note.isNotBlank() -> "Report sent to your server's moderators."
                                else -> "Report not sent."
                            },
                        )
                    }
                },
                onAnswerRequest = { accept ->
                    repository.answerRequest(friend.id, accept)
                    if (!accept) openChat = null
                },
                composer = {
                    Composer(
                        packs = vm.packs,
                        spicyActive = friend.spicy.active,
                        onSend = { draft -> vm.sendChecked(repository, friend.id, draft, friend.spicy.active) },
                        onRemix = vm::remix,
                        onNotice = notice,
                    )
                },
            )
        }
    }
}
