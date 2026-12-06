package app.socialpost.android.feature.createpost

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.outlined.AddLink
import androidx.compose.material.icons.outlined.AddPhotoAlternate
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.socialpost.android.core.common.SouthAfricaConstants

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun CreatePostScreen(
    onBack: () -> Unit,
    onPostPublished: () -> Unit,
    viewModel: CreatePostViewModel = hiltViewModel()
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val context = LocalContext.current

    var platformExpanded by remember { mutableStateOf(false) }
    var selectedPlatform by remember { mutableStateOf("tiktok") }
    var linkUrl by remember { mutableStateOf("") }
    var linkLabel by remember { mutableStateOf("") }

    val multiMediaPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickMultipleVisualMedia(maxItems = 4)
    ) { uris ->
        val bytesList = uris.mapNotNull { uri ->
            context.contentResolver.openInputStream(uri)?.use { it.readBytes() }
        }
        if (bytesList.isNotEmpty()) viewModel.addImages(bytesList)
    }

    LaunchedEffect(state.createdPostId) {
        if (state.createdPostId != null) onPostPublished()
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Create Post") },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                    }
                }
            )
        }
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Column(
                modifier = Modifier.widthIn(max = 600.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                Text("Post Format", style = MaterialTheme.typography.labelLarge)
                SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                    SegmentedButton(
                        selected = state.postType == "promotional",
                        onClick = { viewModel.setPostType("promotional") },
                        shape = SegmentedButtonDefaults.itemShape(0, 2),
                        modifier = Modifier.testTag("create_post_type_promo")
                    ) { Text("Promotional") }
                    SegmentedButton(
                        selected = state.postType == "social",
                        onClick = { viewModel.setPostType("social") },
                        shape = SegmentedButtonDefaults.itemShape(1, 2),
                        modifier = Modifier.testTag("create_post_type_social")
                    ) { Text("Normal Social") }
                }

                if (state.postType == "promotional") {
                    OutlinedTextField(
                        value = state.title,
                        onValueChange = viewModel::setTitle,
                        label = { Text("Promotional Headline (Optional)") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth().testTag("create_post_title_input")
                    )
                }

                OutlinedTextField(
                    value = state.content,
                    onValueChange = viewModel::setContent,
                    label = { Text(if (state.postType == "promotional") "Tell people why they should check you out..." else "Share an update, thought, or story...") },
                    minLines = 4,
                    maxLines = 8,
                    modifier = Modifier.fillMaxWidth().testTag("create_post_content_input")
                )

                OutlinedTextField(
                    value = state.hashtagsText,
                    onValueChange = viewModel::setHashtagsText,
                    label = { Text("Hashtags (e.g. #southafrica #music #gaming)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("create_post_hashtags_input")
                )

                // Zero-permission Android Photo Picker
                OutlinedButton(
                    onClick = {
                        multiMediaPicker.launch(
                            PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                        )
                    },
                    modifier = Modifier.testTag("create_post_add_images_button")
                ) {
                    Icon(Icons.Outlined.AddPhotoAlternate, contentDescription = null)
                    Spacer(Modifier.width(8.dp))
                    Text("Attach Images (${state.selectedImagesBytes.size}/4)")
                }

                if (state.selectedImagesBytes.isNotEmpty()) {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        state.selectedImagesBytes.forEachIndexed { idx, bytes ->
                            Surface(
                                shape = MaterialTheme.shapes.small,
                                color = MaterialTheme.colorScheme.surfaceVariant
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text("Image ${idx + 1} (${bytes.size / 1024} KB)", style = MaterialTheme.typography.labelSmall)
                                    IconButton(onClick = { viewModel.removeImage(idx) }, modifier = Modifier.size(28.dp)) {
                                        Icon(Icons.Outlined.Delete, contentDescription = "Remove image", modifier = Modifier.size(16.dp))
                                    }
                                }
                            }
                        }
                    }
                }

                // External Social Links builder
                Surface(
                    shape = MaterialTheme.shapes.medium,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                    color = MaterialTheme.colorScheme.surface
                ) {
                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Text(
                            text = if (state.postType == "promotional") "Promoted External Links (Required)" else "External Links (Optional)",
                            style = MaterialTheme.typography.titleSmall
                        )
                        ExposedDropdownMenuBox(expanded = platformExpanded, onExpandedChange = { platformExpanded = !platformExpanded }) {
                            OutlinedTextField(
                                value = SouthAfricaConstants.socialPlatforms.firstOrNull { it.first == selectedPlatform }?.second ?: selectedPlatform,
                                onValueChange = {},
                                readOnly = true,
                                label = { Text("Platform") },
                                trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = platformExpanded) },
                                modifier = Modifier.menuAnchor().fillMaxWidth()
                            )
                            ExposedDropdownMenu(expanded = platformExpanded, onDismissRequest = { platformExpanded = false }) {
                                SouthAfricaConstants.socialPlatforms.forEach { (value, label) ->
                                    DropdownMenuItem(text = { Text(label) }, onClick = {
                                        selectedPlatform = value
                                        platformExpanded = false
                                    })
                                }
                            }
                        }
                        OutlinedTextField(
                            value = linkUrl,
                            onValueChange = { linkUrl = it },
                            label = { Text("Destination URL (https://...)") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth().testTag("create_post_link_url_input")
                        )
                        OutlinedTextField(
                            value = linkLabel,
                            onValueChange = { linkLabel = it },
                            label = { Text("Button Label (Optional, e.g. Watch on YouTube)") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )
                        OutlinedButton(
                            onClick = {
                                if (viewModel.addExternalLink(selectedPlatform, linkUrl, linkLabel)) {
                                    linkUrl = ""
                                    linkLabel = ""
                                }
                            },
                            modifier = Modifier.testTag("create_post_add_link_button")
                        ) {
                            Icon(Icons.Outlined.AddLink, contentDescription = null)
                            Spacer(Modifier.width(6.dp))
                            Text("Attach Link")
                        }

                        state.externalLinks.forEachIndexed { idx, (plat, url, lbl) ->
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    "${plat.uppercase()} • ${lbl ?: url}",
                                    style = MaterialTheme.typography.bodySmall,
                                    modifier = Modifier.weight(1f)
                                )
                                IconButton(onClick = { viewModel.removeExternalLink(idx) }) {
                                    Icon(Icons.Outlined.Delete, contentDescription = "Remove link")
                                }
                            }
                        }
                    }
                }

                // Categories
                if (state.categories.isNotEmpty()) {
                    Text("Categories", style = MaterialTheme.typography.labelLarge)
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        state.categories.forEach { cat ->
                            FilterChip(
                                selected = cat.id in state.selectedCategoryIds,
                                onClick = { viewModel.toggleCategory(cat.id) },
                                label = { Text(cat.name) }
                            )
                        }
                    }
                }

                // Visibility
                Text("Visibility", style = MaterialTheme.typography.labelLarge)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf("public" to "Public", "followers" to "Followers", "private" to "Only Me").forEach { (v, label) ->
                        FilterChip(
                            selected = state.visibility == v,
                            onClick = { viewModel.setVisibility(v) },
                            label = { Text(label) }
                        )
                    }
                }

                state.errorMessage?.let {
                    Text(it, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    OutlinedButton(
                        onClick = { viewModel.submit(saveAsDraft = true) },
                        enabled = !state.isSubmitting,
                        modifier = Modifier.weight(1f).height(50.dp).testTag("save_draft_button")
                    ) {
                        Text("Save Draft")
                    }
                    Button(
                        onClick = { viewModel.submit(saveAsDraft = false) },
                        enabled = !state.isSubmitting,
                        modifier = Modifier.weight(1f).height(50.dp).testTag("publish_post_button")
                    ) {
                        if (state.isSubmitting) CircularProgressIndicator(color = Color.White, modifier = Modifier.size(18.dp))
                        else Text("Publish Post")
                    }
                }
                Spacer(Modifier.height(20.dp))
            }
        }
    }
}
