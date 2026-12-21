package app.appchod.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.appchod.age.AgeGate

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun AgeGateScreen(onSubmit: (Int?, Int?, Int?) -> AgeGate.Result) {
    val c = Appchod.colors
    var day by rememberSaveable { mutableStateOf("") }
    var month by rememberSaveable { mutableStateOf("") }
    var year by rememberSaveable { mutableStateOf("") }
    var error by rememberSaveable { mutableStateOf<String?>(null) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(c.paper)
            .verticalScroll(rememberScrollState())
            .padding(24.dp),
        verticalArrangement = Arrangement.spacedBy(18.dp, Alignment.CenterVertically),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                "App",
                modifier = Modifier
                    .rotate(-3f)
                    .inked(c.yellow, c.ink, c.shadow, RoundedCornerShape(12.dp), 12.dp, 5.dp)
                    .padding(horizontal = 10.dp),
                color = c.onAccent, fontSize = 56.sp, fontWeight = FontWeight.Black,
            )
            Text("chod", color = c.pink, fontSize = 56.sp, fontWeight = FontWeight.Black)
        }
        Text(
            "The chat app where talking normally is banned. Say it with a sticker, a fake quote, a roast, a swear or a remix.",
            color = c.ink, fontSize = 17.sp, modifier = Modifier.widthIn(max = 420.dp),
        )
        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            listOf("plain texts", "“k”", "voice notes").forEach { Chip(it, banned = true) }
            listOf("stickers", "quotes", "insults", "swears", "emoji riddles", "mad libs", "remixes").forEach { Chip(it) }
        }

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 420.dp)
                .inked(c.card, c.ink, c.shadow)
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Label("Adults only")
            Text("What's your date of birth?", color = c.ink, fontSize = 20.sp, fontWeight = FontWeight.Black)
            Text(
                "Appchod is for people 18 and over. We only keep the fact that you passed this check, never your birth date.",
                color = c.muted, fontSize = 13.sp,
            )
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                DateField("Day", day, { day = it.take(2) }, Modifier.weight(1f))
                DateField("Month", month, { month = it.take(2) }, Modifier.weight(1f))
                DateField("Year", year, { year = it.take(4) }, Modifier.weight(1.4f))
            }
            error?.let { Text(it, color = c.pink, fontWeight = FontWeight.Bold) }
            InkButton(
                "Continue",
                onClick = {
                    error = when (onSubmit(year.toIntOrNull(), month.toIntOrNull(), day.toIntOrNull())) {
                        AgeGate.Result.Adult -> null
                        AgeGate.Result.TooYoung -> "Sorry, Appchod is only for adults (18+)."
                        AgeGate.Result.InvalidDate -> "That date doesn't look right. Check the day, month and year."
                    }
                },
                modifier = Modifier.fillMaxWidth(),
                background = c.pink,
                textColor = c.onAccent,
            )
        }
        Text(
            "Early preview: chats are simulated and nothing leaves your phone.",
            color = c.muted, fontSize = 12.sp,
        )
    }
}

@Composable
private fun DateField(label: String, value: String, onChange: (String) -> Unit, modifier: Modifier) {
    OutlinedTextField(
        value = value,
        onValueChange = { v -> onChange(v.filter(Char::isDigit)) },
        label = { Text(label) },
        singleLine = true,
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
        modifier = modifier,
    )
}

@Composable
private fun Chip(text: String, banned: Boolean = false) {
    val c = Appchod.colors
    Text(
        text,
        modifier = Modifier
            .background(if (banned) c.paper else c.card, RoundedCornerShape(50))
            .padding(horizontal = 10.dp, vertical = 3.dp),
        color = if (banned) c.muted else c.ink,
        fontSize = 12.sp,
        fontWeight = FontWeight.ExtraBold,
        textDecoration = if (banned) TextDecoration.LineThrough else null,
    )
}
