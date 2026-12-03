/**
 * vivimusic Project (C) 2026
 * Licensed under GPL-3.0 | See git history for contributors
 */

package com.music.vivi.ui.screens.settings

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.ListItem
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialShapes
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarScrollBehavior
import androidx.compose.material3.Slider
import androidx.compose.material3.toShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.navigation.NavController
import coil3.compose.AsyncImage
import com.music.vivi.BuildConfig
import com.music.vivi.LocalPlayerAwareWindowInsets
import com.music.vivi.R
import com.music.vivi.constants.ModCarModeEnabledKey
import com.music.vivi.constants.ModAbLoopEnabledKey
import com.music.vivi.constants.ModAutoEqEnabledKey
import com.music.vivi.constants.ModDeviceEqEnabledKey
import com.music.vivi.constants.ModDualLanguageLyricsEnabledKey
import com.music.vivi.constants.ModDuplicateCleanupEnabledKey
import com.music.vivi.constants.ModLocalMetadataEnabledKey
import com.music.vivi.constants.ModLyricCardsEnabledKey
import com.music.vivi.constants.ModPureBlackEnabledKey
import com.music.vivi.constants.ModStereoBalanceKey
import com.music.vivi.constants.ModStereoControlsEnabledKey
import com.music.vivi.constants.ModMonoAudioKey
import com.music.vivi.constants.ModViviWrappedEnabledKey
import com.music.vivi.github.GitHubViewModel
import com.music.vivi.ui.component.ExpressiveSettingGroup
import com.music.vivi.ui.component.IconButton
import com.music.vivi.ui.component.Material3SettingsItem
import com.music.vivi.ui.utils.backToMain
import com.music.vivi.ui.utils.safeOpenUri
import com.music.vivi.utils.rememberPreference
import java.text.NumberFormat
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class, ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun ModSettingsScreen(
    navController: NavController,
    scrollBehavior: TopAppBarScrollBehavior,
    gitHubViewModel: GitHubViewModel = hiltViewModel()
) {
    val context = LocalContext.current
    val uriHandler = LocalUriHandler.current
    val cookieShape = MaterialShapes.Cookie7Sided.toShape()
    val starCount by gitHubViewModel.modStarCount.collectAsState()
    val (deviceEqEnabled, setDeviceEqEnabled) = rememberPreference(ModDeviceEqEnabledKey, false)
    val (duplicateCleanupEnabled, setDuplicateCleanupEnabled) = rememberPreference(ModDuplicateCleanupEnabledKey, false)
    val (lyricCardsEnabled, setLyricCardsEnabled) = rememberPreference(ModLyricCardsEnabledKey, false)
    val (pureBlackEnabled, setPureBlackEnabled) = rememberPreference(ModPureBlackEnabledKey, true)
    val (carModeEnabled, setCarModeEnabled) = rememberPreference(ModCarModeEnabledKey, false)
    val (abLoopEnabled, setAbLoopEnabled) = rememberPreference(ModAbLoopEnabledKey, false)
    val (autoEqEnabled, setAutoEqEnabled) = rememberPreference(ModAutoEqEnabledKey, false)
    val (stereoControlsEnabled, setStereoControlsEnabled) = rememberPreference(ModStereoControlsEnabledKey, false)
    val (monoAudio, setMonoAudio) = rememberPreference(ModMonoAudioKey, false)
    val (stereoBalance, setStereoBalance) = rememberPreference(ModStereoBalanceKey, 0f)
    val (viviWrappedEnabled, setViviWrappedEnabled) = rememberPreference(ModViviWrappedEnabledKey, true)
    val (dualLanguageLyricsEnabled, setDualLanguageLyricsEnabled) = rememberPreference(ModDualLanguageLyricsEnabledKey, true)
    val (localMetadataEnabled, setLocalMetadataEnabled) = rememberPreference(ModLocalMetadataEnabledKey, true)

    LaunchedEffect(Unit) {
        gitHubViewModel.fetchModStarCount()
    }

    Column(
        Modifier
            .windowInsetsPadding(LocalPlayerAwareWindowInsets.current)
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp),
    ) {
        Spacer(modifier = Modifier.height(16.dp))
        Text(
            text = stringResource(R.string.mod_settings),
            style = MaterialTheme.typography.headlineLarge,
            color = MaterialTheme.colorScheme.onBackground,
            modifier = Modifier.padding(start = 8.dp)
        )
        Spacer(modifier = Modifier.height(16.dp))

        Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(18.dp),
        ) {
            ListItem(
                leadingContent = {
                    Box(modifier = Modifier.size(40.dp)) {
                        Image(
                            painter = painterResource(R.drawable.icon),
                            contentDescription = null,
                            modifier = Modifier
                                .size(40.dp)
                                .clip(CircleShape)
                        )
                        Surface(
                            modifier = Modifier
                                .align(Alignment.TopEnd)
                                .size(16.dp),
                            shape = CircleShape,
                            color = MaterialTheme.colorScheme.primary,
                            contentColor = MaterialTheme.colorScheme.onPrimary
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Text(
                                    text = "+",
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }
                    }
                },
                colors = ListItemDefaults.colors(
                    containerColor = MaterialTheme.colorScheme.primaryContainer
                ),
                headlineContent = {
                    Text(
                        text = "VIVI MUSIC Plus",
                        color = MaterialTheme.colorScheme.onPrimaryContainer,
                        style = MaterialTheme.typography.bodyLarge
                    )
                },
                supportingContent = {
                    Text(
                        text = "v${BuildConfig.VERSION_NAME}_${BuildConfig.UPDATE_VARIANT}",
                        color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.7f),
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = FontWeight.Bold
                    )
                }
            )
        }

        Spacer(modifier = Modifier.height(10.dp))

        ExpressiveSettingGroup(
            items = listOf(
                Material3SettingsItem(
                    title = {
                        Text(
                            text = "hirocomp",
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                            color = MaterialTheme.colorScheme.primary
                        )
                    },
                    description = {
                        Surface(
                            modifier = Modifier.padding(top = 4.dp),
                            shape = CircleShape,
                            color = MaterialTheme.colorScheme.secondaryContainer,
                            contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(16.dp)
                                        .clip(cookieShape)
                                        .background(MaterialTheme.colorScheme.secondary),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        painter = painterResource(R.drawable.check),
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.onSecondary,
                                        modifier = Modifier.size(10.dp)
                                    )
                                }
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    text = stringResource(R.string.mod_developer_role),
                                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                                    color = MaterialTheme.colorScheme.onSecondaryContainer,
                                )
                            }
                        }
                    },
                    leadingContent = {
                        AsyncImage(
                            model = "https://github.com/hirocomp.png",
                            contentDescription = null,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier
                                .size(24.dp)
                                .clip(cookieShape),
                        )
                    },
                    onClick = {
                        uriHandler.safeOpenUri(context, "https://github.com/hirocomp")
                    },
                    isExternalLink = true
                )
            )
        )

        Spacer(modifier = Modifier.height(10.dp))

        ExpressiveSettingGroup(
            items = listOf(
                Material3SettingsItem(
                    icon = painterResource(R.drawable.star),
                    title = { Text("GitHub Stars") },
                    trailingContent = {
                        Text(
                            text = starCount?.let {
                                NumberFormat.getInstance(Locale.getDefault()).format(it)
                            } ?: "...",
                            style = MaterialTheme.typography.bodyLarge,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.primary
                        )
                    },
                    onClick = {
                        uriHandler.safeOpenUri(context, "https://github.com/hirocomp/Vivi-Music-Mod")
                    },
                    isExternalLink = true
                )
            )
        )

        Spacer(modifier = Modifier.height(16.dp))
        Text(
            text = stringResource(R.string.mod_extra_features),
            style = MaterialTheme.typography.titleLarge,
            modifier = Modifier.padding(start = 8.dp, bottom = 8.dp)
        )
        ExpressiveSettingGroup(
            items = listOf(
                modFeatureItem(R.string.mod_device_eq, R.string.mod_device_eq_desc, deviceEqEnabled, setDeviceEqEnabled),
                modFeatureItem(R.string.mod_duplicate_cleanup, R.string.mod_duplicate_cleanup_desc, duplicateCleanupEnabled, setDuplicateCleanupEnabled),
                modFeatureItem(R.string.mod_lyric_cards, R.string.mod_lyric_cards_desc, lyricCardsEnabled, setLyricCardsEnabled),
                modFeatureItem(R.string.mod_pure_black, R.string.mod_pure_black_desc, pureBlackEnabled, setPureBlackEnabled),
                modFeatureItem(R.string.mod_car_mode, R.string.mod_car_mode_desc, carModeEnabled, setCarModeEnabled),
                modFeatureItem(R.string.mod_ab_loop, R.string.mod_ab_loop_desc, abLoopEnabled, setAbLoopEnabled),
                modFeatureItem(R.string.mod_autoeq_search, R.string.mod_autoeq_search_desc, autoEqEnabled, setAutoEqEnabled),
                modFeatureItem(R.string.mod_stereo_controls, R.string.mod_stereo_controls_desc, stereoControlsEnabled, setStereoControlsEnabled),
                modFeatureItem(R.string.mod_vivi_wrapped, R.string.mod_vivi_wrapped_desc, viviWrappedEnabled, setViviWrappedEnabled),
                modFeatureItem(R.string.mod_dual_language_lyrics, R.string.mod_dual_language_lyrics_desc, dualLanguageLyricsEnabled, setDualLanguageLyricsEnabled),
                modFeatureItem(R.string.mod_local_metadata, R.string.mod_local_metadata_desc, localMetadataEnabled, setLocalMetadataEnabled)
            )
        )

        if (stereoControlsEnabled) {
            Spacer(modifier = Modifier.height(10.dp))
            ExpressiveSettingGroup(
                items = listOf(
                    Material3SettingsItem(
                        title = { Text(stringResource(R.string.mod_mono_audio)) },
                        description = { Text(stringResource(R.string.mod_mono_audio_desc)) },
                        trailingContent = {
                            Switch(checked = monoAudio, onCheckedChange = setMonoAudio)
                        },
                        onClick = { setMonoAudio(!monoAudio) }
                    )
                )
            )
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 8.dp)
            ) {
                Text(
                    text = stringResource(R.string.mod_stereo_balance),
                    style = MaterialTheme.typography.titleSmall
                )
                Slider(
                    value = stereoBalance.coerceIn(-1f, 1f),
                    onValueChange = setStereoBalance,
                    valueRange = -1f..1f,
                    enabled = !monoAudio
                )
                Text(
                    text = stringResource(
                        R.string.mod_stereo_balance_value,
                        (stereoBalance.coerceIn(-1f, 1f) * 100).toInt()
                    ),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        if (autoEqEnabled) {
            Spacer(modifier = Modifier.height(10.dp))
            ExpressiveSettingGroup(
                items = listOf(
                    Material3SettingsItem(
                        title = { Text(stringResource(R.string.mod_open_equalizer)) },
                        onClick = { navController.navigate("equalizer") }
                    )
                )
            )
        }

        if (viviWrappedEnabled) {
            Spacer(modifier = Modifier.height(10.dp))
            ExpressiveSettingGroup(
                items = listOf(
                    Material3SettingsItem(
                        title = { Text(stringResource(R.string.mod_open_vivi_wrapped)) },
                        onClick = { navController.navigate("wrapped") }
                    ),
                    Material3SettingsItem(
                        title = { Text(stringResource(R.string.mod_open_listening_stats)) },
                        onClick = { navController.navigate("stats") }
                    )
                )
            )
        }

        if (carModeEnabled) {
            Spacer(modifier = Modifier.height(10.dp))
            ExpressiveSettingGroup(
                items = listOf(
                    Material3SettingsItem(
                        title = { Text(stringResource(R.string.mod_open_car_mode)) },
                        onClick = { navController.navigate("settings/mod/car") }
                    )
                )
            )
        }

        Spacer(modifier = Modifier.height(16.dp))
        Text(
            text = stringResource(R.string.mod_feature_list_title),
            style = MaterialTheme.typography.titleLarge,
            modifier = Modifier.padding(start = 8.dp, bottom = 8.dp)
        )
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 8.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            listOf(
                Triple(
                    stringResource(R.string.mod_feature_summary_crossfade),
                    stringResource(R.string.mod_feature_location_player),
                    stringResource(R.string.mod_feature_requirement_crossfade)
                ),
                Triple(
                    stringResource(R.string.mod_feature_summary_device_eq),
                    stringResource(R.string.mod_feature_location_mod_settings),
                    stringResource(R.string.mod_feature_requirement_device_eq)
                ),
                Triple(
                    stringResource(R.string.mod_feature_summary_duplicates),
                    stringResource(R.string.mod_feature_location_mod_settings),
                    stringResource(R.string.mod_feature_requirement_duplicates)
                ),
                Triple(
                    stringResource(R.string.mod_feature_summary_lyric_cards),
                    stringResource(R.string.mod_feature_location_mod_settings),
                    stringResource(R.string.mod_feature_requirement_lyric_cards)
                ),
                Triple(
                    stringResource(R.string.mod_feature_summary_pure_black),
                    stringResource(R.string.mod_feature_location_mod_settings),
                    stringResource(R.string.mod_feature_requirement_pure_black)
                ),
                Triple(
                    stringResource(R.string.mod_feature_summary_car_mode),
                    stringResource(R.string.mod_feature_location_mod_settings),
                    stringResource(R.string.mod_feature_requirement_car_mode)
                ),
                Triple(
                    stringResource(R.string.mod_feature_summary_cache),
                    stringResource(R.string.mod_feature_location_storage),
                    stringResource(R.string.mod_feature_requirement_cache)
                ),
                Triple(
                    stringResource(R.string.mod_feature_summary_backup),
                    stringResource(R.string.mod_feature_location_auto_backup),
                    stringResource(R.string.mod_feature_requirement_backup)
                ),
                Triple(
                    stringResource(R.string.mod_feature_summary_ab_loop),
                    stringResource(R.string.mod_feature_location_ab_loop),
                    stringResource(R.string.mod_feature_requirement_ab_loop)
                ),
                Triple(
                    stringResource(R.string.mod_feature_summary_autoeq),
                    stringResource(R.string.mod_feature_location_autoeq),
                    stringResource(R.string.mod_feature_requirement_autoeq)
                ),
                Triple(
                    stringResource(R.string.mod_feature_summary_stereo_controls),
                    stringResource(R.string.mod_feature_location_mod_settings),
                    stringResource(R.string.mod_feature_requirement_stereo_controls)
                ),
                Triple(
                    stringResource(R.string.mod_feature_summary_vivi_wrapped),
                    stringResource(R.string.mod_feature_location_vivi_wrapped),
                    stringResource(R.string.mod_feature_requirement_vivi_wrapped)
                ),
                Triple(
                    stringResource(R.string.mod_feature_summary_dual_lyrics),
                    stringResource(R.string.mod_feature_location_lyrics),
                    stringResource(R.string.mod_feature_requirement_dual_lyrics)
                ),
                Triple(
                    stringResource(R.string.mod_feature_summary_local_metadata),
                    stringResource(R.string.mod_feature_location_song_menu),
                    stringResource(R.string.mod_feature_requirement_local_metadata)
                )
            ).forEach { (feature, location, requirement) ->
                Row(
                    verticalAlignment = Alignment.Top,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = "•",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.primary
                    )
                    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text(
                            text = feature,
                            style = MaterialTheme.typography.bodyMedium
                        )
                        Text(
                            text = location,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Text(
                            text = requirement,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(20.dp))
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 8.dp),
            shape = RoundedCornerShape(16.dp),
            color = MaterialTheme.colorScheme.surfaceContainerHigh
        ) {
            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Text(
                    text = stringResource(R.string.mod_feedback_title),
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold
                )
                Text(
                    text = stringResource(R.string.mod_feedback_message),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Text(
                    text = stringResource(R.string.mod_feedback_github_link),
                    modifier = Modifier
                        .clip(RoundedCornerShape(4.dp))
                        .clickable {
                            uriHandler.safeOpenUri(
                                context,
                                "https://github.com/hirocomp/Vivi-Music-Mod/issues"
                            )
                        }
                        .padding(vertical = 4.dp),
                    style = MaterialTheme.typography.labelLarge.copy(
                        textDecoration = androidx.compose.ui.text.style.TextDecoration.Underline
                    ),
                    color = MaterialTheme.colorScheme.onSurface
                )
            }
        }

        Spacer(modifier = Modifier.height(16.dp))
    }

    TopAppBar(
        title = {},
        scrollBehavior = scrollBehavior,
        navigationIcon = {
            IconButton(
                onClick = { navController.navigateUp() },
                onLongClick = navController::backToMain
            ) {
                Icon(
                    painterResource(R.drawable.arrow_back),
                    contentDescription = null,
                )
            }
        }
    )
}

@Composable
private fun modFeatureItem(
    titleRes: Int,
    descriptionRes: Int,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit
) = Material3SettingsItem(
    title = { Text(stringResource(titleRes)) },
    description = { Text(stringResource(descriptionRes)) },
    trailingContent = {
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange
        )
    },
    onClick = { onCheckedChange(!checked) }
)
