/**
 * vivimusic Project (C) 2026
 * Licensed under GPL-3.0 | See git history for contributors
 */
package com.music.vivi.ui.screens.equalizer

import com.music.vivi.eq.data.SavedEQProfile
import com.music.vivi.eq.data.AutoEqProfile

/**
 * UI State for EQ Screen
 */
data class EQState(
    val profiles: List<SavedEQProfile> = emptyList(),
    val activeProfileId: String? = null,
    val importStatus: String? = null,
    val error: String? = null,
    val autoEqQuery: String = "",
    val autoEqResults: List<AutoEqProfile> = emptyList(),
    val isAutoEqSearching: Boolean = false,
    val autoEqError: String? = null,
    val autoEqAppliedName: String? = null
)