package app.appchod

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import app.appchod.account.Homeserver
import app.appchod.account.MatrixAccountApi
import app.appchod.account.MatrixException
import app.appchod.account.Usernames
import app.appchod.age.AgeConfirmationStore
import app.appchod.age.AgeGate
import app.appchod.chat.AddFriendResult
import app.appchod.chat.ChatRepository
import app.appchod.chat.DemoChatRepository
import app.appchod.chat.MessageDraft
import app.appchod.chat.MessageKind
import app.appchod.matrix.MatrixChatRepository
import app.appchod.matrix.MatrixSession
import app.appchod.packs.ContentPacks
import app.appchod.remix.RemixRequest
import app.appchod.remix.RemixResult
import app.appchod.remix.SafeRemixer
import app.appchod.remix.TemplateRemixEngine
import app.appchod.safety.SafetyFilter
import app.appchod.ui.SignInForm
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import org.matrix.rustcomponents.sdk.Client
import java.time.LocalDate

class AppViewModel(app: Application) : AndroidViewModel(app) {

    val packs: ContentPacks = ContentPacks(
        app.assets.list("packs").orEmpty()
            .filter { it.endsWith(".json") }
            .map { name -> ContentPacks.parse(app.assets.open("packs/$name").bufferedReader().use { it.readText() }) },
    )

    val filter = SafetyFilter()
    private val remixer = SafeRemixer(TemplateRemixEngine(filter = filter), filter)
    private val ageStore = AgeConfirmationStore(app)
    private val session = MatrixSession(app)
    private var client: Client? = null

    sealed interface Mode {
        data object Loading : Mode
        data object SignedOut : Mode
        data class Demo(val repository: ChatRepository) : Mode
        data class SignedIn(val repository: ChatRepository) : Mode
    }

    private val _mode = MutableStateFlow<Mode>(Mode.Loading)
    val mode: StateFlow<Mode> = _mode.asStateFlow()

    /** null while loading, then whether the 18+ check has passed on this phone. */
    val ageConfirmed: StateFlow<Boolean?> = ageStore.confirmedOn
        .map { it != null }
        .stateIn(viewModelScope, SharingStarted.Eagerly, null)

    init {
        viewModelScope.launch {
            val restored = runCatching { session.restore() }.getOrNull()
            _mode.value = if (restored != null) signedIn(restored) else Mode.SignedOut
        }
    }

    fun submitAge(year: Int?, month: Int?, day: Int?): AgeGate.Result {
        val today = LocalDate.now()
        val result = AgeGate.evaluate(year, month, day, today)
        if (result == AgeGate.Result.Adult) viewModelScope.launch { ageStore.confirm(today) }
        return result
    }

    fun startDemo() {
        _mode.value = Mode.Demo(DemoChatRepository(packs, viewModelScope))
    }

    fun leaveDemo() {
        _mode.value = Mode.SignedOut
    }

    /** Signs in, or creates an account first when [SignInForm.inviteToken] is set. Returns an error to show, or null. */
    suspend fun signIn(form: SignInForm): String? {
        val server = runCatching { Homeserver.parse(form.server) }.getOrElse { return it.message ?: "Check the server address" }
        return try {
            if (form.inviteToken != null) {
                Usernames.problem(form.username)?.let { return it }
                MatrixAccountApi(server).register(form.username, form.password, form.inviteToken)
            }
            val c = session.signIn(server, form.username, form.password)
            _mode.value = signedIn(c)
            null
        } catch (e: MatrixException) {
            when (e.errcode) {
                "M_FORBIDDEN" -> "Wrong username or password."
                "M_USER_IN_USE" -> "That username is taken."
                "M_INVALID_USERNAME" -> "That username isn't allowed."
                "M_LIMIT_EXCEEDED" -> "Too many tries. Wait a minute and try again."
                "M_UNAUTHORIZED" -> "That invite code didn't work."
                "M_WEAK_PASSWORD" -> "Pick a longer password."
                else -> "The server said no (${e.errcode})."
            }
        } catch (e: IllegalArgumentException) {
            e.message
        } catch (e: Exception) {
            session.forget()
            "Couldn't sign in. Check the server address, your connection and your password."
        }
    }

    private fun signedIn(c: Client): Mode.SignedIn {
        client = c
        val repo = MatrixChatRepository(c, filter, viewModelScope).also { it.start() }
        return Mode.SignedIn(repo)
    }

    fun signOut() = viewModelScope.launch {
        val current = _mode.value
        _mode.value = Mode.Loading
        (current as? Mode.SignedIn)?.repository?.close()
        session.signOut(client)
        client?.destroy()
        client = null
        _mode.value = Mode.SignedOut
    }

    suspend fun deleteAccount(password: String): String? {
        val c = client ?: return "You're not signed in."
        return try {
            (_mode.value as? Mode.SignedIn)?.repository?.close()
            session.deleteAccount(c, password)
            c.destroy()
            client = null
            _mode.value = Mode.SignedOut
            null
        } catch (e: MatrixException) {
            // Put the repository back: the account still exists.
            _mode.value = signedIn(c)
            if (e.errcode == "M_FORBIDDEN") "Wrong password." else "The server said no (${e.errcode})."
        } catch (e: Exception) {
            _mode.value = signedIn(c)
            "Couldn't reach the server. Nothing was deleted."
        }
    }

    suspend fun addFriend(input: String): String? {
        val repo = (_mode.value as? Mode.SignedIn)?.repository ?: return "Sign in first."
        return when (val r = repo.addFriend(input)) {
            is AddFriendResult.Sent -> null
            is AddFriendResult.AlreadyFriends -> "You're already friends (or a request is waiting)."
            is AddFriendResult.Invalid -> r.why
        }
    }

    suspend fun remix(request: RemixRequest): RemixResult = remixer.remix(request)

    /** Mad libs are assembled from reviewed words, but are still filtered before sending. */
    fun sendChecked(repository: ChatRepository, friendId: String, draft: MessageDraft, spicyActive: Boolean): Boolean {
        val needsCheck = draft.kind == MessageKind.MADLIB || draft.kind == MessageKind.REMIX
        if (needsCheck && !filter.check(draft.text, spicyActive).isAllowed) return false
        repository.send(friendId, draft)
        return true
    }

    override fun onCleared() {
        (_mode.value as? Mode.SignedIn)?.repository?.close()
        (_mode.value as? Mode.Demo)?.repository?.close()
    }

    companion object {
        /**
         * Prefilled on the sign-in screen. Empty until the project runs a public server:
         * people type the address of the server their friends use.
         */
        const val DEFAULT_SERVER = ""
    }
}
