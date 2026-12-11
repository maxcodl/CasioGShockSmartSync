package org.avmedia.gshockGoogleSync.ui.health

import AppTextLarge
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import org.avmedia.gshockGoogleSync.ui.common.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import kotlinx.coroutines.launch
import org.avmedia.gshockGoogleSync.R
import org.avmedia.gshockGoogleSync.ui.common.AppButton
import org.avmedia.gshockapi.model.ExerciseProfile
import java.util.Locale
import kotlin.math.roundToInt

/**
 * A modal dialog that lets the user view and edit their exercise profile
 * (step goal, height, weight). Triggered by a "Profile" button on the health screen.
 */
@Composable
fun ProfileDialog(
    onDismiss: () -> Unit,
    healthViewModel: HealthViewModel = hiltViewModel()
) {
    val state by healthViewModel.state.collectAsState()
    var isLoading by remember { mutableStateOf(false) }
    var isSaving by remember { mutableStateOf(false) }
    var profileStepGoalText by remember { mutableStateOf("") }
    var profileHeightText by remember { mutableStateOf("") }
    var profileWeightText by remember { mutableStateOf("") }
    var profileError by remember { mutableStateOf<String?>(null) }
    // The field values as last read from the watch; Save is enabled only once they differ.
    var loadedProfileTexts by remember { mutableStateOf<Triple<String, String, String>?>(null) }
    val isModified = loadedProfileTexts != null &&
        Triple(profileStepGoalText, profileHeightText, profileWeightText) != loadedProfileTexts
    val scope = rememberCoroutineScope()
    val prefs = androidx.compose.ui.platform.LocalContext.current.getSharedPreferences("profile_units", android.content.Context.MODE_PRIVATE)
    // Units are the person's choice; the phone region only gives the first default.
    var imperialLocale by remember { mutableStateOf(prefs.getBoolean("imperial", isImperialLocale())) }
    // The Move watches keep the profile in another layout that is not decoded yet: read only, no save.
    val profileReadable = remember { !org.avmedia.gshockapi.WatchInfo.isMoveFamily(org.avmedia.gshockapi.WatchInfo.name) }

    LaunchedEffect(state.stepGoal, state.height, state.weight) {
        isLoading = true
        val profile = if (profileReadable) healthViewModel.readExerciseProfile() else null
        val goal = profile?.stepGoal ?: state.stepGoal
        val heightCm = profile?.height ?: state.height
        val weightKg = profile?.weight ?: state.weight
        // Out-of-range values mean the bytes were not understood: leave the field empty, never show nonsense.
        profileStepGoalText = goal.takeIf { it in 1000..30000 }?.toString() ?: ""
        profileHeightText = heightCm.takeIf { it in 50..250 }?.let { cmText(it, imperialLocale) } ?: ""
        profileWeightText = weightKg.takeIf { it in 20..300 }?.let { kgText(it, imperialLocale) } ?: ""
        loadedProfileTexts = Triple(profileStepGoalText, profileHeightText, profileWeightText)
        isLoading = false
    }

    val labelHeight = if (imperialLocale) "Height (in)" else "Height (cm)"
    val labelWeight = if (imperialLocale) "Weight (lb)" else "Weight (kg)"
    val switchUnits = {
        val toImperial = !imperialLocale
        val h = { t: String -> t.toIntOrNull()?.let { cmText(if (toImperial) it else (it * 2.54f).roundToInt(), toImperial) } ?: t }
        val w = { t: String -> t.toIntOrNull()?.let { kgText(if (toImperial) it else (it / 2.20462f).roundToInt(), toImperial) } ?: t }
        profileHeightText = h(profileHeightText)
        profileWeightText = w(profileWeightText)
        loadedProfileTexts = loadedProfileTexts?.let { Triple(it.first, h(it.second), w(it.third)) }
        imperialLocale = toImperial
        prefs.edit().putBoolean("imperial", toImperial).apply()
    }

    Dialog(onDismissRequest = onDismiss) {
        Surface(
            shape = RoundedCornerShape(20.dp),
            color = MaterialTheme.colorScheme.surface,
            tonalElevation = 6.dp,
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(24.dp)
            ) {
                // Header row with title + optional loading indicator
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    AppTextLarge(
                        text = stringResource(id = R.string.exercise_profile),
                        modifier = Modifier.weight(1f)
                    )
                    if (isLoading || isSaving) {
                        CircularProgressIndicator(
                            modifier = Modifier.padding(start = 8.dp),
                            strokeWidth = 2.dp
                        )
                    }
                }

                Spacer(modifier = Modifier.height(4.dp))

                Text(
                    text = "Set step goal, height, and weight for your watch.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                Spacer(modifier = Modifier.height(16.dp))

                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    OutlinedTextField(
                        value = profileStepGoalText,
                        onValueChange = { profileStepGoalText = it; profileError = null },
                        label = { Text(stringResource(id = R.string.step_goal)) },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        isError = profileError != null && profileStepGoalText.toIntOrNull() == null,
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        OutlinedTextField(
                            value = profileHeightText,
                            onValueChange = { profileHeightText = it; profileError = null },
                            label = { Text(labelHeight) },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            isError = profileError != null && profileHeightText.toIntOrNull() == null,
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )

                        OutlinedTextField(
                            value = profileWeightText,
                            onValueChange = { profileWeightText = it; profileError = null },
                            label = { Text(labelWeight) },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            isError = profileError != null && profileWeightText.toIntOrNull() == null,
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                    }

                    TextButton(onClick = switchUnits) {
                        Text(if (imperialLocale) "Use cm and kg" else "Use inches and pounds")
                    }

                    if (!profileReadable) {
                        Text(
                            text = "This watch keeps these values in a format the app cannot read yet. Set them on the watch.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }

                    if (profileError != null) {
                        Text(
                            text = profileError ?: "",
                            color = MaterialTheme.colorScheme.error,
                            style = MaterialTheme.typography.bodySmall
                        )
                    }
                }

                Spacer(modifier = Modifier.height(20.dp))

                // Action buttons row
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    TextButton(
                        onClick = onDismiss,
                        modifier = Modifier.weight(1f)
                    ) {
                        Text(text = "Cancel")
                    }

                    AppButton(
                        text = stringResource(id = R.string.save),
                        enabled = profileReadable && isModified && !isSaving,
                        onClick = {
                            val parsedStepGoal = profileStepGoalText.toIntOrNull()
                            val parsedHeight = profileHeightText.toIntOrNull()
                            val parsedWeight = profileWeightText.toIntOrNull()

                            when {
                                parsedStepGoal == null ->
                                    profileError = "Step goal must be a number."
                                parsedHeight == null ->
                                    profileError = "Height must be a number."
                                parsedWeight == null ->
                                    profileError = "Weight must be a number."
                                parsedStepGoal !in 1000..30000 ->
                                    profileError = "Step goal must be between 1000 and 30000."
                                parsedHeight !in if (imperialLocale) 20..120 else 50..250 ->
                                    profileError = if (imperialLocale) "Height must be between 20 and 120 in." else "Height must be between 50 and 250 cm."
                                parsedWeight !in if (imperialLocale) 44..660 else 20..300 ->
                                    profileError = if (imperialLocale) "Weight must be between 44 and 660 lb." else "Weight must be between 20 and 300 kg."
                                else -> {
                                    val metricHeight = if (imperialLocale) (parsedHeight * 2.54f).roundToInt() else parsedHeight
                                    val metricWeight = if (imperialLocale) (parsedWeight / 2.20462f).roundToInt() else parsedWeight

                                    isSaving = true
                                    scope.launch {
                                        val saved = healthViewModel.saveExerciseProfile(
                                            ExerciseProfile(
                                                stepGoal = parsedStepGoal,
                                                height = metricHeight,
                                                weight = metricWeight
                                            )
                                        )
                                        isSaving = false
                                        if (saved) {
                                            profileError = null
                                            onDismiss()
                                        } else {
                                            profileError = "Unable to save exercise profile to watch."
                                        }
                                    }
                                }
                            }
                        },
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        }
    }
}

internal fun cmText(cm: Int, imperial: Boolean) = (if (imperial) (cm / 2.54f).roundToInt() else cm).toString()

internal fun kgText(kg: Int, imperial: Boolean) = (if (imperial) (kg * 2.20462f).roundToInt() else kg).toString()

internal fun isImperialLocale(): Boolean {
    val country = Locale.getDefault().country.uppercase(Locale.US)
    return country in setOf("US", "LR", "MM", "CA")
}
