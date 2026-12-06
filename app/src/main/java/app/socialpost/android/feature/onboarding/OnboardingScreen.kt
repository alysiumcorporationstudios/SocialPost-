package app.socialpost.android.feature.onboarding

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.material.icons.outlined.AddLink
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.PhotoCamera
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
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
import androidx.compose.material3.Switch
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
fun OnboardingScreen(
    onComplete: () -> Unit,
    viewModel: OnboardingViewModel = hiltViewModel()
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val context = LocalContext.current

    var countryExpanded by remember { mutableStateOf(false) }
    var provinceExpanded by remember { mutableStateOf(false) }
    var platformExpanded by remember { mutableStateOf(false) }
    var newPlatform by remember { mutableStateOf("tiktok") }
    var newLinkUrl by remember { mutableStateOf("") }

    val photoPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            val bytes = context.contentResolver.openInputStream(uri)?.use { it.readBytes() }
            viewModel.setAvatarBytes(bytes)
        }
    }

    LaunchedEffect(state.completed) {
        if (state.completed) onComplete()
    }

    Scaffold(
        topBar = {
            TopAppBar(title = { Text("Set Up Your Profile") })
        }
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .verticalScroll(rememberScrollState())
                .padding(20.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Column(
                modifier = Modifier.widthIn(max = 560.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                Text(
                    "Claim your @username and customize how people discover you on socialpost.app/@${state.username.ifBlank { "username" }}",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                OutlinedButton(
                    onClick = {
                        photoPickerLauncher.launch(
                            PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                        )
                    },
                    modifier = Modifier.testTag("onboarding_avatar_button")
                ) {
                    Icon(Icons.Outlined.PhotoCamera, contentDescription = null)
                    Spacer(Modifier.width(8.dp))
                    Text(if (state.avatarBytes != null) "Profile Photo Selected" else "Upload Profile Photo (Optional)")
                }

                OutlinedTextField(
                    value = state.username,
                    onValueChange = viewModel::updateUsername,
                    label = { Text("Unique Username (a-z, 0-9, _)") },
                    prefix = { Text("@") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("onboarding_username_input")
                )

                OutlinedTextField(
                    value = state.displayName,
                    onValueChange = viewModel::updateDisplayName,
                    label = { Text("Display Name") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("onboarding_display_name_input")
                )

                OutlinedTextField(
                    value = state.bio,
                    onValueChange = viewModel::updateBio,
                    label = { Text("Bio — What do you create or offer?") },
                    minLines = 3,
                    maxLines = 4,
                    modifier = Modifier.fillMaxWidth().testTag("onboarding_bio_input")
                )

                Text("Account Type", style = MaterialTheme.typography.labelLarge)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    SouthAfricaConstants.accountTypes.forEach { (value, label) ->
                        FilterChip(
                            selected = state.accountType == value,
                            onClick = { viewModel.updateAccountType(value) },
                            label = { Text(label) }
                        )
                    }
                }

                // Country dropdown
                ExposedDropdownMenuBox(expanded = countryExpanded, onExpandedChange = { countryExpanded = !countryExpanded }) {
                    OutlinedTextField(
                        value = state.country,
                        onValueChange = {},
                        readOnly = true,
                        label = { Text("Country") },
                        trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = countryExpanded) },
                        modifier = Modifier.menuAnchor().fillMaxWidth()
                    )
                    ExposedDropdownMenu(expanded = countryExpanded, onDismissRequest = { countryExpanded = false }) {
                        SouthAfricaConstants.countries.forEach { c ->
                            DropdownMenuItem(text = { Text(c) }, onClick = {
                                viewModel.updateCountry(c)
                                countryExpanded = false
                            })
                        }
                    }
                }

                // Province / Region
                if (state.country == "South Africa") {
                    ExposedDropdownMenuBox(expanded = provinceExpanded, onExpandedChange = { provinceExpanded = !provinceExpanded }) {
                        OutlinedTextField(
                            value = state.province,
                            onValueChange = {},
                            readOnly = true,
                            label = { Text("Province") },
                            trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = provinceExpanded) },
                            modifier = Modifier.menuAnchor().fillMaxWidth()
                        )
                        ExposedDropdownMenu(expanded = provinceExpanded, onDismissRequest = { provinceExpanded = false }) {
                            SouthAfricaConstants.southAfricanProvinces.forEach { prov ->
                                DropdownMenuItem(text = { Text(prov) }, onClick = {
                                    viewModel.updateProvince(prov)
                                    provinceExpanded = false
                                })
                            }
                        }
                    }
                } else {
                    OutlinedTextField(
                        value = state.province,
                        onValueChange = viewModel::updateProvince,
                        label = { Text("Province / State / Region") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                }

                // Interests & Categories
                if (state.categories.isNotEmpty()) {
                    Text("Interests & Discovery Categories", style = MaterialTheme.typography.labelLarge)
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        state.categories.forEach { cat ->
                            FilterChip(
                                selected = cat.id in state.selectedCategoryIds,
                                onClick = { viewModel.toggleCategory(cat.id) },
                                label = { Text(cat.name) }
                            )
                        }
                    }
                }

                // External Social Media Links
                Text("Add External Social Links (Optional)", style = MaterialTheme.typography.labelLarge)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    ExposedDropdownMenuBox(
                        expanded = platformExpanded,
                        onExpandedChange = { platformExpanded = !platformExpanded },
                        modifier = Modifier.weight(0.42f)
                    ) {
                        OutlinedTextField(
                            value = SouthAfricaConstants.socialPlatforms.firstOrNull { it.first == newPlatform }?.second ?: newPlatform,
                            onValueChange = {},
                            readOnly = true,
                            label = { Text("Platform") },
                            trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = platformExpanded) },
                            modifier = Modifier.menuAnchor().fillMaxWidth()
                        )
                        ExposedDropdownMenu(expanded = platformExpanded, onDismissRequest = { platformExpanded = false }) {
                            SouthAfricaConstants.socialPlatforms.forEach { (value, label) ->
                                DropdownMenuItem(text = { Text(label) }, onClick = {
                                    newPlatform = value
                                    platformExpanded = false
                                })
                            }
                        }
                    }
                    OutlinedTextField(
                        value = newLinkUrl,
                        onValueChange = { newLinkUrl = it },
                        label = { Text("https://...") },
                        singleLine = true,
                        modifier = Modifier.weight(0.58f)
                    )
                }
                OutlinedButton(
                    onClick = {
                        viewModel.addSocialLink(newPlatform, newLinkUrl)
                        if (newLinkUrl.startsWith("http")) newLinkUrl = ""
                    }
                ) {
                    Icon(Icons.Outlined.AddLink, contentDescription = null)
                    Spacer(Modifier.width(6.dp))
                    Text("Add Social Link")
                }

                state.socialLinks.forEachIndexed { idx, (plat, url) ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("${plat.uppercase()}: $url", style = MaterialTheme.typography.bodySmall, modifier = Modifier.weight(1f))
                        IconButton(onClick = { viewModel.removeSocialLink(idx) }) {
                            Icon(Icons.Outlined.Delete, contentDescription = "Remove link")
                        }
                    }
                }

                // Privacy preference
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Public Profile", style = MaterialTheme.typography.titleSmall)
                        Text(
                            "Enabled by default so creators and audiences can discover you.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Switch(checked = state.isPublic, onCheckedChange = viewModel::updateIsPublic)
                }

                // POPIA Consent
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Checkbox(
                        checked = state.popiaConsentAccepted,
                        onCheckedChange = viewModel::updatePopiaConsent,
                        modifier = Modifier.testTag("onboarding_popia_checkbox")
                    )
                    Text(
                        "I accept the SocialPost Terms of Service, Community Guidelines, and POPIA Privacy Notice.",
                        style = MaterialTheme.typography.bodySmall
                    )
                }

                state.errorMessage?.let {
                    Text(it, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
                }

                Button(
                    onClick = viewModel::submit,
                    enabled = !state.isLoading,
                    modifier = Modifier.fillMaxWidth().height(52.dp).testTag("onboarding_finish_button")
                ) {
                    if (state.isLoading) CircularProgressIndicator(color = Color.White, modifier = Modifier.size(20.dp))
                    else Text("Finish & Enter SocialPost")
                }
            }
        }
    }
}
