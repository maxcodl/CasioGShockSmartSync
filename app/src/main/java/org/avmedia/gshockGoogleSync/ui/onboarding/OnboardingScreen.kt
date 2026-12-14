@file:OptIn(androidx.compose.material3.ExperimentalMaterial3ExpressiveApi::class, androidx.compose.material3.ExperimentalMaterial3Api::class)

package org.avmedia.gshockGoogleSync.ui.onboarding

import android.content.Context
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.Notifications
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material3.Button
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearWavyProgressIndicator
import androidx.compose.material3.MaterialShapes
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.toShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import org.avmedia.gshockGoogleSync.ui.health.isImperialLocale
import org.avmedia.gshockGoogleSync.ui.profile.ProfilePrefs
import org.avmedia.gshockGoogleSync.utils.LocalDataStorage
import org.avmedia.gshockapi.model.ExerciseProfile
import kotlin.math.roundToInt

/** First-run state. The body profile waits here until a watch connects, then Health writes it to the watch. */
object OnboardingPrefs {
    private const val DONE = "OnboardingDone"
    private const val PENDING = "OnboardingPendingProfile"

    fun isDone(context: Context) = LocalDataStorage.get(context, DONE) == "true"

    /** [female] null = not chosen; [birth] year, month, day or null. */
    data class Pending(val profile: ExerciseProfile?, val female: Boolean?, val birth: Triple<Int, Int, Int>?)

    fun finish(context: Context, pending: Pending) {
        val p = pending.profile
        val sex = when (pending.female) { true -> 1; false -> 0; null -> -1 }
        val b = pending.birth
        LocalDataStorage.put(
            context, PENDING,
            listOf(p?.stepGoal ?: -1, p?.height ?: -1, p?.weight ?: -1, sex, b?.first ?: -1, b?.second ?: -1, b?.third ?: -1).joinToString(","),
        )
        LocalDataStorage.put(context, DONE, "true")
    }

    /** What onboarding chose that no watch has received yet, or null. */
    fun pending(context: Context): Pending? {
        val v = LocalDataStorage.get(context, PENDING, "")?.split(",")?.mapNotNull { it.toIntOrNull() } ?: return null
        if (v.size != 7) return null
        val profile = if (v[1] > 0 && v[2] > 0) ExerciseProfile(stepGoal = v[0], height = v[1], weight = v[2]) else null
        val female = when (v[3]) { 1 -> true; 0 -> false; else -> null }
        val birth = if (v[4] > 0) Triple(v[4], v[5], v[6]) else null
        return if (profile == null && female == null && birth == null) null else Pending(profile, female, birth)
    }

    fun clearPendingProfile(context: Context) = LocalDataStorage.put(context, PENDING, "")
}

private const val PAGES = 7
private val springy = spring<Float>(dampingRatio = 0.6f, stiffness = 300f)

/** Welcome, name and photo, body, step goal, permissions, done. Back goes to the previous page. */
@Composable
fun OnboardingScreen(onDone: () -> Unit) {
    val context = LocalContext.current
    LaunchedEffectOnce { ProfilePrefs.load(context) }
    val prefs = remember { context.getSharedPreferences("profile_units", Context.MODE_PRIVATE) }

    var page by rememberSaveable { mutableIntStateOf(0) }
    var forward by remember { mutableStateOf(true) }
    var name by rememberSaveable { mutableStateOf(ProfilePrefs.name) }
    var imperial by rememberSaveable { mutableStateOf(prefs.getBoolean("imperial", isImperialLocale())) }
    var height by rememberSaveable { mutableStateOf("") } // in the chosen unit
    var weight by rememberSaveable { mutableStateOf("") }
    var goal by rememberSaveable { mutableFloatStateOf(8000f) }
    var female by rememberSaveable { mutableStateOf<Boolean?>(null) }
    var birthMillis by rememberSaveable { mutableStateOf<Long?>(null) }
    var showDatePicker by remember { mutableStateOf(false) }
    val birth = birthMillis?.let {
        val d = java.time.Instant.ofEpochMilli(it).atZone(java.time.ZoneOffset.UTC).toLocalDate()
        Triple(d.year, d.monthValue, d.dayOfMonth)
    }

    val heightCm = height.toIntOrNull()?.let { if (imperial) (it * 2.54f).roundToInt() else it }?.takeIf { it in 50..250 }
    val weightKg = weight.toIntOrNull()?.let { if (imperial) (it / 2.20462f).roundToInt() else it }?.takeIf { it in 20..300 }

    fun go(to: Int) { forward = to > page; page = to.coerceIn(0, PAGES - 1) }
    fun finish() {
        if (name.isNotBlank()) ProfilePrefs.setName(context, name)
        prefs.edit().putBoolean("imperial", imperial).apply()
        val profile = if (heightCm != null && weightKg != null) ExerciseProfile(goal.roundToInt(), heightCm, weightKg) else null
        OnboardingPrefs.finish(context, OnboardingPrefs.Pending(profile, female, birth))
        onDone()
    }
    BackHandler(enabled = page > 0) { go(page - 1) }

    val progress by animateFloatAsState((page + 1f) / PAGES, springy, label = "progress")

    if (showDatePicker) {
        val state = androidx.compose.material3.rememberDatePickerState(
            initialSelectedDateMillis = birthMillis,
            selectableDates = object : androidx.compose.material3.SelectableDates {
                override fun isSelectableDate(utcTimeMillis: Long) = utcTimeMillis <= System.currentTimeMillis()
            },
        )
        androidx.compose.material3.DatePickerDialog(
            onDismissRequest = { showDatePicker = false },
            confirmButton = { TextButton(onClick = { birthMillis = state.selectedDateMillis; showDatePicker = false }) { Text("OK") } },
            dismissButton = { TextButton(onClick = { showDatePicker = false }) { Text("Cancel") } },
        ) { androidx.compose.material3.DatePicker(state) }
    }

    Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.surface) {
        Column(Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding().imePadding().padding(horizontal = 24.dp)) {
            Row(Modifier.fillMaxWidth().padding(top = 12.dp), verticalAlignment = Alignment.CenterVertically) {
                LinearWavyProgressIndicator(progress = { progress }, modifier = Modifier.weight(1f))
                if (page in 1 until PAGES - 1) TextButton(onClick = { go(PAGES - 1) }) { Text("Skip") }
            }

            AnimatedContent(
                targetState = page,
                modifier = Modifier.weight(1f).fillMaxWidth(),
                transitionSpec = {
                    val dir = if (forward) 1 else -1
                    (slideInHorizontally(spring(dampingRatio = 0.8f, stiffness = 380f)) { it / 3 * dir } + fadeIn(tween(220)) + scaleIn(springy, 0.92f))
                        .togetherWith(slideOutHorizontally(tween(200)) { -it / 4 * dir } + fadeOut(tween(160)))
                },
                label = "page",
            ) { p ->
                Column(
                    Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(vertical = 24.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(16.dp, Alignment.CenterVertically),
                ) {
                    when (p) {
                        0 -> Hero(Icons.Rounded.Star, MaterialShapes.Cookie12Sided.toShape(), "Welcome", "Your G-Shock, synced with your phone. Time, alarms, notifications and health, all on the phone, no account.")
                        1 -> {
                            AvatarPicker()
                            Title("What should we call you?", "Shown on your profile. It stays on this phone.")
                            OutlinedTextField(name, { name = it.take(30) }, label = { Text("Your name") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                        }
                        2 -> {
                            Hero(Icons.Rounded.Favorite, MaterialShapes.Clover4Leaf.toShape(), "About you", "The watch uses these for calories and heart rate zones.")
                            Text("Sex", style = MaterialTheme.typography.titleMedium, modifier = Modifier.fillMaxWidth())
                            SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth()) {
                                listOf(false to "Male", true to "Female").forEachIndexed { i, (f, label) ->
                                    SegmentedButton(selected = female == f, onClick = { female = f }, shape = SegmentedButtonDefaults.itemShape(i, 2)) { Text(label) }
                                }
                            }
                            Text("Birthday", style = MaterialTheme.typography.titleMedium, modifier = Modifier.fillMaxWidth())
                            FilledTonalButton(onClick = { showDatePicker = true }, modifier = Modifier.fillMaxWidth().height(56.dp)) {
                                Text(birth?.let { (y, m, d) -> java.time.LocalDate.of(y, m, d).format(java.time.format.DateTimeFormatter.ofLocalizedDate(java.time.format.FormatStyle.LONG)) } ?: "Choose your birthday")
                            }
                        }
                        3 -> {
                            Hero(Icons.Rounded.Person, MaterialShapes.Cookie9Sided.toShape(), "Your body", "Height and weight let the watch work out distance and calories.")
                            SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth()) {
                                listOf(false to "cm · kg", true to "in · lb").forEachIndexed { i, (imp, label) ->
                                    SegmentedButton(
                                        selected = imperial == imp,
                                        onClick = {
                                            if (imperial != imp) {
                                                height = height.toIntOrNull()?.let { if (imp) (it / 2.54f).roundToInt() else (it * 2.54f).roundToInt() }?.toString() ?: height
                                                weight = weight.toIntOrNull()?.let { if (imp) (it * 2.20462f).roundToInt() else (it / 2.20462f).roundToInt() }?.toString() ?: weight
                                                imperial = imp
                                            }
                                        },
                                        shape = SegmentedButtonDefaults.itemShape(i, 2),
                                    ) { Text(label) }
                                }
                            }
                            NumberField(height, { height = it }, if (imperial) "Height (in)" else "Height (cm)", height.isNotEmpty() && heightCm == null)
                            NumberField(weight, { weight = it }, if (imperial) "Weight (lb)" else "Weight (kg)", weight.isNotEmpty() && weightKg == null)
                        }
                        4 -> {
                            Hero(Icons.Rounded.Star, MaterialShapes.Sunny.toShape(), "Daily step goal", "The watch shows your progress towards it.")
                            val shown by animateFloatAsState(goal, springy, label = "goal")
                            Text("%,d steps".format((shown / 500).roundToInt() * 500), style = MaterialTheme.typography.displaySmall, fontWeight = FontWeight.Bold)
                            Slider(goal, { goal = (it / 500).roundToInt() * 500f }, valueRange = 2000f..30000f, modifier = Modifier.fillMaxWidth())
                        }
                        5 -> {
                            Hero(Icons.Rounded.Notifications, MaterialShapes.Cookie9Sided.toShape(), "A few permissions", "Next, Android asks for these. Each one has a job:")
                            Bullet(Icons.Rounded.Settings, "Nearby devices", "find and talk to the watch over Bluetooth")
                            Bullet(Icons.Rounded.Notifications, "Notifications", "send your phone's alerts to the watch")
                            Bullet(Icons.Rounded.Check, "No battery limit", "keep the watch connected in the background")
                        }
                        else -> Hero(Icons.Rounded.Check, MaterialShapes.Cookie12Sided.toShape(), if (name.isBlank()) "All set" else "All set, ${name.trim()}", "Next, add your watch. Keep it close to the phone; if it is lying still, pick it up to wake it.")
                    }
                }
            }

            Row(Modifier.fillMaxWidth().padding(bottom = 16.dp), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                if (page > 0) FilledTonalButton(onClick = { go(page - 1) }, modifier = Modifier.height(56.dp)) { Text("Back") }
                val bodyIncomplete = page == 3 && (height.isNotEmpty() && heightCm == null || weight.isNotEmpty() && weightKg == null)
                Button(
                    onClick = { if (page == PAGES - 1) finish() else go(page + 1) },
                    enabled = !bodyIncomplete,
                    modifier = Modifier.weight(1f).height(56.dp),
                ) {
                    Text(if (page == PAGES - 1) "Get started" else if (page == 0) "Let's go" else "Next")
                    Spacer(Modifier.width(8.dp))
                    Icon(Icons.AutoMirrored.Rounded.ArrowForward, contentDescription = null)
                }
            }
        }
    }
}

@Composable
private fun LaunchedEffectOnce(block: () -> Unit) = androidx.compose.runtime.LaunchedEffect(Unit) { block() }

/** A slowly turning expressive shape with an icon that pops in. */
@Composable
private fun Hero(icon: ImageVector, shape: Shape, title: String, body: String) {
    val turn by rememberInfiniteTransition(label = "turn").animateFloat(
        0f, 360f, infiniteRepeatable(tween(24000, easing = LinearEasing), RepeatMode.Restart), label = "turn",
    )
    var shown by remember { mutableStateOf(false) }
    androidx.compose.runtime.LaunchedEffect(Unit) { shown = true }
    val pop by animateFloatAsState(if (shown) 1f else 0.4f, springy, label = "pop")
    Box(Modifier.size(180.dp), contentAlignment = Alignment.Center) {
        Box(
            Modifier.size(180.dp).graphicsLayer { rotationZ = turn; scaleX = pop; scaleY = pop }
                .clip(shape).background(MaterialTheme.colorScheme.primaryContainer),
        )
        Icon(icon, contentDescription = null, tint = MaterialTheme.colorScheme.onPrimaryContainer,
            modifier = Modifier.size(72.dp).graphicsLayer { scaleX = pop; scaleY = pop })
    }
    Title(title, body)
}

@Composable
private fun Title(title: String, body: String) {
    Text(title, style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center)
    Text(body, style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onSurfaceVariant, textAlign = TextAlign.Center)
}

@Composable
private fun NumberField(value: String, onChange: (String) -> Unit, label: String, isError: Boolean) =
    OutlinedTextField(
        value, { onChange(it.filter(Char::isDigit).take(3)) },
        label = { Text(label) }, singleLine = true, isError = isError,
        supportingText = { if (isError) Text("That looks out of range") },
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
        modifier = Modifier.fillMaxWidth(),
    )

@Composable
private fun Bullet(icon: ImageVector, title: String, body: String) {
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.size(44.dp).clip(MaterialShapes.Cookie9Sided.toShape()).background(MaterialTheme.colorScheme.secondaryContainer), contentAlignment = Alignment.Center) {
            Icon(icon, contentDescription = null, tint = MaterialTheme.colorScheme.onSecondaryContainer, modifier = Modifier.size(22.dp))
        }
        Spacer(Modifier.width(14.dp))
        Column {
            Text(title, style = MaterialTheme.typography.titleMedium)
            Text(body, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

/** Tap to pick a profile photo; it is cropped and kept on the phone ([ProfilePrefs]). */
@Composable
private fun AvatarPicker() {
    val context = LocalContext.current
    val version = ProfilePrefs.avatarVersion
    val avatar = remember(version) { ProfilePrefs.avatar(context) }
    val picker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri != null) ProfilePrefs.saveAvatar(context, uri)
    }
    val pop by animateFloatAsState(if (avatar != null) 1f else 0.94f, springy, label = "avatar")
    Box(
        Modifier.size(150.dp).graphicsLayer { scaleX = pop; scaleY = pop }
            .clip(MaterialShapes.Cookie12Sided.toShape())
            .background(MaterialTheme.colorScheme.tertiaryContainer)
            .clickable { picker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) },
        contentAlignment = Alignment.Center,
    ) {
        if (avatar != null) Image(avatar.asImageBitmap(), contentDescription = "Profile photo", contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize())
        else Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Icon(Icons.Rounded.Person, contentDescription = null, tint = MaterialTheme.colorScheme.onTertiaryContainer, modifier = Modifier.size(56.dp))
            Text("Add photo", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onTertiaryContainer)
        }
    }
}
