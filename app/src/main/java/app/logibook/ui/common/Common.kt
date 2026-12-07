package app.logibook.ui.common

import android.content.Context
import android.content.pm.PackageManager
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import app.logibook.voice.SpeechEngine
import app.logibook.voice.VoiceState
import java.util.concurrent.ConcurrentHashMap

/** The big round mic: pulses while recording, spins while transcribing. */
@Composable
fun BigMicButton(state: VoiceState, onClick: () -> Unit, size: Dp = 148.dp, label: String = "Start voice input") {
    val recording = state is VoiceState.Recording
    val level = (state as? VoiceState.Recording)?.level ?: 0f
    val pulse by rememberInfiniteTransition(label = "pulse").animateFloat(
        initialValue = 1f, targetValue = 1.12f,
        animationSpec = infiniteRepeatable(tween(900), RepeatMode.Reverse), label = "pulse",
    )
    val loud by animateFloatAsState(1f + level * 0.25f, label = "level")
    val primary = MaterialTheme.colorScheme.primary
    Box(contentAlignment = Alignment.Center, modifier = Modifier.size(size * 1.35f)) {
        Box(
            Modifier.size(size).scale(if (recording) pulse * loud else 1.07f).clip(CircleShape)
                .background(primary.copy(alpha = if (recording) 0.22f else 0.12f))
        )
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier.size(size).clip(CircleShape)
                .background(if (recording) MaterialTheme.colorScheme.error else primary)
                .clickable(onClick = onClick)
                .semantics { contentDescription = if (recording) "Stop recording" else label },
        ) {
            when (state) {
                VoiceState.Transcribing -> CircularProgressIndicator(
                    color = MaterialTheme.colorScheme.onPrimary, modifier = Modifier.size(size * 0.38f),
                )
                else -> Icon(
                    if (recording) Icons.Rounded.Stop else Icons.Rounded.Mic, null,
                    tint = MaterialTheme.colorScheme.onPrimary, modifier = Modifier.size(size * 0.4f),
                )
            }
        }
    }
}

@Composable
fun VoiceStatus(state: VoiceState, idleHint: String, modifier: Modifier = Modifier) {
    val text = when (state) {
        VoiceState.Idle -> idleHint
        is VoiceState.Recording -> listOfNotNull(
            state.note,
            state.partial.ifBlank { null }?.let { "“$it”" } ?: "Listening · ${state.engine.label} · tap to stop",
        ).joinToString("\n")
        VoiceState.Transcribing -> "Transcribing on this phone…"
        is VoiceState.Error -> state.message
    }
    Column(modifier, horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
        Text(
            text,
            style = MaterialTheme.typography.bodyMedium,
            textAlign = TextAlign.Center,
            color = if (state is VoiceState.Error) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

fun formatDuration(ms: Long): String {
    val minutes = ms / 60_000
    val h = minutes / 60
    val m = minutes % 60
    return when {
        h > 0 -> "${h}h ${m}m"
        m > 0 -> "${m}m"
        ms > 0 -> "<1m"
        else -> "0m"
    }
}

/** Turns a package name into something readable when the app's real name is unknown. */
object AppNames {
    private val GENERIC = setOf(
        "com", "org", "net", "in", "co", "io", "android", "app", "apps", "mobile", "client",
        "google", "gms", "prod", "release", "lite", "free", "pro",
    )

    /** "com.linkedin.android" -> "Linkedin", "com.google.android.youtube" -> "Youtube". */
    fun fromPackage(pkg: String): String {
        val part = pkg.split('.').firstOrNull { it.lowercase() !in GENERIC && it.isNotBlank() } ?: pkg.substringAfterLast('.')
        return part.replaceFirstChar { it.uppercase() }
    }
}

/**
 * App names for package names. Tries Android (including uninstalled apps whose files the phone
 * keeps), then names remembered from earlier lookups, so uninstalled apps keep their name in the
 * history, and finally a tidied package name.
 */
class LabelResolver(private val context: Context) {
    private val cache = ConcurrentHashMap<String, String>()
    private val remembered = context.getSharedPreferences("app_labels", Context.MODE_PRIVATE)

    fun label(pkg: String): String = cache.getOrPut(pkg) {
        val live = try {
            val pm = context.packageManager
            val flags = PackageManager.MATCH_UNINSTALLED_PACKAGES
            val info = if (android.os.Build.VERSION.SDK_INT >= 33) {
                pm.getApplicationInfo(pkg, PackageManager.ApplicationInfoFlags.of(flags.toLong()))
            } else {
                @Suppress("DEPRECATION") pm.getApplicationInfo(pkg, flags)
            }
            pm.getApplicationLabel(info).toString().takeIf { it.isNotBlank() && it != pkg }
        } catch (_: PackageManager.NameNotFoundException) {
            null
        }
        if (live != null) {
            if (remembered.getString(pkg, null) != live) remembered.edit().putString(pkg, live).apply()
            live
        } else {
            remembered.getString(pkg, null) ?: AppNames.fromPackage(pkg)
        }
    }
}

@Composable
fun rememberLabelResolver(): LabelResolver {
    val context = LocalContext.current.applicationContext
    return remember(context) { LabelResolver(context) }
}
