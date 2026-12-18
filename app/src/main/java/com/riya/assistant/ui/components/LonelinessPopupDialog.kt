package com.riya.assistant.ui.components

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.riya.assistant.core.storage.CharacterType
import com.riya.assistant.core.storage.LonelinessProfile

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun LonelinessPopupDialog(
    initial: LonelinessProfile,
    onDismiss: () -> Unit,
    onSave: (LonelinessProfile) -> Unit,
    onClearLocalData: (() -> Unit)? = null
) {
    var userName by remember { mutableStateOf(initial.userName) }
    var charName by remember { mutableStateOf(initial.characterName.ifBlank { "Vega" }) }
    var charType by remember { mutableStateOf(initial.characterType) }
    var ageText by remember { mutableStateOf(if (initial.age > 0) initial.age.toString() else "18") }
    var profession by remember { mutableStateOf(initial.profession) }
    var allowFlirting by remember { mutableStateOf(initial.allowFlirting) }
    var allowSexual by remember { mutableStateOf(initial.allowSexualContent) }
    var selectedLangs by remember { mutableStateOf(initial.languages.ifEmpty { setOf("English", "Telugu") }) }
    var errorMsg by remember { mutableStateOf<String?>(null) }

    val availableLanguages = listOf("English", "Telugu", "Hindi", "Tamil", "Kannada", "Malayalam")
    val parsedAge = ageText.toIntOrNull() ?: 0
    val isAdult = parsedAge >= 18
    val isRomantic = charType == CharacterType.GIRLFRIEND || charType == CharacterType.BOYFRIEND

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text("Loneliness Companion Setup", fontWeight = FontWeight.Bold)
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text(
                    "Local-only encrypted storage. AI reads only to reply—never stores or shares your data.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                OutlinedTextField(
                    value = userName,
                    onValueChange = { userName = it },
                    label = { Text("Your Name") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = charName,
                    onValueChange = { charName = it },
                    label = { Text("Character Name (e.g. Vega)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = ageText,
                    onValueChange = { if (it.length <= 3) ageText = it.filter(Char::isDigit) },
                    label = { Text("Age (13+)") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = profession,
                    onValueChange = { profession = it },
                    label = { Text("Your Profession") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )

                Text("Character Type", fontWeight = FontWeight.SemiBold)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    CharacterType.values().forEach { type ->
                        FilterChip(
                            selected = charType == type,
                            onClick = {
                                charType = type
                                if (type != CharacterType.GIRLFRIEND && type != CharacterType.BOYFRIEND) {
                                    allowFlirting = false
                                    allowSexual = false
                                }
                            },
                            label = { Text(type.label) }
                        )
                    }
                }

                if (isRomantic && isAdult) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Checkbox(checked = allowFlirting, onCheckedChange = { allowFlirting = it })
                        Text("Allow flirting (18+)")
                    }
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Checkbox(checked = allowSexual, onCheckedChange = { allowSexual = it })
                        Text("Allow sexual / adult content (18+)")
                    }
                } else if (isRomantic && parsedAge in 13..17) {
                    Text(
                        "Ages 13–17: Flirting & sexual content are locked for safety.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.error
                    )
                }

                Text("Languages (select one or more)", fontWeight = FontWeight.SemiBold)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    availableLanguages.forEach { lang ->
                        val picked = lang in selectedLangs
                        FilterChip(
                            selected = picked,
                            onClick = {
                                selectedLangs = if (picked && selectedLangs.size > 1) {
                                    selectedLangs - lang
                                } else {
                                    selectedLangs + lang
                                }
                            },
                            label = { Text(lang) }
                        )
                    }
                }

                if (onClearLocalData != null && initial.registered) {
                    TextButton(onClick = onClearLocalData) {
                        Text("Erase Local Companion Data", color = MaterialTheme.colorScheme.error)
                    }
                }

                errorMsg?.let {
                    Text(it, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
                }
            }
        },
        confirmButton = {
            Button(onClick = {
                when {
                    userName.isBlank() || charName.isBlank() ->
                        errorMsg = "Enter both your name and character name."
                    parsedAge < 13 ->
                        errorMsg = "Age must be 13 or older."
                    else -> onSave(
                        LonelinessProfile(
                            enabled = true,
                            registered = true,
                            userName = userName,
                            characterName = charName,
                            characterType = charType,
                            age = parsedAge,
                            allowFlirting = isAdult && isRomantic && allowFlirting,
                            allowSexualContent = isAdult && isRomantic && allowSexual,
                            languages = selectedLangs,
                            profession = profession
                        )
                    )
                }
            }) {
                Text("Save & Start")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}
```[cite: 435]

### 2. `app/src/main/java/com/riya/assistant/ui/screens/RiyaScreens.kt`
`RiyaScreens.kt` is 2,489 lines (~126.8 KB), so it is too large to paste inline cleanly in one message. You can grab the brace-balanced file directly from **`Vega-updated-code-only-fixed.zip`** (attached earlier)[cite: 451]—or if you want a separate `.kt` download instead of a ZIP, say so and I can export just `RiyaScreens.kt`.

* **Fix verified:** Brace balance is `0` across all 2,489 lines[cite: 445].
* **Before pushing:** Make sure `RiyaScreens_2.kt` isn't left in `app/src/main/java/com/riya/assistant/ui/screens/` (it duplicates composables from `RiyaScreens.kt`)[cite: 451, 452].
