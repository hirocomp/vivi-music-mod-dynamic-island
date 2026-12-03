/**
 * vivimusic Project (C) 2026
 * Licensed under GPL-3.0 | See git history for contributors
 */
package com.music.vivi.ui.screens.equalizer

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.music.vivi.R
import com.music.vivi.eq.data.ParametricEQBand
import com.music.vivi.eq.data.SavedEQProfile

@Composable
internal fun AutoEqProfileEditorDialog(
    profile: SavedEQProfile,
    onDismiss: () -> Unit,
    onSave: (name: String, preamp: Double, bands: List<ParametricEQBand>) -> Unit
) {
    var name by remember(profile.id) { mutableStateOf("${profile.name} (edited)") }
    var preamp by remember(profile.id) { mutableFloatStateOf(profile.preamp.toFloat()) }
    val bands = remember(profile.id) {
        mutableStateListOf(*profile.bands.toTypedArray())
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.eq_edit_profile_title)) },
        text = {
            Column(
                modifier = Modifier
                    .heightIn(max = 520.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text(stringResource(R.string.eq_edit_profile_note))
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    modifier = Modifier.fillMaxWidth(),
                    label = { Text(stringResource(R.string.eq_profile_copy_name)) },
                    singleLine = true
                )
                Column {
                    Text(stringResource(R.string.eq_preamp_value, preamp))
                    Slider(
                        value = preamp,
                        onValueChange = { preamp = it },
                        valueRange = -50f..50f
                    )
                }
                bands.forEachIndexed { index, band ->
                    Column {
                        Text(
                            stringResource(
                                R.string.eq_filter_details,
                                index + 1,
                                band.filterType.name,
                                band.frequency,
                                band.q
                            )
                        )
                        Text(stringResource(R.string.eq_gain_value, band.gain))
                        Slider(
                            value = band.gain.toFloat(),
                            onValueChange = { gain ->
                                bands[index] = band.copy(gain = gain.toDouble())
                            },
                            valueRange = -30f..30f
                        )
                    }
                }
            }
        },
        confirmButton = {
            TextButton(
                onClick = { onSave(name.trim(), preamp.toDouble(), bands.toList()) },
                enabled = name.isNotBlank()
            ) {
                Text(stringResource(R.string.eq_save_profile_copy_apply))
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(stringResource(android.R.string.cancel))
            }
        }
    )
}
