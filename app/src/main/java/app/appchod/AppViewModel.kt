package app.appchod

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import app.appchod.age.AgeConfirmationStore
import app.appchod.age.AgeGate
import app.appchod.chat.ChatRepository
import app.appchod.chat.DemoChatRepository
import app.appchod.chat.MessageDraft
import app.appchod.chat.MessageKind
import app.appchod.packs.ContentPacks
import app.appchod.remix.RemixRequest
import app.appchod.remix.RemixResult
import app.appchod.remix.SafeRemixer
import app.appchod.remix.TemplateRemixEngine
import app.appchod.safety.SafetyFilter
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.time.LocalDate

class AppViewModel(app: Application) : AndroidViewModel(app) {

    val packs: ContentPacks = ContentPacks(
        app.assets.list("packs").orEmpty()
            .filter { it.endsWith(".json") }
            .map { name -> ContentPacks.parse(app.assets.open("packs/$name").bufferedReader().use { it.readText() }) },
    )

    val filter = SafetyFilter()
    val repository: ChatRepository = DemoChatRepository(packs, viewModelScope)
    private val remixer = SafeRemixer(TemplateRemixEngine(filter = filter), filter)
    private val ageStore = AgeConfirmationStore(app)

    /** null while loading, then whether the 18+ check has passed on this phone. */
    val ageConfirmed: StateFlow<Boolean?> = ageStore.confirmedOn
        .map { it != null }
        .stateIn(viewModelScope, SharingStarted.Eagerly, null)

    fun submitAge(year: Int?, month: Int?, day: Int?): AgeGate.Result {
        val today = LocalDate.now()
        val result = AgeGate.evaluate(year, month, day, today)
        if (result == AgeGate.Result.Adult) viewModelScope.launch { ageStore.confirm(today) }
        return result
    }

    fun resetDemo() = viewModelScope.launch { ageStore.clear() }

    suspend fun remix(request: RemixRequest): RemixResult = remixer.remix(request)

    /** Mad libs are assembled from reviewed words, but are still filtered before sending. */
    fun sendChecked(friendId: String, draft: MessageDraft, spicyActive: Boolean): Boolean {
        val needsCheck = draft.kind == MessageKind.MADLIB || draft.kind == MessageKind.REMIX
        if (needsCheck && !filter.check(draft.text, spicyActive).isAllowed) return false
        repository.send(friendId, draft)
        return true
    }
}
