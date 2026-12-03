/**
 * vivimusic Project (C) 2026
 * Licensed under GPL-3.0 | See git history for contributors
 */
package com.music.vivi.ui.screens.equalizer

import android.media.AudioDeviceInfo
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.music.vivi.eq.EqualizerService
import com.music.vivi.eq.data.AutoEqProfile
import com.music.vivi.eq.data.EQProfileRepository
import com.music.vivi.eq.data.ParametricEQBand
import com.music.vivi.eq.data.ParametricEQParser
import com.music.vivi.eq.data.SavedEQProfile
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import java.io.InputStream
import java.util.UUID
import javax.inject.Inject

/**
 * ViewModel for EQ Screen
 * Manages EQ profiles and applies them to the EqualizerService
 */
@HiltViewModel
class EQViewModel @Inject constructor(
    private val eqProfileRepository: EQProfileRepository,
    private val equalizerService: EqualizerService
) : ViewModel() {

    private val _state = MutableStateFlow(EQState())
    val state: StateFlow<EQState> = _state.asStateFlow()
    private var autoEqSearchJob: Job? = null
    private var autoEqSearchRequestId = 0

    init {
        loadProfiles()
    }

    /**
     * Load all saved EQ profiles (sorted: AutoEQ first, then custom)
     */
    private fun loadProfiles() {
        // Observe profiles changes
        viewModelScope.launch {
            eqProfileRepository.profiles.collect { _ ->
                val sortedProfiles = eqProfileRepository.getSortedProfiles()
                _state.update {
                    it.copy(profiles = sortedProfiles)
                }
            }
        }

        // Observe active profile changes separately
        viewModelScope.launch {
            eqProfileRepository.activeProfile.collect { activeProfile ->
                _state.update {
                    it.copy(activeProfileId = activeProfile?.id)
                }
            }
        }
    }

    /**
     * Select and apply an EQ profile
     * Pass null to disable EQ
     */
    fun selectProfile(profileId: String?) {
        viewModelScope.launch {
            if (profileId == null) {
                // Disable EQ
                equalizerService.disable()
                eqProfileRepository.setActiveProfile(null)
            } else {
                // Apply the selected profile
                val profile = _state.value.profiles.find { it.id == profileId }
                if (profile != null) {
                    val result = equalizerService.applyProfile(profile)
                    result.onSuccess {
                        eqProfileRepository.setActiveProfile(profileId)
                    }.onFailure { e ->
                        _state.update { it.copy(error = e.message ?: "Unknown error") }
                    }
                }
            }
        }
    }

    /**
     * Clear error message
     */
    fun clearError() {
        _state.update { it.copy(error = null) }
    }

    /**
     * Delete an EQ profile
     */
    fun deleteProfile(profileId: String) {
        viewModelScope.launch {
            eqProfileRepository.deleteProfile(profileId)
        }
    }

    fun profileAssignedToDevice(device: AudioDeviceInfo): String? =
        eqProfileRepository.profileForDevice(device)?.id

    fun assignProfileToDevice(
        device: AudioDeviceInfo,
        profileId: String?,
        onSaved: () -> Unit
    ) {
        viewModelScope.launch {
            try {
                eqProfileRepository.assignProfileToDevice(device, profileId)
                onSaved()
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (error: Exception) {
                _state.update {
                    it.copy(error = error.message ?: "Could not assign the EQ profile to this device")
                }
            }
        }
    }

    fun searchAutoEq(query: String) {
        val requestId = ++autoEqSearchRequestId
        autoEqSearchJob?.cancel()
        val shouldSearch = query.trim().length >= 2
        _state.update {
            it.copy(
                autoEqQuery = query,
                autoEqResults = emptyList(),
                isAutoEqSearching = shouldSearch,
                autoEqError = null
            )
        }
        if (!shouldSearch) return

        autoEqSearchJob = viewModelScope.launch {
            delay(300)
            try {
                val results = eqProfileRepository.searchAutoEqProfiles(query)
                if (requestId == autoEqSearchRequestId) {
                    _state.update {
                        it.copy(
                            autoEqResults = results,
                            isAutoEqSearching = false,
                            autoEqError = null
                        )
                    }
                }
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (e: Exception) {
                if (requestId == autoEqSearchRequestId) {
                    _state.update {
                        it.copy(
                            isAutoEqSearching = false,
                            autoEqError = e.message ?: "AutoEq search failed"
                        )
                    }
                }
            }
        }
    }

    fun applyAutoEqProfile(profile: AutoEqProfile) {
        _state.update { it.copy(autoEqAppliedName = null) }
        viewModelScope.launch {
            try {
                val savedProfile = eqProfileRepository.importAutoEqProfile(profile)
                val result = equalizerService.applyProfile(savedProfile)
                result.onSuccess {
                    eqProfileRepository.setActiveProfile(savedProfile.id)
                    _state.update { it.copy(activeProfileId = savedProfile.id, autoEqAppliedName = profile.name) }
                }.onFailure { error ->
                    _state.update { it.copy(error = error.message ?: "Could not apply AutoEq profile") }
                }
            } catch (e: Exception) {
                _state.update { it.copy(error = e.message ?: "Could not import AutoEq profile") }
            }
        }
    }

    fun saveEditedProfileCopy(
        source: SavedEQProfile,
        name: String,
        preamp: Double,
        bands: List<ParametricEQBand>,
        onSaved: () -> Unit
    ) {
        val copyName = name.trim()
        if (copyName.isEmpty()) return

        viewModelScope.launch {
            val editedProfile = source.copy(
                id = "edited_${UUID.randomUUID()}",
                name = copyName,
                deviceModel = copyName,
                bands = bands.toList(),
                preamp = preamp,
                isActive = true,
                addedTimestamp = System.currentTimeMillis()
            )
            equalizerService.applyProfile(editedProfile)
                .onSuccess {
                    eqProfileRepository.saveProfile(editedProfile)
                    eqProfileRepository.setActiveProfile(editedProfile.id)
                    _state.update { it.copy(activeProfileId = editedProfile.id) }
                    onSaved()
                }
                .onFailure { error ->
                    _state.update {
                        it.copy(error = error.message ?: "Could not apply edited EQ profile")
                    }
                }
        }
    }

    /**
     * Import a custom EQ profile from a file
     */
    fun importCustomProfile(
        fileName: String,
        inputStream: InputStream,
        onSuccess: () -> Unit,
        onError: (Exception) -> Unit
    ) {
        viewModelScope.launch {
            try {
                // Read the file content
                val content = inputStream.bufferedReader().use { it.readText() }
                inputStream.close()

                // Parse the ParametricEQ format
                val parametricEQ = ParametricEQParser.parseText(content)

                // Validate the parsed EQ
                val validationErrors = ParametricEQParser.validate(parametricEQ)
                if (validationErrors.isNotEmpty()) {
                    onError(Exception("Invalid EQ file: ${validationErrors.first()}"))
                    return@launch
                }

                // Extract profile name from file name (remove .txt extension)
                val profileName = fileName.removeSuffix(".txt")

                // Import the profile
                eqProfileRepository.importCustomProfile(profileName, parametricEQ)

                _state.update { it.copy(importStatus = "Successfully imported $profileName") }
                onSuccess()
            } catch (e: Exception) {
                onError(Exception("Failed to import EQ profile: ${e.message}"))
            }
        }
    }
}