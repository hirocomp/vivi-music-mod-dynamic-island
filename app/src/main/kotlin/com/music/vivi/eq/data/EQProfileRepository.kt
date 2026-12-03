/**
 * vivimusic Project (C) 2026
 * Licensed under GPL-3.0 | See git history for contributors
 */
package com.music.vivi.eq.data

import android.content.Context
import android.content.SharedPreferences
import android.media.AudioDeviceInfo
import android.os.Build
import androidx.core.content.edit
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable
import kotlinx.serialization.decodeFromString
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.contentOrNull
import java.io.File
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder
import java.util.Locale
import java.util.UUID
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Saved EQ Profile with metadata
 */
@Serializable
data class SavedEQProfile(
    val id: String,                       // Unique identifier
    val name: String,                     // Display name
    val deviceModel: String,              // e.g., "Sony WH-1000XM4"
    val bands: List<ParametricEQBand>,    // EQ bands
    val preamp: Double = 0.0,             // Preamp gain in dB
    val isCustom: Boolean = false,        // Whether this is a custom imported profile
    val isActive: Boolean = false,        // Whether this profile is currently active
    val addedTimestamp: Long = System.currentTimeMillis()
)

data class AutoEqProfile(
    val path: String,
    val name: String
)

private data class AutoEqDirectoryItem(
    val name: String,
    val path: String,
    val isDirectory: Boolean
)

private class AutoEqCatalogHttpException(val statusCode: Int) :
    IOException("AutoEq catalog request returned HTTP $statusCode")

/**
 * Repository for managing EQ profiles
 * Handles saving, loading, and activating EQ profiles
 */
@Singleton
class EQProfileRepository @Inject constructor(
    @ApplicationContext private val context: Context
) {
    private val prefs: SharedPreferences = context.getSharedPreferences(
        "nanosonic_eq_profiles",
        Context.MODE_PRIVATE
    )

    private val json = Json {
        ignoreUnknownKeys = true
        prettyPrint = true
    }

    private val _profiles = MutableStateFlow<List<SavedEQProfile>>(emptyList())
    val profiles: StateFlow<List<SavedEQProfile>> = _profiles.asStateFlow()

    private val _activeProfile = MutableStateFlow<SavedEQProfile?>(null)
    val activeProfile: StateFlow<SavedEQProfile?> = _activeProfile.asStateFlow()

    companion object {
        private const val KEY_PROFILES = "eq_profiles"
        private const val KEY_ACTIVE_PROFILE_ID = "active_profile_id"
        private const val KEY_DEVICE_PROFILE_IDS = "device_profile_ids"

        private fun deviceAddress(device: AudioDeviceInfo): String? {
            return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                try {
                    device.address.takeIf(String::isNotBlank)
                } catch (_: SecurityException) {
                    null
                }
            } else {
                null
            }
        }

        fun deviceKey(device: AudioDeviceInfo): String {
            val address = deviceAddress(device)
            if (address != null) return "bluetooth:$address"

            val name = device.productName.toString().trim().lowercase(Locale.ROOT)
            return "${device.type}:$name:${device.id}"
        }

        private fun legacyDeviceKey(device: AudioDeviceInfo): String {
            val identifier = deviceAddress(device)
                ?: device.productName.toString().trim().lowercase(Locale.ROOT)
            return "${device.type}:$identifier"
        }
    }

    init {
        loadProfiles()
    }

    /**
     * Load all saved profiles from SharedPreferences
     */
    private fun loadProfiles() {
        try {
            val profilesJson = prefs.getString(KEY_PROFILES, null)
            if (profilesJson != null) {
                val loadedProfiles = json.decodeFromString<List<SavedEQProfile>>(profilesJson)
                _profiles.value = loadedProfiles

                // Load active profile
                val activeId = prefs.getString(KEY_ACTIVE_PROFILE_ID, null)
                _activeProfile.value = loadedProfiles.find { it.id == activeId }
            }
        } catch (e: Exception) {
            println("Error loading EQ profiles: ${e.message}")
            _profiles.value = emptyList()
            _activeProfile.value = null
        }
    }

    /**
     * Save a new EQ profile
     */
    suspend fun saveProfile(profile: SavedEQProfile) = withContext(Dispatchers.IO) {
        val currentProfiles = _profiles.value.toMutableList()

        // Check if profile with same ID already exists
        val existingIndex = currentProfiles.indexOfFirst { it.id == profile.id }

        if (existingIndex >= 0) {
            // Update existing profile
            currentProfiles[existingIndex] = profile
        } else {
            // Add new profile
            currentProfiles.add(profile)
        }

        // Save to SharedPreferences
        val profilesJson = json.encodeToString<List<SavedEQProfile>>(currentProfiles)
        prefs.edit { putString(KEY_PROFILES, profilesJson) }

        _profiles.value = currentProfiles
    }

    /**
     * Delete a profile
     */
    suspend fun deleteProfile(profileId: String) = withContext(Dispatchers.IO) {
        val currentProfiles = _profiles.value.toMutableList()
        currentProfiles.removeAll { it.id == profileId }

        val profilesJson = json.encodeToString<List<SavedEQProfile>>(currentProfiles)
        prefs.edit { putString(KEY_PROFILES, profilesJson) }

        // If deleted profile was active, clear active profile
        if (_activeProfile.value?.id == profileId) {
            _activeProfile.value = null
            prefs.edit { remove(KEY_ACTIVE_PROFILE_ID) }
        }

        val deviceAssignments = getDeviceAssignments().filterValues { it != profileId }
        prefs.edit { putString(KEY_DEVICE_PROFILE_IDS, json.encodeToString(deviceAssignments)) }
        _profiles.value = currentProfiles
    }

    suspend fun assignProfileToDevice(device: AudioDeviceInfo, profileId: String?) =
        withContext(Dispatchers.IO) {
            val assignments = getDeviceAssignments().toMutableMap()
            val deviceKey = deviceKey(device)
            assignments.remove(legacyDeviceKey(device))
            if (profileId == null) assignments.remove(deviceKey) else assignments[deviceKey] = profileId
            prefs.edit { putString(KEY_DEVICE_PROFILE_IDS, json.encodeToString(assignments)) }
        }

    fun profileForDevice(deviceKey: String): SavedEQProfile? {
        val profileId = getDeviceAssignments()[deviceKey] ?: return null
        return _profiles.value.find { it.id == profileId }
    }

    fun profileForDevice(device: AudioDeviceInfo): SavedEQProfile? {
        val assignments = getDeviceAssignments()
        val profileId = assignments[deviceKey(device)]
            ?: assignments[legacyDeviceKey(device)]
            ?: return null
        return _profiles.value.find { it.id == profileId }
    }

    private fun getDeviceAssignments(): Map<String, String> =
        prefs.getString(KEY_DEVICE_PROFILE_IDS, null)
            ?.let { json.decodeFromString<Map<String, String>>(it) }
            .orEmpty()

    /**
     * Set a profile as active (only one profile can be active at a time)
     * Pass null to deactivate all profiles
     */
    suspend fun setActiveProfile(profileId: String?) = withContext(Dispatchers.IO) {
        val currentProfiles = _profiles.value

        if (profileId == null) {
            // Deactivate all profiles
            _activeProfile.value = null
            prefs.edit { remove(KEY_ACTIVE_PROFILE_ID) }
        } else {
            val profile = currentProfiles.find { it.id == profileId }
            _activeProfile.value = profile
            prefs.edit { putString(KEY_ACTIVE_PROFILE_ID, profileId) }
        }
    }

    /**
     * Get all saved profiles
     */
    fun getAllProfiles(): List<SavedEQProfile> {
        return _profiles.value
    }

    /**
     * Get active profile
     */
    fun getActiveProfile(): SavedEQProfile? {
        return _activeProfile.value
    }

    /**
     * Import a custom EQ profile from ParametricEQ data
     */
    suspend fun importCustomProfile(
        name: String,
        parametricEQ: ParametricEQ
    ) = withContext(Dispatchers.IO) {
        // Generate unique ID for custom profile
        val id = "custom_${System.currentTimeMillis()}_${name.hashCode()}"

        val customProfile = SavedEQProfile(
            id = id,
            name = name,
            deviceModel = name,
            bands = parametricEQ.bands,  // Already ParametricEQBand
            preamp = parametricEQ.preamp,
            isActive = false,
            isCustom = true // Ensure this flag is set!
        )

        saveProfile(customProfile)
    }

    suspend fun searchAutoEqProfiles(query: String): List<AutoEqProfile> =
        withContext(Dispatchers.IO) {
            val search = query.trim()
            if (search.length < 2) return@withContext emptyList()

            loadAutoEqProfilePaths()
                .filter { it.contains(search, ignoreCase = true) }
                .map { path ->
                    AutoEqProfile(
                        path = path,
                        name = path.removePrefix("results/")
                            .substringBeforeLast("/")
                            .replace("/", " > ")
                    )
                }
                .distinctBy { it.path }
                .take(50)
        }

    suspend fun importAutoEqProfile(profile: AutoEqProfile): SavedEQProfile =
        withContext(Dispatchers.IO) {
            val eq = ParametricEQParser.parseText(downloadAutoEqProfile(profile.path))
            val errors = ParametricEQParser.validate(eq)
            if (errors.isNotEmpty()) throw IOException(errors.first())
            val savedProfile = SavedEQProfile(
                id = "autoeq_${UUID.nameUUIDFromBytes(profile.path.toByteArray())}",
                name = profile.name,
                deviceModel = profile.name,
                bands = eq.bands,
                preamp = eq.preamp,
                isCustom = true
            )
            saveProfile(savedProfile)
            savedProfile
        }

    private fun downloadAutoEqProfile(path: String): String {
        val encodedPath = path.split('/')
            .joinToString("/") { URLEncoder.encode(it, "UTF-8").replace("+", "%20") }
        val connection = URL(
            "https://raw.githubusercontent.com/jaakkopasanen/AutoEq/master/$encodedPath"
        ).openConnection() as HttpURLConnection
        connection.connectTimeout = 15_000
        connection.readTimeout = 20_000
        connection.setRequestProperty("User-Agent", "ViviMusic")
        return try {
            when (connection.responseCode) {
                HttpURLConnection.HTTP_OK ->
                    connection.inputStream.bufferedReader().use { it.readText() }
                HttpURLConnection.HTTP_NOT_FOUND -> {
                    val directory = path.substringBeforeLast("/")
                    val actualProfile = fetchAutoEqDirectory(directory)
                        .firstOrNull { !it.isDirectory && isParametricEqPath(it.name) }
                        ?.path
                        ?: throw IOException("AutoEq profile was not found in its directory")
                    if (actualProfile == path) throw IOException("AutoEq profile request returned HTTP 404")
                    downloadAutoEqProfile(actualProfile)
                }
                else -> throw IOException("AutoEq profile request returned HTTP ${connection.responseCode}")
            }
        } finally {
            connection.disconnect()
        }
    }

    private fun loadAutoEqProfilePaths(): List<String> {
        val cacheFile = File(context.filesDir, "autoeq-profile-paths.json")
        val cached = if (cacheFile.exists()) {
            runCatching { json.decodeFromString<List<String>>(cacheFile.readText()) }.getOrNull()
        } else {
            null
        }
        if (cached != null) return cached

        val paths = try {
            loadAutoEqProfilePathsFromApi()
        } catch (error: AutoEqCatalogHttpException) {
            if (error.statusCode != HttpURLConnection.HTTP_FORBIDDEN) throw error
            loadAutoEqProfilePathsFromHtml()
        }
        if (paths.isEmpty()) throw IOException("AutoEq catalog did not contain parametric profiles")
        cacheFile.writeText(json.encodeToString(paths))
        return paths
    }

    private fun loadAutoEqProfilePathsFromApi(): List<String> {
        val root = fetchAutoEqTree("master", recursive = false)
        val resultsTreeSha = root["tree"]?.jsonArray.orEmpty()
            .firstNotNullOfOrNull { entry ->
                entry.jsonObject.takeIf {
                    it["path"]?.jsonPrimitive?.contentOrNull == "results" &&
                        it["type"]?.jsonPrimitive?.contentOrNull == "tree"
                }?.get("sha")?.jsonPrimitive?.contentOrNull
            }
            ?: throw IOException("AutoEq catalog does not contain a results directory")
        val paths = collectAutoEqProfilePaths(resultsTreeSha, "results")
        return paths
    }

    private fun collectAutoEqProfilePaths(treeSha: String, pathPrefix: String): List<String> {
        val recursiveTree = fetchAutoEqTree(treeSha, recursive = true)
        val recursiveEntries = recursiveTree["tree"]?.jsonArray
            ?: throw IOException("AutoEq catalog response did not contain a tree")
        if (recursiveTree["truncated"]?.jsonPrimitive?.booleanOrNull != true) {
            return recursiveEntries.mapNotNull { entry ->
                entry.jsonObject["path"]?.jsonPrimitive?.contentOrNull
                    ?.takeIf(::isParametricEqPath)
                    ?.let { "$pathPrefix/$it" }
            }
        }

        val directEntries = fetchAutoEqTree(treeSha, recursive = false)["tree"]?.jsonArray
            ?: throw IOException("AutoEq catalog response did not contain a tree")
        return buildList {
            directEntries.forEach { entry ->
                val item = entry.jsonObject
                val path = item["path"]?.jsonPrimitive?.contentOrNull ?: return@forEach
                when (item["type"]?.jsonPrimitive?.contentOrNull) {
                    "blob" -> if (isParametricEqPath(path)) add("$pathPrefix/$path")
                    "tree" -> {
                        val childSha = item["sha"]?.jsonPrimitive?.contentOrNull
                            ?: throw IOException("AutoEq catalog directory did not contain a tree ID")
                        addAll(collectAutoEqProfilePaths(childSha, "$pathPrefix/$path"))
                    }
                }
            }
        }
    }

    private fun isParametricEqPath(path: String): Boolean =
        path.endsWith("ParametricEQ.txt")

    private fun fetchAutoEqTree(treeSha: String, recursive: Boolean): JsonObject {
        val recursiveParameter = if (recursive) "?recursive=1" else ""
        val connection = URL(
            "https://api.github.com/repos/jaakkopasanen/AutoEq/git/trees/$treeSha$recursiveParameter"
        ).openConnection() as HttpURLConnection
        connection.connectTimeout = 15_000
        connection.readTimeout = 30_000
        connection.setRequestProperty("Accept", "application/vnd.github+json")
        connection.setRequestProperty("User-Agent", "ViviMusic")
        return try {
            if (connection.responseCode != HttpURLConnection.HTTP_OK) {
                throw AutoEqCatalogHttpException(connection.responseCode)
            }
            json.parseToJsonElement(connection.inputStream.bufferedReader().use { it.readText() }).jsonObject
        } finally {
            connection.disconnect()
        }
    }

    private fun loadAutoEqProfilePathsFromHtml(): List<String> {
        val profiles = linkedSetOf<String>()

        fun visitDirectory(path: String, depth: Int) {
            val entries = fetchAutoEqDirectory(path)
            profiles += entries
                .filter { !it.isDirectory && isParametricEqPath(it.name) }
                .map { it.path }

            val directories = entries.filter(AutoEqDirectoryItem::isDirectory)
            if (directories.isEmpty()) return

            if ((depth >= 2 && directories.size > 12) || depth >= 5) {
                directories.forEach { directory ->
                    profiles += "${directory.path}/${directory.name} ParametricEQ.txt"
                }
            } else {
                directories.forEach { directory ->
                    visitDirectory(directory.path, depth + 1)
                }
            }
        }

        visitDirectory("results", 0)
        return profiles.toList()
    }

    private fun fetchAutoEqDirectory(path: String): List<AutoEqDirectoryItem> {
        val encodedPath = path.split('/')
            .joinToString("/") { URLEncoder.encode(it, "UTF-8").replace("+", "%20") }
        val connection = URL("https://github.com/jaakkopasanen/AutoEq/tree/master/$encodedPath")
            .openConnection() as HttpURLConnection
        connection.connectTimeout = 15_000
        connection.readTimeout = 60_000
        connection.setRequestProperty(
            "User-Agent",
            "Mozilla/5.0 (Linux; Android 14; Mobile) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/131.0 Mobile Safari/537.36"
        )
        connection.setRequestProperty("Accept", "text/html")
        return try {
            if (connection.responseCode != HttpURLConnection.HTTP_OK) {
                throw IOException("AutoEq directory request returned HTTP ${connection.responseCode}")
            }
            val html = connection.inputStream.bufferedReader().use { it.readText() }
            val marker = """data-target="react-app.embeddedData">"""
            val dataStart = html.indexOf(marker)
            if (dataStart < 0) throw IOException("AutoEq directory response did not contain its listing")
            val jsonStart = dataStart + marker.length
            val jsonEnd = html.indexOf("</script>", jsonStart)
            if (jsonEnd < 0) throw IOException("AutoEq directory listing was incomplete")
            val treeItems = json.parseToJsonElement(html.substring(jsonStart, jsonEnd))
                .jsonObject["payload"]?.jsonObject
                ?.get("codeViewTreeRoute")?.jsonObject
                ?.get("tree")?.jsonObject
                ?.get("items")?.jsonArray
                ?: throw IOException("AutoEq directory response did not contain a tree")
            treeItems.mapNotNull { item ->
                val value = item.jsonObject
                val name = value["name"]?.jsonPrimitive?.contentOrNull ?: return@mapNotNull null
                val itemPath = value["path"]?.jsonPrimitive?.contentOrNull ?: return@mapNotNull null
                AutoEqDirectoryItem(
                    name = name,
                    path = itemPath,
                    isDirectory = value["contentType"]?.jsonPrimitive?.contentOrNull == "directory"
                )
            }
        } finally {
            connection.disconnect()
        }
    }

    /**
     * Get profiles sorted by type: AutoEQ first, then custom profiles
     * Within each group, sort by timestamp (newest first)
     */
    fun getSortedProfiles(): List<SavedEQProfile> {
        // Only custom profiles are supported now
        return _profiles.value
            .filter { it.isCustom }
            .sortedByDescending { it.addedTimestamp }
    }
}
