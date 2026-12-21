package app.appchod.age

import android.content.Context
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import java.time.LocalDate

private val Context.ageStore by preferencesDataStore(name = "age_gate")
private val CONFIRMED_ON = longPreferencesKey("adult_confirmed_on_epoch_day")

/** Stores only the day the 18+ check passed. Never the date of birth. */
class AgeConfirmationStore(private val context: Context) {

    val confirmedOn: Flow<LocalDate?> = context.ageStore.data.map { prefs ->
        prefs[CONFIRMED_ON]?.let(LocalDate::ofEpochDay)
    }

    suspend fun confirm(today: LocalDate) {
        context.ageStore.edit { it[CONFIRMED_ON] = today.toEpochDay() }
    }

    suspend fun clear() {
        context.ageStore.edit { it.remove(CONFIRMED_ON) }
    }
}
