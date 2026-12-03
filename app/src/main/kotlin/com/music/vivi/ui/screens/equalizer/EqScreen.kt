/**
 * vivimusic Project (C) 2026
 * Licensed under GPL-3.0 | See git history for contributors
 */
package com.music.vivi.ui.screens.equalizer

import android.annotation.SuppressLint
import android.content.Intent
import android.media.AudioDeviceCallback
import android.media.AudioDeviceInfo
import android.media.AudioManager
import android.media.audiofx.AudioEffect
import android.media.session.PlaybackState
import android.os.Handler
import android.os.Looper
import android.provider.OpenableColumns
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ListItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.navigation.NavController
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.music.vivi.LocalPlayerConnection
import com.music.vivi.R
import com.music.vivi.constants.ModAutoEqEnabledKey
import com.music.vivi.eq.data.AutoEqProfile
import com.music.vivi.eq.data.SavedEQProfile
import com.music.vivi.eq.data.EQProfileRepository
import com.music.vivi.utils.rememberPreference
import timber.log.Timber

private data class ConnectedBluetoothDevice(
    val audioDevice: AudioDeviceInfo,
    val name: String,
    val assignedProfileId: String?
)

private fun getConnectedBluetoothDevices(audioManager: AudioManager): List<AudioDeviceInfo> =
    audioManager.getDevices(AudioManager.GET_DEVICES_OUTPUTS)
        .filter {
            it.type == AudioDeviceInfo.TYPE_BLUETOOTH_A2DP ||
                it.type == AudioDeviceInfo.TYPE_BLUETOOTH_SCO
        }
        .distinctBy(EQProfileRepository::deviceKey)

/**
 * EQ Screen - Manage and select EQ profiles
 */
@SuppressLint("LocalContextGetResourceValueCall")
@Composable
fun EqScreen(
    navController: NavController? = null,
    viewModel: EQViewModel = hiltViewModel(),
    playbackState: PlaybackState? = null
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val (autoEqEnabled) = rememberPreference(ModAutoEqEnabledKey, defaultValue = false)
    val playerConnection = LocalPlayerConnection.current
    val audioManager = context.getSystemService(AudioManager::class.java)
    var bluetoothAudioDevices by remember {
        mutableStateOf(emptyList<AudioDeviceInfo>())
    }
    var deviceAssignmentRevision by remember { mutableStateOf(0) }

    DisposableEffect(audioManager) {
        fun refreshBluetoothDevices() {
            bluetoothAudioDevices = getConnectedBluetoothDevices(audioManager)
        }

        val deviceCallback = object : AudioDeviceCallback() {
            override fun onAudioDevicesAdded(addedDevices: Array<out AudioDeviceInfo>?) {
                refreshBluetoothDevices()
            }

            override fun onAudioDevicesRemoved(removedDevices: Array<out AudioDeviceInfo>?) {
                refreshBluetoothDevices()
            }
        }

        refreshBluetoothDevices()
        audioManager.registerAudioDeviceCallback(
            deviceCallback,
            Handler(Looper.getMainLooper())
        )
        onDispose {
            audioManager.unregisterAudioDeviceCallback(deviceCallback)
        }
    }

    val connectedBluetoothDevices = remember(bluetoothAudioDevices, deviceAssignmentRevision) {
        bluetoothAudioDevices.map { device ->
            ConnectedBluetoothDevice(
                audioDevice = device,
                name = device.productName?.toString()?.takeIf(String::isNotBlank)
                    ?: context.getString(R.string.mod_bluetooth_audio_device),
                assignedProfileId = viewModel.profileAssignedToDevice(device)
            )
        }
    }

    var showError by remember { mutableStateOf<String?>(null) }
    var profileToEdit by remember { mutableStateOf<SavedEQProfile?>(null) }
    var profileForDeviceSelection by remember { mutableStateOf<SavedEQProfile?>(null) }

    fun assignProfileToDevice(device: AudioDeviceInfo, profileId: String?) {
        viewModel.assignProfileToDevice(device, profileId) {
            deviceAssignmentRevision++
            playerConnection?.service?.refreshEqForCurrentOutputDevice()
        }
    }

    // Activity result launcher for system equalizer
    val activityResultLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.StartActivityForResult()
    ) { }

    // File picker for custom EQ import
    val filePickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.GetContent()
    ) { uri ->
        if (uri != null) {
            try {
                val contentResolver = context.contentResolver

                // Extract file name from URI
                var fileName = "custom_eq.txt"
                contentResolver.query(uri, null, null, null, null)?.use { cursor ->
                    if (cursor.moveToFirst()) {
                        val displayNameIndex = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                        if (displayNameIndex >= 0) {
                            val name = cursor.getString(displayNameIndex)
                            if (!name.isNullOrBlank()) {
                                fileName = name
                            }
                        }
                    }
                }

                val inputStream = contentResolver.openInputStream(uri)

                if (inputStream != null) {
                    viewModel.importCustomProfile(
                        fileName = fileName,
                        inputStream = inputStream,
                        onSuccess = {
                            Timber.d("Custom EQ profile imported successfully: $fileName")
                        },
                        onError = { error ->
                            Timber.d("Error: Unable to import Custom EQ profile: $fileName")
                            showError = context.getString(R.string.import_error_title) + ": " + error.message
                        })
                } else {
                    showError = context.getString(R.string.error_file_read)
                }
            } catch (e: Exception) {
                showError = context.getString(R.string.error_file_open, e.message)
            }
        }
    }

    EqScreenContent(
        profiles = state.profiles,
        activeProfileId = state.activeProfileId,
        bluetoothDevices = connectedBluetoothDevices,
        onProfileSelected = { viewModel.selectProfile(it) },
        onAssignProfileToDevice = ::assignProfileToDevice,
        onChooseDeviceForProfile = { profileForDeviceSelection = it },
        onImportCustomEQ = {
            // Launch file picker for .txt files
            filePickerLauncher.launch("text/plain")
        },
        onOpenSystemEqualizer = {
            playerConnection?.let { connection ->
                val intent = Intent(AudioEffect.ACTION_DISPLAY_AUDIO_EFFECT_CONTROL_PANEL).apply {
                    putExtra(
                        AudioEffect.EXTRA_AUDIO_SESSION,
                        connection.player.audioSessionId
                    )
                    putExtra(
                        AudioEffect.EXTRA_PACKAGE_NAME,
                        context.packageName
                    )
                    putExtra(
                        AudioEffect.EXTRA_CONTENT_TYPE,
                        AudioEffect.CONTENT_TYPE_MUSIC
                    )
                }
                if (intent.resolveActivity(context.packageManager) != null) {
                    activityResultLauncher.launch(intent)
                }
            }
        },
        onNavigateToAxion = {
            navController?.navigate("settings/equalizer")
        },
        onEditProfile = { profileToEdit = it },
        onDeleteProfile = { viewModel.deleteProfile(it) },
        autoEqEnabled = autoEqEnabled,
        autoEqQuery = state.autoEqQuery,
        autoEqResults = state.autoEqResults,
        isAutoEqSearching = state.isAutoEqSearching,
        autoEqError = state.autoEqError,
        onAutoEqQueryChange = viewModel::searchAutoEq,
        onAutoEqProfileSelected = viewModel::applyAutoEqProfile
    )

    profileForDeviceSelection?.let { profile ->
        AlertDialog(
            onDismissRequest = { profileForDeviceSelection = null },
            title = { Text(stringResource(R.string.mod_choose_eq_device_title)) },
            text = {
                Column(
                    modifier = Modifier
                        .heightIn(max = 320.dp)
                        .verticalScroll(rememberScrollState())
                ) {
                    Text(
                        text = stringResource(R.string.mod_choose_eq_device_message),
                        style = MaterialTheme.typography.bodyMedium
                    )
                    connectedBluetoothDevices.forEach { device ->
                        val assignmentStatus = when {
                            device.assignedProfileId == profile.id ->
                                R.string.mod_eq_profile_assigned_to_device
                            device.assignedProfileId != null ->
                                R.string.mod_eq_other_profile_assigned_to_device
                            else -> R.string.mod_eq_no_profile_assigned_to_device
                        }
                        ListItem(
                            headlineContent = { Text(device.name) },
                            supportingContent = { Text(stringResource(assignmentStatus)) },
                            modifier = Modifier.clickable {
                                assignProfileToDevice(
                                    device.audioDevice,
                                    if (device.assignedProfileId == profile.id) null else profile.id
                                )
                                profileForDeviceSelection = null
                            }
                        )
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { profileForDeviceSelection = null }) {
                    Text(stringResource(android.R.string.cancel))
                }
            }
        )
    }

    profileToEdit?.let { profile ->
        AutoEqProfileEditorDialog(
            profile = profile,
            onDismiss = { profileToEdit = null },
            onSave = { name, preamp, bands ->
                viewModel.saveEditedProfileCopy(profile, name, preamp, bands) {
                    profileToEdit = null
                }
            }
        )
    }

    androidx.compose.runtime.LaunchedEffect(state.autoEqAppliedName) {
        state.autoEqAppliedName?.let { profileName ->
            Toast.makeText(
                context,
                context.getString(R.string.mod_autoeq_profile_applied, profileName),
                Toast.LENGTH_SHORT
            ).show()
        }
    }

    // Error dialog
    if (showError != null) {
        AlertDialog(
            onDismissRequest = { showError = null },
            title = {
                Text(stringResource(R.string.import_error_title))
            },
            text = {
                Text(showError ?: "")
            },
            confirmButton = {
                TextButton(onClick = { showError = null }) {
                    Text(stringResource(android.R.string.ok))
                }
            }
        )
    }

    // Error dialog for apply failure
    if (state.error != null) {
        AlertDialog(
            onDismissRequest = { viewModel.clearError() },
            title = {
                Text(stringResource(R.string.error_title))
            },
            text = {
                Text(state.error.orEmpty())
            },
            confirmButton = {
                TextButton(onClick = { viewModel.clearError() }) {
                    Text(stringResource(android.R.string.ok))
                }
            }
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun EqScreenContent(
    profiles: List<SavedEQProfile>,
    activeProfileId: String?,
    bluetoothDevices: List<ConnectedBluetoothDevice>,
    onProfileSelected: (String?) -> Unit,
    onAssignProfileToDevice: (device: AudioDeviceInfo, profileId: String?) -> Unit,
    onChooseDeviceForProfile: (SavedEQProfile) -> Unit,
    onImportCustomEQ: () -> Unit,
    onOpenSystemEqualizer: () -> Unit,
    onNavigateToAxion: () -> Unit,
    onEditProfile: (SavedEQProfile) -> Unit,
    onDeleteProfile: (String) -> Unit,
    autoEqEnabled: Boolean,
    autoEqQuery: String,
    autoEqResults: List<AutoEqProfile>,
    isAutoEqSearching: Boolean,
    autoEqError: String?,
    onAutoEqQueryChange: (String) -> Unit,
    onAutoEqProfileSelected: (AutoEqProfile) -> Unit
) {
    Surface(
        shape = MaterialTheme.shapes.extraLarge,
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
        tonalElevation = 6.dp,
        modifier = Modifier
            .fillMaxWidth(0.9f)
            .heightIn(max = 600.dp)
            .padding(vertical = 24.dp) // Optional extra padding if desired, but dialog handles it.
    ) {
        Column {
            // Header
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 24.dp, vertical = 16.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column {
                    Text(
                        text = stringResource(R.string.equalizer_header),
                        style = MaterialTheme.typography.headlineSmall
                    )
                    Text(
                        text = pluralStringResource(
                            id = R.plurals.profiles_count,
                            count = profiles.size,
                            profiles.size
                        ),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    when (bluetoothDevices.size) {
                        1 -> Text(
                            text = stringResource(
                                R.string.mod_connected_audio_device,
                                bluetoothDevices.first().name
                            ),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        in 2..Int.MAX_VALUE -> Text(
                            text = stringResource(
                                R.string.mod_connected_audio_devices,
                                bluetoothDevices.size
                            ),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
                Row {
                    IconButton(onClick = onNavigateToAxion) {
                        Icon(
                            painter = painterResource(R.drawable.tune),
                            contentDescription = stringResource(R.string.vivi_equalizer)
                        )
                    }
                    IconButton(onClick = onImportCustomEQ) {
                        Icon(
                            painter = painterResource(R.drawable.add),
                            contentDescription = stringResource(R.string.import_profile)
                        )
                    }
                    IconButton(onClick = onOpenSystemEqualizer) {
                        Icon(
                            painter = painterResource(R.drawable.equalizer),
                            contentDescription = stringResource(R.string.system_equalizer)
                        )
                    }
                }
            }

            // Profile list
            LazyColumn(
                modifier = Modifier.fillMaxWidth(),
                contentPadding = PaddingValues(bottom = 16.dp)
            ) {
                if (autoEqEnabled) {
                    item {
                        OutlinedTextField(
                            value = autoEqQuery,
                            onValueChange = onAutoEqQueryChange,
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp, vertical = 8.dp),
                            label = { Text(stringResource(R.string.mod_autoeq_search_hint)) },
                            singleLine = true
                        )
                    }
                    if (isAutoEqSearching) {
                        item {
                            androidx.compose.material3.LinearProgressIndicator(
                                modifier = Modifier.fillMaxWidth()
                            )
                        }
                    }
                    items(autoEqResults, key = { it.path }) { profile ->
                        ListItem(
                            headlineContent = { Text(profile.name) },
                            supportingContent = { Text("AutoEq") },
                            modifier = Modifier.clickable { onAutoEqProfileSelected(profile) }
                        )
                    }
                    if (autoEqError != null) {
                        item {
                            Text(
                                text = stringResource(R.string.mod_autoeq_search_error, autoEqError),
                                modifier = Modifier.padding(horizontal = 24.dp, vertical = 12.dp),
                                color = MaterialTheme.colorScheme.error
                            )
                        }
                    }
                    if (
                        autoEqQuery.trim().length >= 2 &&
                        autoEqResults.isEmpty() &&
                        !isAutoEqSearching &&
                        autoEqError == null
                    ) {
                        item {
                            Text(
                                text = stringResource(R.string.mod_autoeq_no_results),
                                modifier = Modifier.padding(horizontal = 24.dp, vertical = 12.dp),
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }

                // "No Equalization" option (always first)
                item {
                    NoEqualizationItem(
                        isSelected = activeProfileId == null,
                        onSelected = { onProfileSelected(null) }
                    )
                }

                // Custom profiles only
                val customProfiles = profiles.filter { it.isCustom }

                if (customProfiles.isNotEmpty()) {
                    items(customProfiles) { profile ->
                        EQProfileItem(
                            profile = profile,
                            isSelected = activeProfileId == profile.id,
                            onSelected = { onProfileSelected(profile.id) },
                            bluetoothDevices = bluetoothDevices,
                            onAssignProfileToDevice = onAssignProfileToDevice,
                            onChooseDeviceForProfile = onChooseDeviceForProfile,
                            onEdit = { onEditProfile(profile) },
                            onDelete = { onDeleteProfile(profile.id) }
                        )
                    }
                }

                // Empty state
                if (customProfiles.isEmpty()) {
                    item {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(32.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally
                            ) {
                                Icon(
                                    painter = painterResource(R.drawable.equalizer),
                                    contentDescription = null,
                                    modifier = Modifier.size(48.dp),
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                Spacer(modifier = Modifier.height(16.dp))
                                Text(
                                    text = stringResource(R.string.no_profiles),
                                    style = MaterialTheme.typography.titleMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                Spacer(modifier = Modifier.height(8.dp))
                                Button(onClick = onImportCustomEQ) {
                                    Text(stringResource(R.string.import_profile))
                                }
                                Spacer(modifier = Modifier.height(8.dp))
                                OutlinedButton(onClick = onOpenSystemEqualizer) {
                                    Text(stringResource(R.string.system_equalizer))
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

// --- HELPER COMPOSABLES ---

@Composable
private fun NoEqualizationItem(
    isSelected: Boolean,
    onSelected: () -> Unit
) {
    ListItem(
        headlineContent = {
            Text(
                stringResource(R.string.eq_disabled),
                fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Normal
            )
        },
        leadingContent = {
            RadioButton(
                selected = isSelected,
                onClick = onSelected
            )
        },
        modifier = Modifier
            .clickable(onClick = onSelected)
            .padding(horizontal = 8.dp) // align with design
    )
}

@Composable
private fun EQProfileItem(
    profile: SavedEQProfile,
    isSelected: Boolean,
    onSelected: () -> Unit,
    bluetoothDevices: List<ConnectedBluetoothDevice>,
    onAssignProfileToDevice: (device: AudioDeviceInfo, profileId: String?) -> Unit,
    onChooseDeviceForProfile: (SavedEQProfile) -> Unit,
    onEdit: () -> Unit,
    onDelete: () -> Unit
) {
    var showDeleteDialog by remember { mutableStateOf(false) }
    var isNameExpanded by remember(profile.id) { mutableStateOf(false) }
    var nameOverflows by remember(profile.id, profile.name) { mutableStateOf(false) }
    val isAssignedToConnectedDevice =
        bluetoothDevices.any { it.assignedProfileId == profile.id }

    ListItem(
        headlineContent = {
            Row(verticalAlignment = Alignment.CenterVertically) {
                RadioButton(
                    selected = isSelected,
                    onClick = onSelected
                )
                Text(
                    text = profile.name,
                    modifier = Modifier
                        .weight(1f)
                        .clickable(onClick = onSelected),
                    maxLines = if (isNameExpanded) Int.MAX_VALUE else 1,
                    overflow = TextOverflow.Clip,
                    fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Normal,
                    onTextLayout = { layoutResult ->
                        if (!isNameExpanded && nameOverflows != layoutResult.hasVisualOverflow) {
                            nameOverflows = layoutResult.hasVisualOverflow
                        }
                    }
                )
                if (nameOverflows || isNameExpanded) {
                    val nameToggleDescription = stringResource(
                        if (isNameExpanded) {
                            R.string.mod_collapse_profile_name
                        } else {
                            R.string.mod_expand_profile_name
                        }
                    )
                    IconButton(
                        onClick = { isNameExpanded = !isNameExpanded },
                        modifier = Modifier.semantics {
                            contentDescription = nameToggleDescription
                        }
                    ) {
                        Text(
                            text = "...",
                            color = MaterialTheme.colorScheme.primary,
                            maxLines = 1
                        )
                    }
                }
            }
        },
        supportingContent = {
            Column {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.End,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IconButton(
                        enabled = bluetoothDevices.isNotEmpty(),
                        onClick = {
                            when (bluetoothDevices.size) {
                                1 -> {
                                    val device = bluetoothDevices.single()
                                    onAssignProfileToDevice(
                                        device.audioDevice,
                                        if (device.assignedProfileId == profile.id) null else profile.id
                                    )
                                }
                                in 2..Int.MAX_VALUE -> onChooseDeviceForProfile(profile)
                            }
                        }
                    ) {
                        Icon(
                            painter = painterResource(R.drawable.bluetooth),
                            contentDescription = stringResource(
                                when (bluetoothDevices.size) {
                                    0 -> R.string.mod_connect_device_to_assign_eq
                                    1 -> if (bluetoothDevices.single().assignedProfileId == profile.id) {
                                        R.string.mod_remove_eq_device_assignment
                                    } else {
                                        R.string.mod_assign_eq_to_device
                                    }
                                    else -> R.string.mod_choose_eq_device
                                }
                            ),
                            tint = when {
                                bluetoothDevices.isEmpty() ->
                                    MaterialTheme.colorScheme.onSurface.copy(alpha = 0.38f)
                                isAssignedToConnectedDevice -> MaterialTheme.colorScheme.primary
                                else -> MaterialTheme.colorScheme.onSurfaceVariant
                            }
                        )
                    }
                    IconButton(onClick = onEdit) {
                        Icon(
                            painter = painterResource(R.drawable.edit),
                            contentDescription = stringResource(R.string.eq_edit_profile)
                        )
                    }
                    IconButton(onClick = { showDeleteDialog = true }) {
                        Icon(
                            painter = painterResource(R.drawable.delete),
                            contentDescription = stringResource(R.string.delete_profile_desc),
                            tint = MaterialTheme.colorScheme.error
                        )
                    }
                }
                Text(
                    pluralStringResource(
                        id = R.plurals.band_count,
                        count = profile.bands.size,
                        profile.bands.size
                    )
                )
                val assignedDeviceNames = bluetoothDevices
                    .filter { it.assignedProfileId == profile.id }
                    .joinToString { it.name }
                if (assignedDeviceNames.isNotEmpty()) {
                    Text(
                        text = stringResource(
                            R.string.mod_eq_device_profile_assigned,
                            assignedDeviceNames
                        ),
                        color = MaterialTheme.colorScheme.primary,
                        style = MaterialTheme.typography.labelSmall
                    )
                }
            }
        },
        modifier = Modifier.padding(horizontal = 8.dp)
    )

    // Delete confirmation dialog
    if (showDeleteDialog) {
        AlertDialog(
            onDismissRequest = { showDeleteDialog = false },
            title = { Text(stringResource(R.string.delete_profile_desc)) },
            text = {
                Text(
                    stringResource(R.string.delete_profile_confirmation, profile.name)
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        onDelete()
                        showDeleteDialog = false
                    }
                ) {
                    Text(stringResource(android.R.string.ok))
                }
            },
            dismissButton = {
                TextButton(onClick = { showDeleteDialog = false }) {
                    Text(stringResource(android.R.string.cancel))
                }
            }
        )
    }

}