package com.novacut.editor.ui.projects

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.novacut.editor.R
import com.novacut.editor.engine.UserTemplate
import com.novacut.editor.model.*
import com.novacut.editor.ui.ClearCutTestTags
import com.novacut.editor.ui.theme.ClearCutAccents
import com.novacut.editor.ui.theme.LocalClearCutColors
import com.novacut.editor.ui.theme.ClearCutChromeIconButton
import com.novacut.editor.ui.theme.ClearCutDialogIcon
import com.novacut.editor.ui.theme.ClearCutMetricPill
import com.novacut.editor.ui.theme.ClearCutSectionHeader
import com.novacut.editor.ui.theme.ClearCutSecondaryButton
import com.novacut.editor.ui.theme.Radius
import com.novacut.editor.ui.theme.Spacing

data class ProjectTemplateUI(
    val id: String,
    val nameResId: Int,
    val descriptionResId: Int,
    val category: TemplateCategory,
    val icon: ImageVector,
    val accentColor: Color,
    val aspectRatio: AspectRatio,
    val tracks: List<TrackType>,
    val suggestedDurationResId: Int
)

val projectTemplates = listOf(
    ProjectTemplateUI(
        id = "blank", nameResId = R.string.template_blank_name, descriptionResId = R.string.template_blank_desc,
        category = TemplateCategory.BLANK, icon = Icons.Default.Add, accentColor = ClearCutAccents.Neutral,
        aspectRatio = AspectRatio.RATIO_16_9, tracks = listOf(TrackType.VIDEO, TrackType.AUDIO),
        suggestedDurationResId = R.string.template_blank_duration
    ),
    ProjectTemplateUI(
        id = "vlog", nameResId = R.string.template_vlog_name, descriptionResId = R.string.template_vlog_desc,
        category = TemplateCategory.VLOG, icon = Icons.Default.Videocam, accentColor = ClearCutAccents.Mauve,
        aspectRatio = AspectRatio.RATIO_16_9,
        tracks = listOf(TrackType.VIDEO, TrackType.VIDEO, TrackType.AUDIO, TrackType.TEXT),
        suggestedDurationResId = R.string.template_vlog_duration
    ),
    ProjectTemplateUI(
        id = "tutorial", nameResId = R.string.template_tutorial_name, descriptionResId = R.string.template_tutorial_desc,
        category = TemplateCategory.TUTORIAL, icon = Icons.Default.School, accentColor = ClearCutAccents.Blue,
        aspectRatio = AspectRatio.RATIO_16_9,
        tracks = listOf(TrackType.VIDEO, TrackType.OVERLAY, TrackType.AUDIO, TrackType.TEXT),
        suggestedDurationResId = R.string.template_tutorial_duration
    ),
    ProjectTemplateUI(
        id = "short_tiktok", nameResId = R.string.template_short_tiktok_name, descriptionResId = R.string.template_short_tiktok_desc,
        category = TemplateCategory.SHORT_FORM, icon = Icons.Default.PhoneAndroid, accentColor = ClearCutAccents.Red,
        aspectRatio = AspectRatio.RATIO_9_16,
        tracks = listOf(TrackType.VIDEO, TrackType.AUDIO, TrackType.TEXT),
        suggestedDurationResId = R.string.template_short_tiktok_duration
    ),
    ProjectTemplateUI(
        id = "short_reel", nameResId = R.string.template_reel_name, descriptionResId = R.string.template_reel_desc,
        category = TemplateCategory.SHORT_FORM, icon = Icons.Default.CameraRoll, accentColor = ClearCutAccents.Peach,
        aspectRatio = AspectRatio.RATIO_9_16,
        tracks = listOf(TrackType.VIDEO, TrackType.AUDIO, TrackType.AUDIO, TrackType.TEXT),
        suggestedDurationResId = R.string.template_reel_duration
    ),
    ProjectTemplateUI(
        id = "cinematic", nameResId = R.string.template_cinematic_name, descriptionResId = R.string.template_cinematic_desc,
        category = TemplateCategory.CINEMATIC, icon = Icons.Default.Movie, accentColor = ClearCutAccents.Yellow,
        aspectRatio = AspectRatio.RATIO_21_9,
        tracks = listOf(TrackType.VIDEO, TrackType.VIDEO, TrackType.AUDIO, TrackType.AUDIO, TrackType.TEXT),
        suggestedDurationResId = R.string.template_cinematic_duration
    ),
    ProjectTemplateUI(
        id = "slideshow", nameResId = R.string.template_slideshow_name, descriptionResId = R.string.template_slideshow_desc,
        category = TemplateCategory.SLIDESHOW, icon = Icons.Default.PhotoLibrary, accentColor = ClearCutAccents.Green,
        aspectRatio = AspectRatio.RATIO_16_9,
        tracks = listOf(TrackType.VIDEO, TrackType.AUDIO, TrackType.TEXT),
        suggestedDurationResId = R.string.template_slideshow_duration
    ),
    ProjectTemplateUI(
        id = "promo", nameResId = R.string.template_promo_name, descriptionResId = R.string.template_promo_desc,
        category = TemplateCategory.PROMO, icon = Icons.Default.Campaign, accentColor = ClearCutAccents.Teal,
        aspectRatio = AspectRatio.RATIO_16_9,
        tracks = listOf(TrackType.VIDEO, TrackType.OVERLAY, TrackType.AUDIO, TrackType.TEXT),
        suggestedDurationResId = R.string.template_promo_duration
    ),
    ProjectTemplateUI(
        id = "square_social", nameResId = R.string.template_square_name, descriptionResId = R.string.template_square_desc,
        category = TemplateCategory.PROMO, icon = Icons.Default.CropSquare, accentColor = ClearCutAccents.Blue,
        aspectRatio = AspectRatio.RATIO_1_1,
        tracks = listOf(TrackType.VIDEO, TrackType.AUDIO, TrackType.TEXT),
        suggestedDurationResId = R.string.template_square_duration
    )
)

/**
 * Novo Projeto, TalkBack-first: a clear vertical list of large buttons.
 * First "Importar vídeo para editar" (opens storage, creates the project
 * with the video inside), then one large button per template category,
 * then saved templates, import-template and a clear Back button.
 * Focus lands on the import button when the sheet opens, Back closes it,
 * and nothing is a grid or an expandable section.
 */
@Composable
fun ProjectTemplateSheet(
    onTemplateSelected: (ProjectTemplateUI, String) -> Unit,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
    onUserTemplateSelected: (UserTemplate) -> Unit = {},
    onDeleteUserTemplate: (String) -> Unit = {},
    onShareTemplate: (String) -> Unit = {},
    onImportTemplate: () -> Unit = {},
    userTemplates: List<UserTemplate> = emptyList(),
    onImportVideo: () -> Unit = {},
) {
    var pendingDeleteTemplate by remember { mutableStateOf<UserTemplate?>(null) }
    val importFocus = remember { FocusRequester() }
    BackHandler { onDismiss() }
    LaunchedEffect(Unit) {
        // TalkBack starts on the first action, never on a silent surface.
        runCatching { importFocus.requestFocus() }
    }

    Column(
        modifier = modifier
            .fillMaxWidth()
            .fillMaxHeight(0.92f)
            .testTag(ClearCutTestTags.TEMPLATE_SHEET)
            .navigationBarsPadding()
            .verticalScroll(rememberScrollState())
            .background(LocalClearCutColors.current.panel, RoundedCornerShape(topStart = Radius.xxl, topEnd = Radius.xxl))
            .padding(horizontal = Spacing.lg, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Text(
            stringResource(R.string.template_new_project),
            color = LocalClearCutColors.current.text,
            style = MaterialTheme.typography.headlineMedium,
            modifier = Modifier.semantics { heading() }
        )
        Text(
            stringResource(R.string.accessible_new_project_intro),
            color = LocalClearCutColors.current.subtext,
            style = MaterialTheme.typography.bodyLarge
        )

        Button(
            onClick = onImportVideo,
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 72.dp)
                .focusRequester(importFocus)
        ) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text(
                    stringResource(R.string.accessible_import_video),
                    style = MaterialTheme.typography.titleLarge
                )
                Text(
                    stringResource(R.string.accessible_import_video_desc),
                    style = MaterialTheme.typography.bodyMedium
                )
            }
        }

        Text(
            stringResource(R.string.accessible_new_project_models),
            color = LocalClearCutColors.current.text,
            style = MaterialTheme.typography.titleLarge,
            modifier = Modifier.semantics { heading() }
        )
        projectTemplates.forEach { template ->
            val templateName = stringResource(template.nameResId)
            val description = stringResource(template.descriptionResId)
            OutlinedButton(
                onClick = { onTemplateSelected(template, templateName) },
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 64.dp)
                    .then(
                        if (template.id == "blank") Modifier.testTag(ClearCutTestTags.TEMPLATE_BLANK) else Modifier
                    )
                    .semantics {
                        contentDescription = ""
                    }
            ) {
                Text(
                    text = stringResource(
                        R.string.accessible_template_button,
                        templateName, template.aspectRatio.label, description
                    ),
                    style = MaterialTheme.typography.titleMedium
                )
            }
        }

        if (userTemplates.isNotEmpty()) {
            Text(
                stringResource(R.string.template_my_templates),
                color = LocalClearCutColors.current.text,
                style = MaterialTheme.typography.titleLarge,
                modifier = Modifier.semantics { heading() }
            )
            userTemplates.forEach { ut ->
                OutlinedButton(
                    onClick = { onUserTemplateSelected(ut) },
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 64.dp)
                ) {
                    Text(
                        text = stringResource(
                            R.string.template_user_card_cd, ut.name, ut.aspectRatio.label
                        ),
                        style = MaterialTheme.typography.titleMedium
                    )
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    OutlinedButton(
                        onClick = { onShareTemplate(ut.id) },
                        modifier = Modifier.weight(1f).heightIn(min = 56.dp)
                    ) {
                        Text(stringResource(R.string.template_share_cd_format, ut.name))
                    }
                    OutlinedButton(
                        onClick = { pendingDeleteTemplate = ut },
                        modifier = Modifier.weight(1f).heightIn(min = 56.dp)
                    ) {
                        Text(stringResource(R.string.template_delete_cd_format, ut.name))
                    }
                }
            }
        }

        OutlinedButton(
            onClick = onImportTemplate,
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 64.dp)
        ) {
            Text(
                stringResource(R.string.template_import),
                style = MaterialTheme.typography.titleMedium
            )
        }

        Button(
            onClick = onDismiss,
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 64.dp)
        ) {
            Text(
                stringResource(R.string.accessible_new_project_back),
                style = MaterialTheme.typography.titleLarge
            )
        }
        Spacer(Modifier.height(12.dp))
    }

    pendingDeleteTemplate?.let { template ->
        DeleteUserTemplateDialog(
            templateName = template.name,
            onDismissRequest = { pendingDeleteTemplate = null },
            onConfirm = {
                pendingDeleteTemplate = null
                onDeleteUserTemplate(template.id)
            }
        )
    }
}

@Composable
private fun DeleteUserTemplateDialog(
    templateName: String,
    onDismissRequest: () -> Unit,
    onConfirm: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismissRequest,
        icon = {
            ClearCutDialogIcon(
                icon = Icons.Default.Delete,
                accent = ClearCutAccents.Red
            )
        },
        title = {
            Text(
                text = stringResource(R.string.template_delete_confirm_title),
                color = LocalClearCutColors.current.text,
                style = MaterialTheme.typography.titleLarge
            )
        },
        text = {
            Text(
                text = stringResource(R.string.template_delete_confirm_body, templateName),
                color = LocalClearCutColors.current.subtext,
                style = MaterialTheme.typography.bodyMedium
            )
        },
        confirmButton = {
            ClearCutSecondaryButton(
                text = stringResource(R.string.template_delete_confirm_action),
                onClick = onConfirm,
                icon = Icons.Default.Delete,
                contentColor = ClearCutAccents.Red
            )
        },
        dismissButton = {
            ClearCutSecondaryButton(
                text = stringResource(R.string.cancel),
                onClick = onDismissRequest
            )
        },
        containerColor = LocalClearCutColors.current.panelHighest,
        titleContentColor = LocalClearCutColors.current.text,
        textContentColor = LocalClearCutColors.current.subtext,
        shape = RoundedCornerShape(Radius.xxl)
    )
}
