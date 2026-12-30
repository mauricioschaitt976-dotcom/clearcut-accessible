package com.novacut.editor.ui.editor

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.OpenableColumns
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.novacut.editor.R
import com.novacut.editor.model.AspectRatio
import com.novacut.editor.model.Caption
import com.novacut.editor.model.Clip
import com.novacut.editor.model.Effect
import com.novacut.editor.model.EffectCategory
import com.novacut.editor.model.EffectType
import com.novacut.editor.model.ImageOverlayType
import com.novacut.editor.model.TextOverlay
import com.novacut.editor.model.Track
import com.novacut.editor.model.TrackType
import com.novacut.editor.engine.segmentation.SegmentationModelState
import com.novacut.editor.ui.theme.LocalClearCutColors
import kotlin.math.roundToInt
import kotlin.math.roundToLong

/**
 * Accessible timeline in blocks ("linha do tempo acessível em blocos").
 *
 * A full-screen, TalkBack-first alternative to the visual timeline canvas:
 * categories are buttons that open only their own options (nothing
 * expandable), every clip is a big button ("Part 1, from 0 seconds to
 * 5 seconds, lasts 5 seconds") with Play / add-one-second /
 * remove-one-second buttons under it, and opening a part offers adding a
 * photo, background audio, text, effects/filters, splitting it in the
 * middle and undo — all through the existing editor model (tracks, clips,
 * text/image overlays, effects), so preview and export respect the parts
 * exactly like edits made on the visual timeline.
 *
 * No focus is ever forced onto a text title; status messages go through a
 * polite live region.
 */

private enum class AccessibleTimelineScreen {
    CATEGORIES, PART_CATEGORIES, PARTS, PART, TEXT, EFFECTS,
    CUT, CUT_CONFIRM, MODELS, OVERLAY, OVERLAY_ITEM,
    CURVES, CAPTIONS, CAPTION_ITEM, INTENSITY, BACKGROUND
}

private data class AccessiblePart(
    val track: Track,
    val clip: Clip,
    val number: Int
)

private data class PendingPartRange(
    val partNumber: Int,
    val startMs: Long,
    val endMs: Long
)

/** Spoken time in plain words, e.g. "5 seconds", "1 minute and 5 seconds". */
internal fun formatAccessibleSpokenTime(context: Context, ms: Long): String {
    if (ms in 1L..499L) return context.getString(R.string.accessible_time_less_than_second)
    val totalSeconds = (ms.coerceAtLeast(0L) + 500L) / 1000L
    val hours = totalSeconds / 3600L
    val minutes = (totalSeconds % 3600L) / 60L
    val seconds = totalSeconds % 60L
    val parts = mutableListOf<String>()
    if (hours > 0L) {
        parts += context.getString(
            if (hours == 1L) R.string.accessible_time_hour_one else R.string.accessible_time_hours,
            hours
        )
    }
    if (minutes > 0L) {
        parts += context.getString(
            if (minutes == 1L) R.string.accessible_time_minute_one else R.string.accessible_time_minutes,
            minutes
        )
    }
    if (seconds > 0L || parts.isEmpty()) {
        parts += context.getString(
            if (seconds == 1L) R.string.accessible_time_second_one else R.string.accessible_time_seconds,
            seconds
        )
    }
    return parts.joinToString(context.getString(R.string.accessible_time_join))
}

private fun categoryLabelRes(type: TrackType): Int = when (type) {
    TrackType.VIDEO -> R.string.accessible_timeline_category_video
    TrackType.AUDIO -> R.string.accessible_timeline_category_audio
    TrackType.OVERLAY -> R.string.accessible_timeline_category_overlay
    TrackType.TEXT -> R.string.accessible_timeline_category_text
    TrackType.ADJUSTMENT -> R.string.accessible_timeline_category_adjustment
}

/** Localized spoken names for the colour/filter effects offered here. */
private fun effectNameRes(type: EffectType): Int? = when (type) {
    EffectType.BRIGHTNESS -> R.string.accessible_effect_brightness
    EffectType.CONTRAST -> R.string.accessible_effect_contrast
    EffectType.SATURATION -> R.string.accessible_effect_saturation
    EffectType.TEMPERATURE -> R.string.accessible_effect_temperature
    EffectType.TINT -> R.string.accessible_effect_tint
    EffectType.EXPOSURE -> R.string.accessible_effect_exposure
    EffectType.GAMMA -> R.string.accessible_effect_gamma
    EffectType.HIGHLIGHTS -> R.string.accessible_effect_highlights
    EffectType.SHADOWS -> R.string.accessible_effect_shadows
    EffectType.VIBRANCE -> R.string.accessible_effect_vibrance
    EffectType.GRAYSCALE -> R.string.accessible_effect_grayscale
    EffectType.SEPIA -> R.string.accessible_effect_sepia
    EffectType.INVERT -> R.string.accessible_effect_invert
    EffectType.POSTERIZE -> R.string.accessible_effect_posterize
    EffectType.VIGNETTE -> R.string.accessible_effect_vignette
    EffectType.SHARPEN -> R.string.accessible_effect_sharpen
    EffectType.FILM_GRAIN -> R.string.accessible_effect_film_grain
    EffectType.VINTAGE -> R.string.accessible_effect_vintage
    EffectType.COOL_TONE -> R.string.accessible_effect_cool_tone
    EffectType.WARM_TONE -> R.string.accessible_effect_warm_tone
    EffectType.CYBERPUNK -> R.string.accessible_effect_cyberpunk
    EffectType.NOIR -> R.string.accessible_effect_noir
    EffectType.VHS_RETRO -> R.string.accessible_effect_vhs_retro
    EffectType.LIGHT_LEAK -> R.string.accessible_effect_light_leak
    else -> null
}


/** Stored file name as TalkBack should speak it, e.g. "foto da praia.jpg". */
private fun accessibleDisplayName(context: Context, uri: Uri): String? {
    try {
        context.contentResolver.query(
            uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null
        )?.use { cursor ->
            if (cursor.moveToFirst()) {
                val name = cursor.getString(0)
                if (!name.isNullOrBlank()) return name
            }
        }
    } catch (_: Exception) {
        // Fall through to the path segment below.
    }
    return uri.lastPathSegment?.substringAfterLast('/')?.takeIf { it.isNotBlank() }
}

/**
 * Parse a natural-language cut such as "5 segundos até 8 segundos",
 * "1 minuto e 5 segundos até 1 minuto e 10 segundos" or "0:05 até 0:08"
 * into a millisecond range, or null when it cannot be understood.
 */
internal fun parseAccessibleCutRange(text: String): Pair<Long, Long>? {
    val normalized = text.lowercase().trim()
    val sides = normalized.split(Regex("\\s+(?:até|ate)\\s+|\\s*-\\s*"))
    if (sides.size != 2) return null
    fun parseSide(side: String): Long? {
        val trimmed = side.trim().removePrefix("de ").trim()
        Regex("^(\\d+):(\\d{1,2})$").matchEntire(trimmed)?.let { match ->
            return match.groupValues[1].toLong() * 60_000L +
                match.groupValues[2].toLong() * 1000L
        }
        var totalMs = 0L
        var found = false
        Regex("(\\d+(?:[.,]\\d+)?)\\s*(minutos?|segundos?|min|seg|s|m)?")
            .findAll(trimmed).forEach { match ->
                val value = match.groupValues[1].replace(',', '.').toDoubleOrNull()
                    ?: return@forEach
                found = true
                totalMs += when (match.groupValues[2]) {
                    "minuto", "minutos", "min", "m" -> (value * 60_000.0).roundToLong()
                    else -> (value * 1000.0).roundToLong()
                }
            }
        return if (found) totalMs else null
    }
    val startMs = parseSide(sides[0]) ?: return null
    val endMs = parseSide(sides[1]) ?: return null
    return if (endMs > startMs && startMs >= 0L) startMs to endMs else null
}

@Composable
private fun AccessibleSlider(
    label: String,
    valueText: String,
    value: Float,
    valueRange: ClosedFloatingPointRange<Float>,
    steps: Int = 0,
    onValueChange: (Float) -> Unit,
    onValueChangeFinished: () -> Unit
) {
    Text(
        text = valueText,
        style = MaterialTheme.typography.titleMedium,
        modifier = Modifier.fillMaxWidth()
    )
    Slider(
        value = value,
        onValueChange = onValueChange,
        onValueChangeFinished = onValueChangeFinished,
        valueRange = valueRange,
        steps = steps,
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 56.dp)
            .semantics {
                contentDescription = label
                stateDescription = valueText
            }
    )
}

@Composable
private fun AccessibleBigButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    outlined: Boolean = false
) {
    if (outlined) {
        OutlinedButton(
            onClick = onClick,
            enabled = enabled,
            modifier = modifier
                .fillMaxWidth()
                .heightIn(min = 56.dp)
        ) {
            Text(text = text, style = MaterialTheme.typography.titleMedium)
        }
    } else {
        Button(
            onClick = onClick,
            enabled = enabled,
            modifier = modifier
                .fillMaxWidth()
                .heightIn(min = 56.dp)
        ) {
            Text(text = text, style = MaterialTheme.typography.titleMedium)
        }
    }
}

@Composable
fun AccessibleTimelinePanel(
    viewModel: EditorViewModel,
    onClose: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val semanticColors = LocalClearCutColors.current
    val state by viewModel.state.collectAsStateWithLifecycle()
    val rangePlayback by viewModel.accessibleRangePlayback.collectAsStateWithLifecycle()

    var screen by remember { mutableStateOf(AccessibleTimelineScreen.CATEGORIES) }
    var selectedCategory by remember { mutableStateOf<TrackType?>(null) }
    var selectedClipId by remember { mutableStateOf<String?>(null) }
    var selectedPartNumber by remember { mutableIntStateOf(1) }
    var announcement by remember { mutableStateOf("") }
    var textInput by remember { mutableStateOf("") }
    var pendingImageRange by remember { mutableStateOf<PendingPartRange?>(null) }
    var pendingAudioRange by remember { mutableStateOf<PendingPartRange?>(null) }
    var pendingOverlayWholeVideo by remember { mutableStateOf(false) }
    var cutInput by remember { mutableStateOf("") }
    var cutRange by remember { mutableStateOf<Pair<Long, Long>?>(null) }
    var selectedOverlayId by remember { mutableStateOf<String?>(null) }
    var selectedCaptionId by remember { mutableStateOf<String?>(null) }
    var captionInput by remember { mutableStateOf("") }
    var newCaptionInput by remember { mutableStateOf("") }
    var pendingImportName by remember { mutableStateOf<String?>(null) }
    var pendingImportClipCount by remember { mutableIntStateOf(-1) }
    var backgroundFromPart by remember { mutableStateOf(false) }
    var wasProcessingBackground by remember { mutableStateOf(false) }
    val segmentationState by viewModel.segmentationModelState
        .collectAsStateWithLifecycle()

    fun spoken(ms: Long): String = formatAccessibleSpokenTime(context, ms)

    fun partLabel(part: AccessiblePart): String {
        val clip = part.clip
        val name = clip.name?.takeIf { it.isNotBlank() }
        return if (name != null) {
            context.getString(
                R.string.accessible_timeline_part_button_named,
                part.number, name,
                spoken(clip.timelineStartMs), spoken(clip.timelineEndMs), spoken(clip.durationMs)
            )
        } else {
            context.getString(
                R.string.accessible_timeline_part_button,
                part.number,
                spoken(clip.timelineStartMs), spoken(clip.timelineEndMs), spoken(clip.durationMs)
            )
        }
    }

    fun partsOf(type: TrackType): List<AccessiblePart> =
        state.tracks
            .filter { it.type == type }
            .flatMap { track -> track.clips.map { clip -> track to clip } }
            .sortedWith(compareBy({ it.second.timelineStartMs }, { it.first.index }))
            .mapIndexed { index, (track, clip) -> AccessiblePart(track, clip, index + 1) }

    fun freshClip(clipId: String): Pair<Track, Clip>? =
        state.tracks.firstNotNullOfOrNull { track ->
            track.clips.firstOrNull { it.id == clipId }?.let { track to it }
        }

    fun goBack() {
        when (screen) {
            AccessibleTimelineScreen.CATEGORIES -> onClose()
            AccessibleTimelineScreen.PART_CATEGORIES,
            AccessibleTimelineScreen.CUT,
            AccessibleTimelineScreen.MODELS,
            AccessibleTimelineScreen.OVERLAY -> screen = AccessibleTimelineScreen.CATEGORIES
            AccessibleTimelineScreen.CUT_CONFIRM -> screen = AccessibleTimelineScreen.CUT
            AccessibleTimelineScreen.OVERLAY_ITEM -> screen = AccessibleTimelineScreen.OVERLAY
            AccessibleTimelineScreen.PARTS -> screen = AccessibleTimelineScreen.PART_CATEGORIES
            AccessibleTimelineScreen.PART -> screen = AccessibleTimelineScreen.PARTS
            AccessibleTimelineScreen.TEXT,
            AccessibleTimelineScreen.EFFECTS,
            AccessibleTimelineScreen.CURVES,
            AccessibleTimelineScreen.CAPTIONS,
            AccessibleTimelineScreen.INTENSITY -> screen = AccessibleTimelineScreen.PART
            AccessibleTimelineScreen.CAPTION_ITEM -> screen = AccessibleTimelineScreen.CAPTIONS
            AccessibleTimelineScreen.BACKGROUND -> screen =
                if (backgroundFromPart) AccessibleTimelineScreen.PART
                else AccessibleTimelineScreen.CATEGORIES
        }
    }

    fun ensureVideoPart(): AccessiblePart? {
        selectedClipId?.let { clipId ->
            freshClip(clipId)?.let { (track, clip) ->
                if (track.type == TrackType.VIDEO) {
                    return AccessiblePart(track, clip, selectedPartNumber)
                }
            }
        }
        val first = partsOf(TrackType.VIDEO).firstOrNull() ?: return null
        selectedClipId = first.clip.id
        selectedPartNumber = first.number
        selectedCategory = TrackType.VIDEO
        viewModel.selectClip(first.clip.id, first.track.id)
        return first
    }

    fun videoDisplayName(): String {
        val clip = partsOf(TrackType.VIDEO).firstOrNull()?.clip
        return clip?.name?.takeIf { it.isNotBlank() }
            ?: clip?.let { accessibleDisplayName(context, it.sourceUri) }
            ?: context.getString(R.string.accessible_video_name_fallback)
    }
    BackHandler { goBack() }

    // Background removal runs in the AI delegate and reports by toast;
    // mirror start/finish into the polite live region so TalkBack hears it.
    val processingTool = state.aiProcessingTool
    LaunchedEffect(processingTool) {
        if (processingTool == "remove_bg" || processingTool == "bg_replace") {
            wasProcessingBackground = true
            announcement = context.getString(
                R.string.accessible_background_processing
            )
        } else if (wasProcessingBackground && processingTool == null) {
            wasProcessingBackground = false
            announcement = context.getString(
                R.string.accessible_background_done_check
            )
        }
    }

    // Importar vídeo: storage picker, spoken file name, cancel and
    // success announced through the live region; failure also toasts
    // from the delegate, and the pending name is cleared either way.
    val videoLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri == null) {
            announcement = context.getString(R.string.accessible_import_none)
        } else {
            try {
                context.contentResolver.takePersistableUriPermission(
                    uri, Intent.FLAG_GRANT_READ_URI_PERMISSION
                )
            } catch (_: SecurityException) {
            }
            val name = accessibleDisplayName(context, uri)
                ?: context.getString(R.string.accessible_video_name_fallback)
            pendingImportName = name
            pendingImportClipCount =
                viewModel.state.value.tracks.sumOf { it.clips.size }
            announcement = context.getString(R.string.accessible_importing_video, name)
            viewModel.addClipToTrack(uri, TrackType.VIDEO)
        }
    }
    val totalClipCount = state.tracks.sumOf { it.clips.size }
    LaunchedEffect(totalClipCount, pendingImportName) {
        val name = pendingImportName
        if (name != null && pendingImportClipCount >= 0 &&
            totalClipCount > pendingImportClipCount
        ) {
            announcement = context.getString(
                R.string.accessible_import_video_added, name
            )
            pendingImportName = null
            pendingImportClipCount = -1
        }
    }

    val imageLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        val pending = pendingImageRange
        val wholeVideo = pendingOverlayWholeVideo
        pendingImageRange = null
        pendingOverlayWholeVideo = false
        if (uri == null) {
            announcement = context.getString(R.string.accessible_import_none)
        } else if (wholeVideo) {
            try {
                context.contentResolver.takePersistableUriPermission(
                    uri, Intent.FLAG_GRANT_READ_URI_PERMISSION
                )
            } catch (_: SecurityException) {
            }
            val imageName = accessibleDisplayName(context, uri)
                ?: context.getString(R.string.accessible_image_name_fallback)
            val totalMs = viewModel.state.value.totalDurationMs.coerceAtLeast(1000L)
            viewModel.addImageOverlayInRange(
                uri, ImageOverlayType.IMAGE, 0L, totalMs, scale = 1f
            ) { added ->
                announcement = if (added) {
                    context.getString(
                        R.string.accessible_overlay_added, imageName, videoDisplayName()
                    )
                } else {
                    context.getString(R.string.accessible_timeline_image_failed)
                }
            }
        } else if (uri != null && pending != null) {
            try {
                context.contentResolver.takePersistableUriPermission(
                    uri, Intent.FLAG_GRANT_READ_URI_PERMISSION
                )
            } catch (_: SecurityException) {
                // The safe overlay import copies the image; a non-persistable
                // grant is enough for that copy.
            }
            val imageName = accessibleDisplayName(context, uri)
                ?: context.getString(R.string.accessible_image_name_fallback)
            viewModel.addImageOverlayInRange(
                uri, ImageOverlayType.IMAGE, pending.startMs, pending.endMs, scale = 1f
            ) { added ->
                announcement = if (added) {
                    context.getString(
                        R.string.accessible_image_added_full,
                        imageName, pending.partNumber,
                        spoken(pending.startMs), spoken(pending.endMs)
                    )
                } else {
                    context.getString(R.string.accessible_timeline_image_failed)
                }
            }
        }
    }

    val audioLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        val pending = pendingAudioRange
        pendingAudioRange = null
        if (uri == null) {
            announcement = context.getString(R.string.accessible_import_none)
        } else if (pending != null) {
            try {
                context.contentResolver.takePersistableUriPermission(
                    uri, Intent.FLAG_GRANT_READ_URI_PERMISSION
                )
            } catch (_: SecurityException) {
                // The clip references the picked file; if the grant cannot be
                // persisted the existing missing-media flow will surface it.
            }
            viewModel.addClipAtRange(
                uri, TrackType.AUDIO, pending.startMs, pending.endMs
            ) { added, actualEndMs ->
                announcement = when {
                    !added -> context.getString(R.string.accessible_timeline_audio_failed)
                    actualEndMs < pending.endMs -> context.getString(
                        R.string.accessible_timeline_audio_added_shorter,
                        pending.partNumber, spoken(actualEndMs)
                    )
                    else -> context.getString(
                        R.string.accessible_timeline_audio_added,
                        pending.partNumber, spoken(pending.startMs), spoken(pending.endMs)
                    )
                }
            }
        }
    }

    fun togglePlayPart(part: AccessiblePart) {
        val clip = freshClip(part.clip.id)?.second ?: part.clip
        if (rangePlayback?.clipId == clip.id) {
            viewModel.stopTimelineRangePlayback()
            announcement = context.getString(
                R.string.accessible_timeline_paused_part, part.number
            )
        } else {
            viewModel.playTimelineRange(clip.timelineStartMs, clip.timelineEndMs, clip.id)
            announcement = context.getString(
                R.string.accessible_timeline_playing_part,
                part.number, spoken(clip.timelineStartMs), spoken(clip.timelineEndMs)
            )
        }
    }

    fun changePartLength(part: AccessiblePart, deltaSeconds: Long) {
        val (track, clip) = freshClip(part.clip.id) ?: run {
            announcement = context.getString(R.string.accessible_timeline_part_gone)
            return
        }
        if (track.isLocked) {
            announcement = context.getString(R.string.accessible_timeline_track_locked)
            return
        }
        if (deltaSeconds > 0L && clip.trimEndMs >= clip.sourceDurationMs) {
            announcement = context.getString(
                R.string.accessible_timeline_trim_at_source_end, part.number
            )
            return
        }
        if (deltaSeconds < 0L && clip.durationMs <= 1000L) {
            announcement = context.getString(
                R.string.accessible_timeline_trim_minimum, part.number
            )
            return
        }
        // One timeline second is `speed` source seconds on a retimed clip.
        val deltaTrimMs = (1000.0 * deltaSeconds * clip.speed).roundToLong()
        val minTrimEndMs = clip.trimStartMs +
            (1000.0 * clip.speed).roundToLong().coerceAtLeast(100L)
        val targetTrimEndMs = (clip.trimEndMs + deltaTrimMs)
            .coerceIn(minTrimEndMs.coerceAtMost(clip.sourceDurationMs), clip.sourceDurationMs)
        if (targetTrimEndMs == clip.trimEndMs) {
            announcement = context.getString(
                if (deltaSeconds > 0L) {
                    R.string.accessible_timeline_trim_at_source_end
                } else {
                    R.string.accessible_timeline_trim_minimum
                },
                part.number
            )
            return
        }
        viewModel.selectClip(clip.id, track.id)
        viewModel.beginTrim()
        viewModel.trimClip(clip.id, newTrimEndMs = targetTrimEndMs)
        viewModel.endTrim()
        val updated = viewModel.state.value.tracks
            .flatMap { it.clips }
            .firstOrNull { it.id == clip.id }
        if (updated == null || updated.trimEndMs == clip.trimEndMs) {
            // The existing trim planner also refuses to overlap the next part.
            announcement = context.getString(
                if (deltaSeconds > 0L) {
                    R.string.accessible_timeline_trim_blocked_next
                } else {
                    R.string.accessible_timeline_trim_unchanged
                },
                part.number
            )
            return
        }
        viewModel.seekTo(updated.timelineStartMs)
        announcement = context.getString(
            R.string.accessible_timeline_trim_result,
            part.number, spoken(updated.timelineEndMs), spoken(updated.durationMs)
        )
    }

    fun undoLastChange() {
        if (viewModel.state.value.undoStack.isEmpty()) {
            announcement = context.getString(R.string.accessible_timeline_undo_none)
        } else {
            viewModel.undo()
            announcement = context.getString(R.string.accessible_timeline_undo_done)
        }
    }

    val categoryOrder = listOf(
        TrackType.VIDEO, TrackType.AUDIO, TrackType.OVERLAY,
        TrackType.TEXT, TrackType.ADJUSTMENT
    )
    val categoriesWithParts = categoryOrder.filter { type ->
        state.tracks.any { it.type == type && it.clips.isNotEmpty() }
    }
    val selectedPart: AccessiblePart? = selectedClipId?.let { clipId ->
        freshClip(clipId)?.let { (track, clip) ->
            AccessiblePart(track, clip, selectedPartNumber)
        }
    }

    val title = when (screen) {
        AccessibleTimelineScreen.CATEGORIES ->
            stringResource(R.string.accessible_timeline_title)
        AccessibleTimelineScreen.PARTS -> selectedCategory?.let { type ->
            stringResource(categoryLabelRes(type), partsOf(type).size)
        } ?: stringResource(R.string.accessible_timeline_title)
        AccessibleTimelineScreen.PART -> selectedPart?.let { partLabel(it) }
            ?: stringResource(R.string.accessible_timeline_title)
        AccessibleTimelineScreen.TEXT ->
            stringResource(R.string.accessible_timeline_add_text)
        AccessibleTimelineScreen.EFFECTS ->
            stringResource(R.string.accessible_timeline_effects)
        AccessibleTimelineScreen.PART_CATEGORIES ->
            stringResource(R.string.accessible_cat_parts)
        AccessibleTimelineScreen.CUT, AccessibleTimelineScreen.CUT_CONFIRM ->
            stringResource(R.string.accessible_cat_cut)
        AccessibleTimelineScreen.MODELS ->
            stringResource(R.string.accessible_cat_models)
        AccessibleTimelineScreen.OVERLAY, AccessibleTimelineScreen.OVERLAY_ITEM ->
            stringResource(R.string.accessible_cat_overlay)
        AccessibleTimelineScreen.CURVES ->
            stringResource(R.string.accessible_cat_curves)
        AccessibleTimelineScreen.CAPTIONS, AccessibleTimelineScreen.CAPTION_ITEM ->
            stringResource(R.string.accessible_cat_captions)
        AccessibleTimelineScreen.INTENSITY ->
            stringResource(R.string.accessible_cat_color)
        AccessibleTimelineScreen.BACKGROUND ->
            stringResource(R.string.accessible_cat_background)
    }

    Surface(
        color = semanticColors.background,
        modifier = modifier.fillMaxSize()
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(16.dp)
        ) {
            AccessibleBigButton(
                text = stringResource(R.string.back),
                onClick = { goBack() },
                outlined = true
            )
            Spacer(Modifier.height(12.dp))
            Text(
                text = title,
                color = semanticColors.text,
                style = MaterialTheme.typography.titleLarge,
                modifier = Modifier.semantics { heading() }
            )
            Spacer(Modifier.height(8.dp))
            // Polite live region: status is spoken without stealing focus.
            Text(
                text = announcement.ifEmpty { " " },
                color = semanticColors.subtext,
                style = MaterialTheme.typography.bodyLarge,
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 24.dp)
                    .semantics { liveRegion = LiveRegionMode.Polite }
            )
            Spacer(Modifier.height(12.dp))

            Column(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                when (screen) {
                    AccessibleTimelineScreen.CATEGORIES -> {
                        Text(
                            text = stringResource(R.string.accessible_timeline_intro),
                            color = semanticColors.subtext,
                            style = MaterialTheme.typography.bodyLarge
                        )
                        AccessibleBigButton(
                            text = stringResource(R.string.accessible_import_video),
                            onClick = { videoLauncher.launch(arrayOf("video/*")) }
                        )
                        AccessibleBigButton(
                            text = stringResource(R.string.accessible_cat_parts),
                            onClick = { screen = AccessibleTimelineScreen.PART_CATEGORIES }
                        )
                        AccessibleBigButton(
                            text = stringResource(R.string.accessible_cat_cut),
                            onClick = { screen = AccessibleTimelineScreen.CUT }
                        )
                        AccessibleBigButton(
                            text = stringResource(R.string.accessible_cat_models),
                            onClick = { screen = AccessibleTimelineScreen.MODELS }
                        )
                        AccessibleBigButton(
                            text = stringResource(R.string.accessible_cat_overlay),
                            onClick = { screen = AccessibleTimelineScreen.OVERLAY }
                        )
                        AccessibleBigButton(
                            text = stringResource(R.string.accessible_cat_background),
                            onClick = {
                                if (ensureVideoPart() == null) {
                                    announcement = context.getString(
                                        R.string.accessible_choose_part_first
                                    )
                                } else {
                                    backgroundFromPart = false
                                    screen = AccessibleTimelineScreen.BACKGROUND
                                }
                            }
                        )
                        AccessibleBigButton(
                            text = stringResource(R.string.accessible_cat_curves),
                            onClick = {
                                if (ensureVideoPart() == null) {
                                    announcement = context.getString(
                                        R.string.accessible_choose_part_first
                                    )
                                } else {
                                    screen = AccessibleTimelineScreen.CURVES
                                }
                            }
                        )
                        AccessibleBigButton(
                            text = stringResource(R.string.accessible_cat_captions),
                            onClick = {
                                if (ensureVideoPart() == null) {
                                    announcement = context.getString(
                                        R.string.accessible_choose_part_first
                                    )
                                } else {
                                    screen = AccessibleTimelineScreen.CAPTIONS
                                }
                            }
                        )
                        AccessibleBigButton(
                            text = stringResource(R.string.accessible_cat_color),
                            onClick = {
                                if (ensureVideoPart() == null) {
                                    announcement = context.getString(
                                        R.string.accessible_choose_part_first
                                    )
                                } else {
                                    screen = AccessibleTimelineScreen.INTENSITY
                                }
                            }
                        )
                        AccessibleBigButton(
                            text = stringResource(R.string.accessible_timeline_undo),
                            onClick = { undoLastChange() },
                            outlined = true
                        )
                    }

                    AccessibleTimelineScreen.PART_CATEGORIES -> {
                        if (categoriesWithParts.isEmpty()) {
                            Text(
                                text = stringResource(R.string.accessible_timeline_empty),
                                color = semanticColors.text,
                                style = MaterialTheme.typography.bodyLarge
                            )
                            AccessibleBigButton(
                                text = stringResource(R.string.accessible_import_video),
                                onClick = { videoLauncher.launch(arrayOf("video/*")) }
                            )
                        } else {
                            categoriesWithParts.forEach { type ->
                                AccessibleBigButton(
                                    text = stringResource(
                                        categoryLabelRes(type), partsOf(type).size
                                    ),
                                    onClick = {
                                        selectedCategory = type
                                        screen = AccessibleTimelineScreen.PARTS
                                    }
                                )
                            }
                        }
                    }

                    AccessibleTimelineScreen.PARTS -> {
                        val type = selectedCategory
                        val parts = type?.let { partsOf(it) }.orEmpty()
                        if (parts.isEmpty()) {
                            Text(
                                text = stringResource(R.string.accessible_timeline_empty),
                                color = semanticColors.text,
                                style = MaterialTheme.typography.bodyLarge
                            )
                        } else {
                            Text(
                                text = stringResource(R.string.accessible_timeline_parts_intro),
                                color = semanticColors.subtext,
                                style = MaterialTheme.typography.bodyLarge
                            )
                            parts.forEach { part ->
                                AccessibleBigButton(
                                    text = partLabel(part),
                                    onClick = {
                                        selectedClipId = part.clip.id
                                        selectedPartNumber = part.number
                                        viewModel.selectClip(part.clip.id, part.track.id)
                                        screen = AccessibleTimelineScreen.PART
                                    }
                                )
                                AccessibleBigButton(
                                    text = stringResource(
                                        if (rangePlayback?.clipId == part.clip.id) {
                                            R.string.accessible_timeline_pause_part
                                        } else {
                                            R.string.accessible_timeline_play_part
                                        },
                                        part.number
                                    ),
                                    onClick = { togglePlayPart(part) },
                                    outlined = true
                                )
                                AccessibleBigButton(
                                    text = stringResource(
                                        R.string.accessible_timeline_add_second, part.number
                                    ),
                                    onClick = { changePartLength(part, deltaSeconds = 1L) },
                                    outlined = true
                                )
                                AccessibleBigButton(
                                    text = stringResource(
                                        R.string.accessible_timeline_remove_second, part.number
                                    ),
                                    onClick = { changePartLength(part, deltaSeconds = -1L) },
                                    outlined = true
                                )
                                Spacer(Modifier.height(12.dp))
                            }
                            AccessibleBigButton(
                                text = stringResource(R.string.accessible_timeline_undo),
                                onClick = { undoLastChange() },
                                outlined = true
                            )
                        }
                    }

                    AccessibleTimelineScreen.PART -> {
                        val part = selectedPart
                        if (part == null) {
                            Text(
                                text = stringResource(R.string.accessible_timeline_part_gone),
                                color = semanticColors.text,
                                style = MaterialTheme.typography.bodyLarge
                            )
                        } else {
                            Text(
                                text = stringResource(R.string.accessible_timeline_part_intro),
                                color = semanticColors.subtext,
                                style = MaterialTheme.typography.bodyLarge
                            )
                            AccessibleBigButton(
                                text = stringResource(
                                    if (rangePlayback?.clipId == part.clip.id) {
                                        R.string.accessible_timeline_pause_part
                                    } else {
                                        R.string.accessible_timeline_play_part
                                    },
                                    part.number
                                ),
                                onClick = { togglePlayPart(part) }
                            )
                            AccessibleBigButton(
                                text = stringResource(
                                    R.string.accessible_timeline_add_second, part.number
                                ),
                                onClick = { changePartLength(part, deltaSeconds = 1L) },
                                outlined = true
                            )
                            AccessibleBigButton(
                                text = stringResource(
                                    R.string.accessible_timeline_remove_second, part.number
                                ),
                                onClick = { changePartLength(part, deltaSeconds = -1L) },
                                outlined = true
                            )
                            AccessibleBigButton(
                                text = stringResource(R.string.accessible_timeline_add_image),
                                onClick = {
                                    val clip = freshClip(part.clip.id)?.second ?: part.clip
                                    pendingImageRange = PendingPartRange(
                                        part.number, clip.timelineStartMs, clip.timelineEndMs
                                    )
                                    imageLauncher.launch(arrayOf("image/*"))
                                }
                            )
                            AccessibleBigButton(
                                text = stringResource(R.string.accessible_timeline_add_audio),
                                onClick = {
                                    val clip = freshClip(part.clip.id)?.second ?: part.clip
                                    pendingAudioRange = PendingPartRange(
                                        part.number, clip.timelineStartMs, clip.timelineEndMs
                                    )
                                    audioLauncher.launch(arrayOf("audio/*"))
                                }
                            )
                            AccessibleBigButton(
                                text = stringResource(R.string.accessible_timeline_add_text),
                                onClick = {
                                    textInput = ""
                                    screen = AccessibleTimelineScreen.TEXT
                                }
                            )
                            AccessibleBigButton(
                                text = stringResource(R.string.accessible_timeline_effects),
                                onClick = { screen = AccessibleTimelineScreen.EFFECTS }
                            )
                            AccessibleBigButton(
                                text = stringResource(R.string.accessible_part_overlay_full),
                                onClick = {
                                    val clip = freshClip(part.clip.id)?.second ?: part.clip
                                    pendingImageRange = PendingPartRange(
                                        part.number, clip.timelineStartMs, clip.timelineEndMs
                                    )
                                    imageLauncher.launch(arrayOf("image/*"))
                                }
                            )
                            AccessibleBigButton(
                                text = stringResource(R.string.accessible_part_background),
                                onClick = {
                                    backgroundFromPart = true
                                    screen = AccessibleTimelineScreen.BACKGROUND
                                }
                            )
                            AccessibleBigButton(
                                text = stringResource(R.string.accessible_part_curves),
                                onClick = { screen = AccessibleTimelineScreen.CURVES }
                            )
                            AccessibleBigButton(
                                text = stringResource(R.string.accessible_part_captions),
                                onClick = { screen = AccessibleTimelineScreen.CAPTIONS }
                            )
                            AccessibleBigButton(
                                text = stringResource(R.string.accessible_cat_color),
                                onClick = { screen = AccessibleTimelineScreen.INTENSITY }
                            )
                            AccessibleBigButton(
                                text = stringResource(R.string.accessible_timeline_split_middle),
                                onClick = {
                                    val location = freshClip(part.clip.id)
                                    if (location == null) {
                                        announcement = context.getString(
                                            R.string.accessible_timeline_part_gone
                                        )
                                    } else if (location.second.durationMs < 2000L) {
                                        announcement = context.getString(
                                            R.string.accessible_timeline_split_failed
                                        )
                                    } else {
                                        val (track, clip) = location
                                        val clipCountBefore = viewModel.state.value.tracks
                                            .sumOf { it.clips.size }
                                        viewModel.selectClip(clip.id, track.id)
                                        viewModel.seekTo(
                                            clip.timelineStartMs + clip.durationMs / 2L
                                        )
                                        viewModel.splitClipAtPlayhead()
                                        val clipCountAfter = viewModel.state.value.tracks
                                            .sumOf { it.clips.size }
                                        announcement = context.getString(
                                            if (clipCountAfter > clipCountBefore) {
                                                R.string.accessible_timeline_split_done
                                            } else {
                                                R.string.accessible_timeline_split_failed
                                            },
                                            part.number
                                        )
                                    }
                                }
                            )
                            AccessibleBigButton(
                                text = stringResource(R.string.accessible_timeline_undo),
                                onClick = { undoLastChange() },
                                outlined = true
                            )
                        }
                    }

                    AccessibleTimelineScreen.TEXT -> {
                        val part = selectedPart
                        if (part == null) {
                            Text(
                                text = stringResource(R.string.accessible_timeline_part_gone),
                                color = semanticColors.text,
                                style = MaterialTheme.typography.bodyLarge
                            )
                        } else {
                            OutlinedTextField(
                                value = textInput,
                                onValueChange = { textInput = it },
                                label = {
                                    Text(
                                        stringResource(
                                            R.string.accessible_timeline_text_field_label
                                        )
                                    )
                                },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(min = 56.dp)
                            )
                            AccessibleBigButton(
                                text = stringResource(R.string.accessible_timeline_text_confirm),
                                enabled = textInput.isNotBlank(),
                                onClick = {
                                    val clip = freshClip(part.clip.id)?.second ?: part.clip
                                    viewModel.addTextOverlay(
                                        TextOverlay(
                                            text = textInput.trim(),
                                            startTimeMs = clip.timelineStartMs,
                                            endTimeMs = clip.timelineEndMs
                                        )
                                    )
                                    announcement = context.getString(
                                        R.string.accessible_timeline_text_added,
                                        part.number,
                                        spoken(clip.timelineStartMs),
                                        spoken(clip.timelineEndMs)
                                    )
                                    textInput = ""
                                    screen = AccessibleTimelineScreen.PART
                                }
                            )
                        }
                    }

                    AccessibleTimelineScreen.EFFECTS -> {
                        val part = selectedPart
                        if (part == null) {
                            Text(
                                text = stringResource(R.string.accessible_timeline_part_gone),
                                color = semanticColors.text,
                                style = MaterialTheme.typography.bodyLarge
                            )
                        } else {
                            Text(
                                text = stringResource(R.string.accessible_timeline_effects_intro),
                                color = semanticColors.subtext,
                                style = MaterialTheme.typography.bodyLarge
                            )
                            genericAddableEffectTypes
                                .filter {
                                    it.category == EffectCategory.COLOR ||
                                        it.category == EffectCategory.FILTER
                                }
                                .forEach { effectType ->
                                    val applied = part.clip.effects
                                        .firstOrNull { it.type == effectType }
                                    val effectName = effectNameRes(effectType)
                                        ?.let { stringResource(it) }
                                        ?: effectType.displayName
                                    AccessibleBigButton(
                                        text = stringResource(
                                            if (applied != null) {
                                                R.string.accessible_timeline_effect_remove
                                            } else {
                                                R.string.accessible_timeline_effect_apply
                                            },
                                            effectName, part.number
                                        ),
                                        outlined = applied == null,
                                        onClick = {
                                            if (applied != null) {
                                                viewModel.removeEffect(part.clip.id, applied.id)
                                                announcement = context.getString(
                                                    R.string.accessible_timeline_effect_removed,
                                                    effectName, part.number
                                                )
                                            } else {
                                                viewModel.addEffect(
                                                    part.clip.id,
                                                    Effect(
                                                        type = effectType,
                                                        params = EffectType
                                                            .defaultParams(effectType)
                                                    )
                                                )
                                                announcement = context.getString(
                                                    R.string.accessible_timeline_effect_applied,
                                                    effectName, part.number
                                                )
                                            }
                                        }
                                    )
                                }
                        }
                    }

                    AccessibleTimelineScreen.CUT -> {
                        Text(
                            text = stringResource(R.string.accessible_cut_intro),
                            color = semanticColors.subtext,
                            style = MaterialTheme.typography.bodyLarge
                        )
                        OutlinedTextField(
                            value = cutInput,
                            onValueChange = { cutInput = it },
                            label = { Text(stringResource(R.string.accessible_cut_field)) },
                            modifier = Modifier.fillMaxWidth().heightIn(min = 56.dp)
                        )
                        AccessibleBigButton(
                            text = stringResource(R.string.accessible_cut_check),
                            enabled = cutInput.isNotBlank(),
                            onClick = {
                                val parsed = parseAccessibleCutRange(cutInput)
                                when {
                                    parsed == null -> announcement = context.getString(
                                        R.string.accessible_cut_invalid
                                    )
                                    parsed.first >= state.totalDurationMs ->
                                        announcement = context.getString(
                                            R.string.accessible_cut_beyond,
                                            spoken(state.totalDurationMs)
                                        )
                                    else -> {
                                        cutRange = parsed.first to
                                            parsed.second.coerceAtMost(state.totalDurationMs)
                                        announcement = context.getString(
                                            R.string.accessible_cut_confirm_text,
                                            spoken(cutRange!!.first), spoken(cutRange!!.second),
                                            spoken(cutRange!!.second - cutRange!!.first)
                                        )
                                        screen = AccessibleTimelineScreen.CUT_CONFIRM
                                    }
                                }
                            }
                        )
                    }

                    AccessibleTimelineScreen.CUT_CONFIRM -> {
                        val range = cutRange
                        if (range == null) {
                            Text(
                                text = stringResource(R.string.accessible_cut_invalid),
                                color = semanticColors.text,
                                style = MaterialTheme.typography.bodyLarge
                            )
                        } else {
                            Text(
                                text = stringResource(
                                    R.string.accessible_cut_confirm_text,
                                    spoken(range.first), spoken(range.second),
                                    spoken(range.second - range.first)
                                ),
                                color = semanticColors.text,
                                style = MaterialTheme.typography.bodyLarge
                            )
                            AccessibleBigButton(
                                text = stringResource(R.string.accessible_cut_play),
                                onClick = {
                                    viewModel.playTimelineRange(range.first, range.second)
                                    announcement = context.getString(
                                        R.string.accessible_cut_play
                                    )
                                }
                            )
                            AccessibleBigButton(
                                text = stringResource(R.string.accessible_cut_confirm),
                                onClick = {
                                    viewModel.stopTimelineRangePlayback()
                                    val done = viewModel.accessibleCutRange(
                                        range.first, range.second
                                    )
                                    announcement = if (done) {
                                        context.getString(
                                            R.string.accessible_cut_done,
                                            spoken(range.first), spoken(range.second),
                                            spoken(viewModel.state.value.totalDurationMs)
                                        )
                                    } else {
                                        context.getString(R.string.accessible_cut_failed)
                                    }
                                    if (done) {
                                        cutRange = null
                                        cutInput = ""
                                        screen = AccessibleTimelineScreen.CATEGORIES
                                    }
                                }
                            )
                            AccessibleBigButton(
                                text = stringResource(R.string.accessible_cut_cancel),
                                onClick = {
                                    viewModel.stopTimelineRangePlayback()
                                    screen = AccessibleTimelineScreen.CUT
                                },
                                outlined = true
                            )
                            AccessibleBigButton(
                                text = stringResource(R.string.accessible_timeline_undo),
                                onClick = { undoLastChange() },
                                outlined = true
                            )
                        }
                    }

                    AccessibleTimelineScreen.MODELS -> {
                        Text(
                            text = stringResource(
                                R.string.accessible_models_intro,
                                state.project.aspectRatio.label
                            ),
                            color = semanticColors.subtext,
                            style = MaterialTheme.typography.bodyLarge
                        )
                        listOf(
                            Triple(
                                R.string.accessible_model_tiktok, "TikTok",
                                AspectRatio.RATIO_9_16
                            ),
                            Triple(
                                R.string.accessible_model_youtube, "YouTube",
                                AspectRatio.RATIO_16_9
                            ),
                            Triple(
                                R.string.accessible_model_whatsapp, "WhatsApp",
                                AspectRatio.RATIO_9_16
                            ),
                            Triple(
                                R.string.accessible_model_square,
                                context.getString(R.string.accessible_model_square),
                                AspectRatio.RATIO_1_1
                            )
                        ).forEach { (labelRes, modelName, aspect) ->
                            AccessibleBigButton(
                                text = stringResource(labelRes),
                                outlined = state.project.aspectRatio != aspect,
                                onClick = {
                                    viewModel.updateProjectAspect(aspect)
                                    announcement = context.getString(
                                        R.string.accessible_model_applied,
                                        modelName, aspect.label
                                    )
                                }
                            )
                        }
                    }

                    AccessibleTimelineScreen.OVERLAY -> {
                        Text(
                            text = stringResource(R.string.accessible_overlay_intro),
                            color = semanticColors.subtext,
                            style = MaterialTheme.typography.bodyLarge
                        )
                        AccessibleBigButton(
                            text = stringResource(R.string.accessible_overlay_add),
                            onClick = {
                                pendingOverlayWholeVideo = true
                                imageLauncher.launch(arrayOf("image/*"))
                            }
                        )
                        if (state.imageOverlays.isEmpty()) {
                            Text(
                                text = stringResource(R.string.accessible_overlay_none),
                                color = semanticColors.text,
                                style = MaterialTheme.typography.bodyLarge
                            )
                        } else {
                            state.imageOverlays.forEachIndexed { index, overlay ->
                                val name = accessibleDisplayName(context, overlay.sourceUri)
                                    ?: context.getString(
                                        R.string.accessible_image_name_fallback
                                    )
                                AccessibleBigButton(
                                    text = stringResource(
                                        R.string.accessible_overlay_item_full,
                                        index + 1, name,
                                        spoken(overlay.startTimeMs), spoken(overlay.endTimeMs),
                                        spoken(overlay.endTimeMs - overlay.startTimeMs),
                                        (overlay.scale * 100f).roundToInt(),
                                        (overlay.opacity * 100f).roundToInt()
                                    ),
                                    onClick = {
                                        selectedOverlayId = overlay.id
                                        screen = AccessibleTimelineScreen.OVERLAY_ITEM
                                    }
                                )
                            }
                        }
                    }

                    AccessibleTimelineScreen.OVERLAY_ITEM -> {
                        val overlay = state.imageOverlays
                            .firstOrNull { it.id == selectedOverlayId }
                        if (overlay == null) {
                            Text(
                                text = stringResource(R.string.accessible_overlay_none),
                                color = semanticColors.text,
                                style = MaterialTheme.typography.bodyLarge
                            )
                        } else {
                            val name = accessibleDisplayName(context, overlay.sourceUri)
                                ?: context.getString(R.string.accessible_image_name_fallback)
                            Text(
                                text = name,
                                color = semanticColors.text,
                                style = MaterialTheme.typography.titleMedium
                            )
                            Text(
                                text = stringResource(
                                    R.string.accessible_overlay_duration_info,
                                    name,
                                    spoken(overlay.startTimeMs),
                                    spoken(overlay.endTimeMs),
                                    spoken(overlay.endTimeMs - overlay.startTimeMs),
                                    (overlay.scale * 100f).roundToInt(),
                                    (overlay.opacity * 100f).roundToInt()
                                ),
                                color = semanticColors.subtext,
                                style = MaterialTheme.typography.bodyLarge
                            )
                            var sizePercent by remember(overlay.id) {
                                mutableFloatStateOf(overlay.scale * 100f)
                            }
                            var posX by remember(overlay.id) {
                                mutableFloatStateOf(overlay.positionX * 100f)
                            }
                            var posY by remember(overlay.id) {
                                mutableFloatStateOf(overlay.positionY * 100f)
                            }
                            var opacityPercent by remember(overlay.id) {
                                mutableFloatStateOf(overlay.opacity * 100f)
                            }
                            var rotationDegrees by remember(overlay.id) {
                                mutableFloatStateOf(overlay.rotation)
                            }
                            val sizeLabel = stringResource(
                                R.string.accessible_overlay_size_slider
                            )
                            AccessibleSlider(
                                label = sizeLabel,
                                valueText = stringResource(
                                    R.string.accessible_slider_value_percent,
                                    sizeLabel, sizePercent.roundToInt()
                                ),
                                value = sizePercent,
                                valueRange = 10f..200f,
                                steps = 37,
                                onValueChange = { sizePercent = it },
                                onValueChangeFinished = {
                                    viewModel.updateImageOverlay(
                                        overlay.id, scale = sizePercent / 100f
                                    )
                                    announcement = context.getString(
                                        R.string.accessible_slider_value_percent,
                                        sizeLabel, sizePercent.roundToInt()
                                    )
                                }
                            )
                            val xLabel = stringResource(R.string.accessible_overlay_x_slider)
                            AccessibleSlider(
                                label = xLabel,
                                valueText = stringResource(
                                    R.string.accessible_slider_value_percent,
                                    xLabel, posX.roundToInt()
                                ),
                                value = posX,
                                valueRange = -50f..50f,
                                steps = 19,
                                onValueChange = { posX = it },
                                onValueChangeFinished = {
                                    viewModel.updateImageOverlay(
                                        overlay.id, positionX = posX / 100f
                                    )
                                    announcement = context.getString(
                                        R.string.accessible_slider_value_percent,
                                        xLabel, posX.roundToInt()
                                    )
                                }
                            )
                            val yLabel = stringResource(R.string.accessible_overlay_y_slider)
                            AccessibleSlider(
                                label = yLabel,
                                valueText = stringResource(
                                    R.string.accessible_slider_value_percent,
                                    yLabel, posY.roundToInt()
                                ),
                                value = posY,
                                valueRange = -50f..50f,
                                steps = 19,
                                onValueChange = { posY = it },
                                onValueChangeFinished = {
                                    viewModel.updateImageOverlay(
                                        overlay.id, positionY = posY / 100f
                                    )
                                    announcement = context.getString(
                                        R.string.accessible_slider_value_percent,
                                        yLabel, posY.roundToInt()
                                    )
                                }
                            )
                            val opacityLabel = stringResource(
                                R.string.accessible_overlay_opacity_slider
                            )
                            AccessibleSlider(
                                label = opacityLabel,
                                valueText = stringResource(
                                    R.string.accessible_slider_value_percent,
                                    opacityLabel, opacityPercent.roundToInt()
                                ),
                                value = opacityPercent,
                                valueRange = 0f..100f,
                                steps = 19,
                                onValueChange = { opacityPercent = it },
                                onValueChangeFinished = {
                                    viewModel.updateImageOverlay(
                                        overlay.id, opacity = opacityPercent / 100f
                                    )
                                    announcement = context.getString(
                                        R.string.accessible_slider_value_percent,
                                        opacityLabel, opacityPercent.roundToInt()
                                    )
                                }
                            )
                            val rotationLabel = stringResource(
                                R.string.accessible_overlay_rotation_slider
                            )
                            AccessibleSlider(
                                label = rotationLabel,
                                valueText = stringResource(
                                    R.string.accessible_overlay_rotation_set,
                                    rotationDegrees.roundToInt()
                                ),
                                value = rotationDegrees,
                                valueRange = -180f..180f,
                                steps = 35,
                                onValueChange = { rotationDegrees = it },
                                onValueChangeFinished = {
                                    viewModel.updateImageOverlay(
                                        overlay.id, rotation = rotationDegrees
                                    )
                                    announcement = context.getString(
                                        R.string.accessible_overlay_rotation_set,
                                        rotationDegrees.roundToInt()
                                    )
                                }
                            )
                            fun shiftOverlayRange(startDeltaMs: Long, endDeltaMs: Long) {
                                val newStart = overlay.startTimeMs + startDeltaMs
                                val newEnd = overlay.endTimeMs + endDeltaMs
                                if (newStart < 0L || newEnd - newStart < 1000L) {
                                    announcement = context.getString(
                                        R.string.accessible_overlay_range_blocked
                                    )
                                    return
                                }
                                viewModel.accessibleSetImageOverlayRange(
                                    overlay.id, newStart, newEnd
                                )
                                announcement = context.getString(
                                    R.string.accessible_overlay_range_set,
                                    name, spoken(newStart), spoken(newEnd),
                                    spoken(newEnd - newStart)
                                )
                            }
                            AccessibleBigButton(
                                text = stringResource(
                                    R.string.accessible_overlay_start_earlier
                                ),
                                onClick = { shiftOverlayRange(-1000L, 0L) },
                                outlined = true
                            )
                            AccessibleBigButton(
                                text = stringResource(
                                    R.string.accessible_overlay_start_later
                                ),
                                onClick = { shiftOverlayRange(1000L, 0L) },
                                outlined = true
                            )
                            AccessibleBigButton(
                                text = stringResource(
                                    R.string.accessible_overlay_end_earlier
                                ),
                                onClick = { shiftOverlayRange(0L, -1000L) },
                                outlined = true
                            )
                            AccessibleBigButton(
                                text = stringResource(
                                    R.string.accessible_overlay_end_later
                                ),
                                onClick = { shiftOverlayRange(0L, 1000L) },
                                outlined = true
                            )
                            AccessibleBigButton(
                                text = stringResource(
                                    R.string.accessible_overlay_center
                                ),
                                onClick = {
                                    posX = 0f
                                    posY = 0f
                                    viewModel.updateImageOverlay(
                                        overlay.id, positionX = 0f, positionY = 0f
                                    )
                                    announcement = context.getString(
                                        R.string.accessible_overlay_centered
                                    )
                                },
                                outlined = true
                            )
                            AccessibleBigButton(
                                text = stringResource(
                                    R.string.accessible_overlay_full_duration
                                ),
                                onClick = {
                                    viewModel.accessibleSetImageOverlayRange(
                                        overlay.id, 0L,
                                        state.totalDurationMs.coerceAtLeast(1000L)
                                    )
                                    announcement = context.getString(
                                        R.string.accessible_overlay_added,
                                        name, videoDisplayName()
                                    )
                                }
                            )
                            AccessibleBigButton(
                                text = stringResource(R.string.accessible_overlay_full_size),
                                onClick = {
                                    sizePercent = 100f
                                    posX = 0f
                                    posY = 0f
                                    viewModel.updateImageOverlay(
                                        overlay.id,
                                        positionX = 0f, positionY = 0f, scale = 1f
                                    )
                                    announcement = context.getString(
                                        R.string.accessible_slider_value_percent,
                                        sizeLabel, 100
                                    )
                                }
                            )
                            AccessibleBigButton(
                                text = stringResource(R.string.accessible_overlay_remove),
                                onClick = {
                                    viewModel.removeImageOverlay(overlay.id)
                                    announcement = context.getString(
                                        R.string.accessible_overlay_removed
                                    )
                                    screen = AccessibleTimelineScreen.OVERLAY
                                },
                                outlined = true
                            )
                        }
                    }

                    AccessibleTimelineScreen.BACKGROUND -> {
                        val part = selectedPart
                        if (part == null) {
                            Text(
                                text = stringResource(R.string.accessible_choose_part_first),
                                color = semanticColors.text,
                                style = MaterialTheme.typography.bodyLarge
                            )
                        } else {
                            val clip = freshClip(part.clip.id)?.second ?: part.clip
                            val clipName = clip.name?.takeIf { it.isNotBlank() }
                                ?: accessibleDisplayName(context, clip.sourceUri)
                                ?: stringResource(R.string.accessible_video_name_fallback)
                            Text(
                                text = stringResource(
                                    R.string.accessible_background_intro,
                                    part.number, clipName
                                ),
                                color = semanticColors.subtext,
                                style = MaterialTheme.typography.bodyLarge
                            )
                            val bgEffect = clip.effects.firstOrNull {
                                it.type == EffectType.BG_REMOVAL
                            }
                            val chromaEffect = clip.effects.firstOrNull {
                                it.type == EffectType.CHROMA_KEY
                            }
                            Text(
                                text = when {
                                    bgEffect != null -> stringResource(
                                        R.string.accessible_background_state_ai,
                                        ((bgEffect.params["threshold"] ?: 0.5f) * 100f)
                                            .roundToInt()
                                    )
                                    chromaEffect != null -> stringResource(
                                        R.string.accessible_background_state_chroma
                                    )
                                    else -> stringResource(
                                        R.string.accessible_background_state_none
                                    )
                                },
                                color = semanticColors.text,
                                style = MaterialTheme.typography.bodyLarge,
                                modifier = Modifier.semantics {
                                    liveRegion = LiveRegionMode.Polite
                                }
                            )
                            when (segmentationState) {
                                SegmentationModelState.READY -> Text(
                                    text = stringResource(
                                        R.string.accessible_background_model_ready
                                    ),
                                    color = semanticColors.subtext,
                                    style = MaterialTheme.typography.bodyLarge
                                )
                                SegmentationModelState.DOWNLOADING -> Text(
                                    text = stringResource(
                                        R.string.accessible_background_model_downloading
                                    ),
                                    color = semanticColors.subtext,
                                    style = MaterialTheme.typography.bodyLarge,
                                    modifier = Modifier.semantics {
                                        liveRegion = LiveRegionMode.Polite
                                    }
                                )
                                SegmentationModelState.ERROR -> {
                                    Text(
                                        text = stringResource(
                                            R.string.accessible_background_model_error
                                        ),
                                        color = semanticColors.text,
                                        style = MaterialTheme.typography.bodyLarge
                                    )
                                    AccessibleBigButton(
                                        text = stringResource(
                                            R.string.accessible_background_model_download
                                        ),
                                        onClick = {
                                            viewModel.downloadSegmentationModel()
                                            announcement = context.getString(
                                                R.string.accessible_background_model_downloading
                                            )
                                        }
                                    )
                                }
                                SegmentationModelState.NOT_DOWNLOADED -> {
                                    Text(
                                        text = stringResource(
                                            R.string.accessible_background_model_missing
                                        ),
                                        color = semanticColors.subtext,
                                        style = MaterialTheme.typography.bodyLarge
                                    )
                                    AccessibleBigButton(
                                        text = stringResource(
                                            R.string.accessible_background_model_download
                                        ),
                                        onClick = {
                                            viewModel.downloadSegmentationModel()
                                            announcement = context.getString(
                                                R.string.accessible_background_model_downloading
                                            )
                                        }
                                    )
                                }
                            }
                            AccessibleBigButton(
                                text = stringResource(
                                    R.string.accessible_background_remove
                                ),
                                onClick = {
                                    viewModel.selectClip(clip.id, part.track.id)
                                    announcement = context.getString(
                                        R.string.accessible_background_processing
                                    )
                                    viewModel.runAiTool("remove_bg")
                                }
                            )
                            AccessibleBigButton(
                                text = stringResource(
                                    R.string.accessible_background_replace
                                ),
                                onClick = {
                                    viewModel.selectClip(clip.id, part.track.id)
                                    announcement = context.getString(
                                        R.string.accessible_background_processing
                                    )
                                    viewModel.runAiTool("bg_replace")
                                }
                            )
                            if (bgEffect != null) {
                                var thresholdPercent by remember(bgEffect.id) {
                                    mutableFloatStateOf(
                                        (bgEffect.params["threshold"] ?: 0.5f) * 100f
                                    )
                                }
                                val thresholdLabel = stringResource(
                                    R.string.accessible_background_threshold_slider
                                )
                                AccessibleSlider(
                                    label = thresholdLabel,
                                    valueText = stringResource(
                                        R.string.accessible_slider_value_percent,
                                        thresholdLabel, thresholdPercent.roundToInt()
                                    ),
                                    value = thresholdPercent,
                                    valueRange = 10f..90f,
                                    steps = 15,
                                    onValueChange = { thresholdPercent = it },
                                    onValueChangeFinished = {
                                        viewModel.beginEffectAdjust()
                                        viewModel.updateEffect(
                                            clip.id, bgEffect.id,
                                            bgEffect.params +
                                                ("threshold" to thresholdPercent / 100f)
                                        )
                                        viewModel.endEffectAdjust()
                                        announcement = context.getString(
                                            R.string.accessible_slider_value_percent,
                                            thresholdLabel, thresholdPercent.roundToInt()
                                        )
                                    }
                                )
                            }
                            if (chromaEffect != null) {
                                val chromaSliders = listOf(
                                    Triple(
                                        "similarity",
                                        R.string.accessible_background_similarity_slider,
                                        100f
                                    ),
                                    Triple(
                                        "smoothness",
                                        R.string.accessible_background_smoothness_slider,
                                        50f
                                    ),
                                    Triple(
                                        "spill",
                                        R.string.accessible_background_spill_slider,
                                        100f
                                    )
                                )
                                chromaSliders.forEach { (param, labelRes, maxPercent) ->
                                    var percent by remember(chromaEffect.id, param) {
                                        mutableFloatStateOf(
                                            (chromaEffect.params[param] ?: 0.1f) * 100f
                                        )
                                    }
                                    val label = stringResource(labelRes)
                                    AccessibleSlider(
                                        label = label,
                                        valueText = stringResource(
                                            R.string.accessible_slider_value_percent,
                                            label, percent.roundToInt()
                                        ),
                                        value = percent.coerceIn(0f, maxPercent),
                                        valueRange = 0f..maxPercent,
                                        steps = 19,
                                        onValueChange = { percent = it },
                                        onValueChangeFinished = {
                                            viewModel.beginEffectAdjust()
                                            viewModel.updateEffect(
                                                clip.id, chromaEffect.id,
                                                chromaEffect.params +
                                                    (param to percent / 100f)
                                            )
                                            viewModel.endEffectAdjust()
                                            announcement = context.getString(
                                                R.string.accessible_slider_value_percent,
                                                label, percent.roundToInt()
                                            )
                                        }
                                    )
                                }
                            }
                            if (bgEffect != null || chromaEffect != null) {
                                AccessibleBigButton(
                                    text = stringResource(
                                        R.string.accessible_background_clear
                                    ),
                                    onClick = {
                                        bgEffect?.let {
                                            viewModel.removeEffect(clip.id, it.id)
                                        }
                                        chromaEffect?.let {
                                            viewModel.removeEffect(clip.id, it.id)
                                        }
                                        announcement = context.getString(
                                            R.string.accessible_background_cleared,
                                            part.number
                                        )
                                    },
                                    outlined = true
                                )
                            }
                            AccessibleBigButton(
                                text = stringResource(
                                    if (rangePlayback?.clipId == clip.id) {
                                        R.string.accessible_timeline_pause_part
                                    } else {
                                        R.string.accessible_timeline_play_part
                                    },
                                    part.number
                                ),
                                onClick = { togglePlayPart(part) },
                                outlined = true
                            )
                            AccessibleBigButton(
                                text = stringResource(R.string.accessible_timeline_undo),
                                onClick = { undoLastChange() },
                                outlined = true
                            )
                        }
                    }

                    AccessibleTimelineScreen.CURVES -> {
                        val part = selectedPart
                        if (part == null) {
                            Text(
                                text = stringResource(R.string.accessible_choose_part_first),
                                color = semanticColors.text,
                                style = MaterialTheme.typography.bodyLarge
                            )
                        } else {
                            Text(
                                text = stringResource(
                                    R.string.accessible_curves_intro, part.number
                                ),
                                color = semanticColors.subtext,
                                style = MaterialTheme.typography.bodyLarge
                            )
                            val curve = part.clip.speedCurve
                            var speedStart by remember(part.clip.id) {
                                mutableFloatStateOf(
                                    curve?.points?.firstOrNull()?.speed ?: part.clip.speed
                                )
                            }
                            var speedMiddle by remember(part.clip.id) {
                                mutableFloatStateOf(
                                    curve?.getSpeedAt(
                                        (part.clip.trimEndMs - part.clip.trimStartMs) / 2L,
                                        (part.clip.trimEndMs - part.clip.trimStartMs)
                                            .coerceAtLeast(1L)
                                    ) ?: part.clip.speed
                                )
                            }
                            var speedEnd by remember(part.clip.id) {
                                mutableFloatStateOf(
                                    curve?.points?.lastOrNull()?.speed ?: part.clip.speed
                                )
                            }
                            fun speedText(label: String, value: Float): String =
                                context.getString(
                                    R.string.accessible_slider_value,
                                    label,
                                    String.format(
                                        java.util.Locale("pt", "BR"), "%.2f×", value
                                    )
                                )
                            val startLabel = stringResource(R.string.accessible_speed_start)
                            AccessibleSlider(
                                label = startLabel,
                                valueText = speedText(startLabel, speedStart),
                                value = speedStart,
                                valueRange = 0.25f..2f,
                                steps = 6,
                                onValueChange = { speedStart = it },
                                onValueChangeFinished = {
                                    announcement = speedText(startLabel, speedStart)
                                }
                            )
                            val middleLabel = stringResource(R.string.accessible_speed_middle)
                            AccessibleSlider(
                                label = middleLabel,
                                valueText = speedText(middleLabel, speedMiddle),
                                value = speedMiddle,
                                valueRange = 0.25f..2f,
                                steps = 6,
                                onValueChange = { speedMiddle = it },
                                onValueChangeFinished = {
                                    announcement = speedText(middleLabel, speedMiddle)
                                }
                            )
                            val endLabel = stringResource(R.string.accessible_speed_end)
                            AccessibleSlider(
                                label = endLabel,
                                valueText = speedText(endLabel, speedEnd),
                                value = speedEnd,
                                valueRange = 0.25f..2f,
                                steps = 6,
                                onValueChange = { speedEnd = it },
                                onValueChangeFinished = {
                                    announcement = speedText(endLabel, speedEnd)
                                }
                            )
                            AccessibleBigButton(
                                text = stringResource(R.string.accessible_speed_apply),
                                onClick = {
                                    viewModel.accessibleSetSpeedCurve(
                                        part.clip.id, speedStart, speedMiddle, speedEnd
                                    )
                                    announcement = context.getString(
                                        R.string.accessible_speed_applied, part.number,
                                        String.format(
                                            java.util.Locale("pt", "BR"), "%.2f×", speedStart
                                        ),
                                        String.format(
                                            java.util.Locale("pt", "BR"), "%.2f×", speedMiddle
                                        ),
                                        String.format(
                                            java.util.Locale("pt", "BR"), "%.2f×", speedEnd
                                        )
                                    )
                                }
                            )
                            AccessibleBigButton(
                                text = stringResource(R.string.accessible_speed_clear),
                                onClick = {
                                    viewModel.accessibleClearSpeedCurve(part.clip.id)
                                    speedStart = 1f
                                    speedMiddle = 1f
                                    speedEnd = 1f
                                    announcement = context.getString(
                                        R.string.accessible_speed_cleared, part.number
                                    )
                                },
                                outlined = true
                            )
                            val master = part.clip.colorGrade?.curves?.master
                            var shadows by remember(part.clip.id) {
                                mutableFloatStateOf(
                                    (master?.firstOrNull()?.y ?: 0f) * 100f
                                )
                            }
                            var midtones by remember(part.clip.id) {
                                mutableFloatStateOf(
                                    (master?.getOrNull(1)?.y ?: 0.5f) * 100f
                                )
                            }
                            var highlights by remember(part.clip.id) {
                                mutableFloatStateOf(
                                    (master?.lastOrNull()?.y ?: 1f) * 100f
                                )
                            }
                            val shadowsLabel = stringResource(
                                R.string.accessible_color_shadows
                            )
                            AccessibleSlider(
                                label = shadowsLabel,
                                valueText = stringResource(
                                    R.string.accessible_slider_value_percent,
                                    shadowsLabel, shadows.roundToInt()
                                ),
                                value = shadows,
                                valueRange = 0f..100f,
                                steps = 19,
                                onValueChange = { shadows = it },
                                onValueChangeFinished = {
                                    announcement = context.getString(
                                        R.string.accessible_slider_value_percent,
                                        shadowsLabel, shadows.roundToInt()
                                    )
                                }
                            )
                            val midtonesLabel = stringResource(
                                R.string.accessible_color_midtones
                            )
                            AccessibleSlider(
                                label = midtonesLabel,
                                valueText = stringResource(
                                    R.string.accessible_slider_value_percent,
                                    midtonesLabel, midtones.roundToInt()
                                ),
                                value = midtones,
                                valueRange = 0f..100f,
                                steps = 19,
                                onValueChange = { midtones = it },
                                onValueChangeFinished = {
                                    announcement = context.getString(
                                        R.string.accessible_slider_value_percent,
                                        midtonesLabel, midtones.roundToInt()
                                    )
                                }
                            )
                            val highlightsLabel = stringResource(
                                R.string.accessible_color_highlights
                            )
                            AccessibleSlider(
                                label = highlightsLabel,
                                valueText = stringResource(
                                    R.string.accessible_slider_value_percent,
                                    highlightsLabel, highlights.roundToInt()
                                ),
                                value = highlights,
                                valueRange = 0f..100f,
                                steps = 19,
                                onValueChange = { highlights = it },
                                onValueChangeFinished = {
                                    announcement = context.getString(
                                        R.string.accessible_slider_value_percent,
                                        highlightsLabel, highlights.roundToInt()
                                    )
                                }
                            )
                            AccessibleBigButton(
                                text = stringResource(R.string.accessible_color_apply),
                                onClick = {
                                    viewModel.accessibleSetColorCurve(
                                        part.clip.id,
                                        shadows / 100f, midtones / 100f, highlights / 100f
                                    )
                                    announcement = context.getString(
                                        R.string.accessible_color_applied, part.number
                                    )
                                }
                            )
                            AccessibleBigButton(
                                text = stringResource(R.string.accessible_color_clear),
                                onClick = {
                                    viewModel.accessibleClearColorGrade(part.clip.id)
                                    shadows = 0f
                                    midtones = 50f
                                    highlights = 100f
                                    announcement = context.getString(
                                        R.string.accessible_color_cleared, part.number
                                    )
                                },
                                outlined = true
                            )
                        }
                    }

                    AccessibleTimelineScreen.CAPTIONS -> {
                        val part = selectedPart
                        if (part == null) {
                            Text(
                                text = stringResource(R.string.accessible_choose_part_first),
                                color = semanticColors.text,
                                style = MaterialTheme.typography.bodyLarge
                            )
                        } else {
                            Text(
                                text = stringResource(
                                    R.string.accessible_captions_intro, part.number
                                ),
                                color = semanticColors.subtext,
                                style = MaterialTheme.typography.bodyLarge
                            )
                            if (part.clip.captions.isEmpty()) {
                                Text(
                                    text = stringResource(R.string.accessible_captions_none),
                                    color = semanticColors.text,
                                    style = MaterialTheme.typography.bodyLarge
                                )
                            } else {
                                part.clip.captions
                                    .sortedBy { it.startTimeMs }
                                    .forEachIndexed { index, caption ->
                                        AccessibleBigButton(
                                            text = stringResource(
                                                R.string.accessible_caption_item,
                                                index + 1,
                                                spoken(
                                                    part.clip.timelineStartMs + caption.startTimeMs
                                                ),
                                                spoken(
                                                    part.clip.timelineStartMs + caption.endTimeMs
                                                ),
                                                caption.text
                                            ),
                                            onClick = {
                                                selectedCaptionId = caption.id
                                                captionInput = caption.text
                                                screen = AccessibleTimelineScreen.CAPTION_ITEM
                                            }
                                        )
                                    }
                            }
                            OutlinedTextField(
                                value = newCaptionInput,
                                onValueChange = { newCaptionInput = it },
                                label = {
                                    Text(stringResource(R.string.accessible_caption_edit_field))
                                },
                                modifier = Modifier.fillMaxWidth().heightIn(min = 56.dp)
                            )
                            AccessibleBigButton(
                                text = stringResource(R.string.accessible_caption_add),
                                enabled = newCaptionInput.isNotBlank(),
                                onClick = {
                                    viewModel.selectClip(part.clip.id, part.track.id)
                                    viewModel.addCaption(
                                        Caption(
                                            text = newCaptionInput.trim(),
                                            startTimeMs = 0L,
                                            endTimeMs = part.clip.durationMs
                                        )
                                    )
                                    announcement = context.getString(
                                        R.string.accessible_caption_added, part.number
                                    )
                                    newCaptionInput = ""
                                }
                            )
                        }
                    }

                    AccessibleTimelineScreen.CAPTION_ITEM -> {
                        val part = selectedPart
                        val caption = part?.clip?.captions
                            ?.firstOrNull { it.id == selectedCaptionId }
                        if (part == null || caption == null) {
                            Text(
                                text = stringResource(R.string.accessible_captions_none),
                                color = semanticColors.text,
                                style = MaterialTheme.typography.bodyLarge
                            )
                        } else {
                            Text(
                                text = stringResource(
                                    R.string.accessible_caption_item, 1,
                                    spoken(part.clip.timelineStartMs + caption.startTimeMs),
                                    spoken(part.clip.timelineStartMs + caption.endTimeMs),
                                    caption.text
                                ),
                                color = semanticColors.text,
                                style = MaterialTheme.typography.bodyLarge
                            )
                            AccessibleBigButton(
                                text = stringResource(R.string.accessible_caption_play),
                                onClick = {
                                    viewModel.playTimelineRange(
                                        part.clip.timelineStartMs + caption.startTimeMs,
                                        part.clip.timelineStartMs + caption.endTimeMs,
                                        part.clip.id
                                    )
                                }
                            )
                            OutlinedTextField(
                                value = captionInput,
                                onValueChange = { captionInput = it },
                                label = {
                                    Text(stringResource(R.string.accessible_caption_edit_field))
                                },
                                modifier = Modifier.fillMaxWidth().heightIn(min = 56.dp)
                            )
                            AccessibleBigButton(
                                text = stringResource(R.string.accessible_caption_save),
                                enabled = captionInput.isNotBlank(),
                                onClick = {
                                    viewModel.selectClip(part.clip.id, part.track.id)
                                    viewModel.updateCaption(
                                        caption.copy(text = captionInput.trim())
                                    )
                                    announcement = context.getString(
                                        R.string.accessible_caption_saved
                                    )
                                }
                            )
                            AccessibleBigButton(
                                text = stringResource(
                                    R.string.accessible_caption_shift_earlier
                                ),
                                onClick = {
                                    val shift = minOf(1000L, caption.startTimeMs)
                                    viewModel.selectClip(part.clip.id, part.track.id)
                                    viewModel.updateCaption(
                                        caption.copy(
                                            startTimeMs = caption.startTimeMs - shift,
                                            endTimeMs = caption.endTimeMs - shift
                                        )
                                    )
                                    announcement = context.getString(
                                        R.string.accessible_caption_shifted,
                                        spoken(
                                            part.clip.timelineStartMs +
                                                caption.startTimeMs - shift
                                        ),
                                        spoken(
                                            part.clip.timelineStartMs +
                                                caption.endTimeMs - shift
                                        )
                                    )
                                },
                                outlined = true
                            )
                            AccessibleBigButton(
                                text = stringResource(R.string.accessible_caption_shift_later),
                                onClick = {
                                    val maxShift = (part.clip.durationMs - caption.endTimeMs)
                                        .coerceAtLeast(0L)
                                    val shift = minOf(1000L, maxShift)
                                    viewModel.selectClip(part.clip.id, part.track.id)
                                    viewModel.updateCaption(
                                        caption.copy(
                                            startTimeMs = caption.startTimeMs + shift,
                                            endTimeMs = caption.endTimeMs + shift
                                        )
                                    )
                                    announcement = context.getString(
                                        R.string.accessible_caption_shifted,
                                        spoken(
                                            part.clip.timelineStartMs +
                                                caption.startTimeMs + shift
                                        ),
                                        spoken(
                                            part.clip.timelineStartMs +
                                                caption.endTimeMs + shift
                                        )
                                    )
                                },
                                outlined = true
                            )
                            AccessibleBigButton(
                                text = stringResource(R.string.accessible_caption_remove),
                                onClick = {
                                    viewModel.selectClip(part.clip.id, part.track.id)
                                    viewModel.removeCaption(caption.id)
                                    announcement = context.getString(
                                        R.string.accessible_caption_removed
                                    )
                                    screen = AccessibleTimelineScreen.CAPTIONS
                                },
                                outlined = true
                            )
                        }
                    }

                    AccessibleTimelineScreen.INTENSITY -> {
                        val part = selectedPart
                        if (part == null) {
                            Text(
                                text = stringResource(R.string.accessible_choose_part_first),
                                color = semanticColors.text,
                                style = MaterialTheme.typography.bodyLarge
                            )
                        } else {
                            Text(
                                text = stringResource(
                                    R.string.accessible_intensity_intro, part.number
                                ),
                                color = semanticColors.subtext,
                                style = MaterialTheme.typography.bodyLarge
                            )
                            AccessibleBigButton(
                                text = stringResource(R.string.accessible_timeline_effects),
                                onClick = { screen = AccessibleTimelineScreen.EFFECTS }
                            )
                            part.clip.effects.forEach { effect ->
                                val effectName = effectNameRes(effect.type)
                                    ?.let { stringResource(it) } ?: effect.type.displayName
                                val ranges = EffectType.paramRangesForType(effect.type)
                                ranges.forEach { (paramName, range) ->
                                    val current = effect.params[paramName]
                                        ?: EffectType.defaultParams(effect.type)[paramName]
                                        ?: range.min
                                    var sliderValue by remember(effect.id, paramName) {
                                        mutableFloatStateOf(current)
                                    }
                                    val label = stringResource(
                                        R.string.accessible_effect_intensity_slider,
                                        effectName
                                    )
                                    fun valueText(value: Float): String =
                                        context.getString(
                                            R.string.accessible_slider_value,
                                            label,
                                            String.format(
                                                java.util.Locale("pt", "BR"), "%.2f", value
                                            )
                                        )
                                    AccessibleSlider(
                                        label = label,
                                        valueText = valueText(sliderValue),
                                        value = sliderValue.coerceIn(range.min, range.max),
                                        valueRange = range.min..range.max,
                                        steps = 19,
                                        onValueChange = { sliderValue = it },
                                        onValueChangeFinished = {
                                            viewModel.beginEffectAdjust()
                                            viewModel.updateEffect(
                                                part.clip.id, effect.id,
                                                effect.params + (paramName to sliderValue)
                                            )
                                            viewModel.endEffectAdjust()
                                            announcement = context.getString(
                                                R.string.accessible_effect_intensity_set,
                                                effectName,
                                                String.format(
                                                    java.util.Locale("pt", "BR"),
                                                    "%.2f", sliderValue
                                                )
                                            )
                                        }
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
