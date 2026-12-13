package com.example.ui.effect

import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.util.concurrent.ConcurrentHashMap

/**
 * Effect UI (ui.effect.website) inspired Component-Centric Architecture for Jetpack Compose:
 *
 * 1. EffectQueryCache: Thread-safe TTL + in-flight request deduplication so tab switches and
 *    repeated queries return in 0ms without duplicate network calls.
 * 2. EffectStore<Model, Msg>: Self-contained Elm-style component state container whose updates
 *    recompose ONLY the component observing that slice (never the whole app tree).
 * 3. Headless-accessible EffectSurface / EffectDeckCard primitives: Crisp 1dp hairline borders,
 *    zero blur/overdraw waste, 48dp touch targets, merged TalkBack semantics.
 */
object EffectQueryCache {
    private data class Entry(val value: Any?, val expiresAtMs: Long)

    private val entries = ConcurrentHashMap<String, Entry>()
    private val inFlight = ConcurrentHashMap<String, CompletableDeferred<Any?>>()

    @Suppress("UNCHECKED_CAST")
    suspend fun <T> getOrFetch(
        key: String,
        ttlMs: Long = 180_000L,
        forceRefresh: Boolean = false,
        fetcher: suspend () -> T,
    ): T {
        val now = System.currentTimeMillis()
        if (!forceRefresh) {
            val cached = entries[key]
            if (cached != null && cached.expiresAtMs > now) {
                return cached.value as T
            }
        }

        // Deduplicate concurrent identical requests across tabs/screens
        val existing = inFlight[key]
        if (existing != null && !forceRefresh) {
            return existing.await() as T
        }

        val deferred = CompletableDeferred<Any?>()
        val winner = inFlight.putIfAbsent(key, deferred)
        if (winner != null && !forceRefresh) {
            return winner.await() as T
        }

        return try {
            val fresh = withContext(Dispatchers.IO) { fetcher() }
            entries[key] = Entry(fresh, System.currentTimeMillis() + ttlMs)
            deferred.complete(fresh)
            fresh
        } catch (t: Throwable) {
            deferred.completeExceptionally(t)
            throw t
        } finally {
            inFlight.remove(key, deferred)
        }
    }

    fun invalidate(prefix: String) {
        entries.keys.removeIf { it.startsWith(prefix) }
    }
}

/**
 * Isolated Effect-UI Component Store (Model + Msg + pure reducer + async effects).
 * Keeps state transitions localized to the exact subtree collecting [model].
 */
abstract class EffectStore<Model, Msg>(
    initialModel: Model,
    protected val scope: CoroutineScope,
) {
    private val _model = MutableStateFlow(initialModel)
    val model: StateFlow<Model> = _model.asStateFlow()

    fun dispatch(msg: Msg) {
        onMessage(msg)
    }

    protected fun updateModel(transform: (Model) -> Model) {
        _model.update(transform)
    }

    protected fun runEffect(block: suspend CoroutineScope.() -> Unit) {
        scope.launch(block = block)
    }

    protected abstract fun onMessage(msg: Msg)
}

@Immutable
data class EffectPillarSpec(
    val id: String,
    val title: String,
    val subtitle: String,
    val badge: String,
    val icon: ImageVector,
    val accent: Color,
)

/**
 * High-contrast, zero-overdraw Effect UI Deck Card for prominent top-level pillars
 * (Live TV, Books & PDF, Arcade & Ports, Audio Archives).
 */
@Composable
fun EffectPillarCard(
    title: String,
    subtitle: String,
    badge: String,
    icon: ImageVector,
    accent: Color,
    selected: Boolean,
    onClick: () -> Unit,
    testTag: String,
    modifier: Modifier = Modifier,
) {
    val container = if (selected) accent.copy(alpha = 0.16f) else MaterialTheme.colorScheme.surfaceContainerLow
    val border = if (selected) accent else MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.65f)
    val titleColor = if (selected) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurface

    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(14.dp),
        color = container,
        contentColor = titleColor,
        tonalElevation = 0.dp,
        modifier = modifier
            .minimumInteractiveComponentSize()
            .border(width = if (selected) 1.5.dp else 1.dp, color = border, shape = RoundedCornerShape(14.dp))
            .semantics(mergeDescendants = true) {
                role = Role.Tab
                this.selected = selected
                contentDescription = "$title, $subtitle, $badge"
            }
            .testTag(testTag)
    ) {
        Column(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 11.dp),
            verticalArrangement = Arrangement.spacedBy(5.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = if (selected) accent else MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(22.dp)
                )
                Surface(
                    shape = RoundedCornerShape(6.dp),
                    color = if (selected) accent.copy(alpha = 0.24f) else MaterialTheme.colorScheme.surfaceContainerHigh,
                ) {
                    Text(
                        text = badge,
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.SemiBold,
                        color = if (selected) accent else MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                    )
                }
            }
            Text(
                text = title,
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

/**
 * Crisp Effect-UI container card with 1dp hairline border and zero shadow overhead.
 */
@Composable
fun EffectPanel(
    modifier: Modifier = Modifier,
    containerColor: Color = MaterialTheme.colorScheme.surface,
    borderColor: Color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f),
    cornerRadius: Dp = 14.dp,
    padding: Dp = 12.dp,
    content: @Composable ColumnScope.() -> Unit,
) {
    Surface(
        modifier = modifier
            .fillMaxWidth()
            .border(1.dp, borderColor, RoundedCornerShape(cornerRadius)),
        shape = RoundedCornerShape(cornerRadius),
        color = containerColor,
        tonalElevation = 0.dp,
    ) {
        Column(modifier = Modifier.fillMaxWidth().padding(padding), content = content)
    }
}

@Composable
fun EffectSectionHeader(
    title: String,
    subtitle: String,
    badge: String? = null,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier = modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
            Spacer(Modifier.height(1.dp))
            Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 2, overflow = TextOverflow.Ellipsis)
        }
        if (badge != null) {
            Spacer(Modifier.width(8.dp))
            Surface(
                shape = RoundedCornerShape(6.dp),
                color = MaterialTheme.colorScheme.primaryContainer,
                contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
            ) {
                Text(badge, style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.SemiBold, modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp))
            }
        }
    }
}
