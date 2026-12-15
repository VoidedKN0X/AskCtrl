package com.vknxworks.askctrl.data.settings

import com.vknxworks.askctrl.data.store.Project
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

/** The settings in a backup, all optional: anything missing or not valid keeps its value. Same names as AskCtrl for Linux. */
@Serializable
data class ExportedSettings(
    val theme: String? = null,
    val wallpaperColour: Boolean? = null,
    val reduceTransparency: Boolean? = null,
    val defaultProvider: String? = null,
    val defaultModel: String? = null,
    val maxTokens: Int? = null,
    val temperature: Double? = null,
    val effort: String? = null,
    val showThinking: Boolean? = null,
    val thinkingBudget: Int? = null,
    val webSearch: Boolean? = null,
    val caching: Boolean? = null,
    val fallbacks: Boolean? = null,
    val aboutYou: String? = null,
    val enterSends: Boolean? = null,
    val anthropicUrl: String? = null,
    val openaiUrl: String? = null,
    val endpoints: List<CustomEndpoint>? = null,
    val prices: List<Price>? = null,
    // Android's own (AskCtrl for Linux ignores them): privacy, only ever made stricter by a restore.
    val lockTimeout: String? = null,
    val hideScreenshots: Boolean? = null,
    val hideRecents: Boolean? = null,
)

/**
 * A settings backup in AskCtrl for Linux's format (`"app": "AskCtrl", "format": 1`), so a file from either
 * restores on the other: defaults, your servers (without their keys), prices, custom instructions and projects.
 * Never an API key, the app lock or a chat.
 */
@Serializable
data class SettingsExport(
    val app: String = "",
    val format: Long = SettingsBackups.FORMAT,
    val created: String? = null,
    val appVersion: String? = null,
    val settings: ExportedSettings = ExportedSettings(),
    val projects: List<Project> = emptyList(),
)

class BackupFormatException(val newer: Boolean) : Exception()

object SettingsBackups {
    const val APP = "AskCtrl"
    const val FORMAT = 1L
    const val MAX_BYTES = 1024 * 1024
    private val EFFORTS = listOf("", "none", "low", "medium", "high", "xhigh", "max")

    private val json = Json {
        ignoreUnknownKeys = true
        prettyPrint = true
        encodeDefaults = true
        explicitNulls = false
    }

    fun export(s: AppSettings, wallpaperColour: Boolean, reduceTransparency: Boolean, projects: List<Project>, appVersion: String, now: String): String =
        json.encodeToString(
            SettingsExport.serializer(),
            SettingsExport(
                app = APP,
                created = now,
                appVersion = appVersion,
                settings = ExportedSettings(
                    theme = s.theme, wallpaperColour = wallpaperColour, reduceTransparency = reduceTransparency,
                    defaultProvider = s.defaultProvider, defaultModel = s.defaultModel, maxTokens = s.maxTokens,
                    temperature = s.temperature, effort = s.effort, showThinking = s.showThinking, thinkingBudget = s.thinkingBudget,
                    webSearch = s.webSearch, caching = s.caching, fallbacks = s.fallbacks, aboutYou = s.aboutYou,
                    enterSends = s.enterSends, anthropicUrl = s.anthropicUrl, openaiUrl = s.openaiUrl,
                    endpoints = s.endpoints, prices = s.prices,
                    lockTimeout = s.lockTimeout.name, hideScreenshots = s.hideScreenshots, hideRecents = s.hideRecents,
                ),
                projects = projects,
            ),
        )

    fun urlOk(u: String) = (u.startsWith("https://") || u.startsWith("http://")) && u.length < 500 && u.none { it.isWhitespace() }

    fun idOk(s: String) = s.isNotEmpty() && s.length <= 64 && s.all { it in 'a'..'z' || it in 'A'..'Z' || it in '0'..'9' || it == '-' }

    /** Reads and checks a backup. Nothing changes here. */
    fun parse(text: String): SettingsExport {
        val e = runCatching { json.decodeFromString(SettingsExport.serializer(), text) }.getOrNull() ?: throw BackupFormatException(newer = false)
        if (e.app != APP) throw BackupFormatException(newer = false)
        if (e.format > FORMAT) throw BackupFormatException(newer = true)
        val epsOk = e.settings.endpoints?.let { l -> l.size <= 50 && l.all { idOk(it.id) && urlOk(it.baseUrl) && it.name.length <= 100 } } ?: true
        val projectsOk = e.projects.size <= 500 && e.projects.all { idOk(it.id) && it.name.length <= 200 }
        if (!epsOk || !projectsOk) throw BackupFormatException(newer = false)
        return e
    }

    /**
     * [s] applied to [cur]: settings are replaced (anything missing or not valid keeps its value); Android's privacy
     * settings only get stricter: "Lock again" sooner, never later, and the hide switches on, never off.
     */
    fun apply(s: ExportedSettings, cur: AppSettings): AppSettings {
        var p = cur
        s.theme?.takeIf { it in listOf("system", "light", "dark", "black") }?.let { p = p.copy(theme = it) }
        s.effort?.takeIf { it in EFFORTS }?.let { p = p.copy(effort = it) }
        s.defaultProvider?.takeIf { idOk(it) }?.let { p = p.copy(defaultProvider = it) }
        s.defaultModel?.takeIf { it.isNotEmpty() && it.length < 200 }?.let { p = p.copy(defaultModel = it) }
        s.maxTokens?.takeIf { it in 16..128_000 }?.let { p = p.copy(maxTokens = it) }
        if (s.temperature == null || s.temperature in 0.0..2.0) p = p.copy(temperature = s.temperature)
        s.thinkingBudget?.takeIf { it in 0..64_000 }?.let { p = p.copy(thinkingBudget = it) }
        s.aboutYou?.takeIf { it.length < 20_000 }?.let { p = p.copy(aboutYou = it) }
        s.anthropicUrl?.takeIf { urlOk(it) }?.let { p = p.copy(anthropicUrl = it) }
        s.openaiUrl?.takeIf { urlOk(it) }?.let { p = p.copy(openaiUrl = it) }
        s.endpoints?.let { p = p.copy(endpoints = it) }
        s.prices?.let { l -> p = p.copy(prices = l.filter { it.input >= 0 && it.output >= 0 && it.model.isNotEmpty() }) }
        s.showThinking?.let { p = p.copy(showThinking = it) }
        s.webSearch?.let { p = p.copy(webSearch = it) }
        s.caching?.let { p = p.copy(caching = it) }
        s.fallbacks?.let { p = p.copy(fallbacks = it) }
        s.enterSends?.let { p = p.copy(enterSends = it) }
        val lock = LockTimeout.entries.firstOrNull { it.name == s.lockTimeout }
        if (lock != null && lock.ordinal <= p.lockTimeout.ordinal) p = p.copy(lockTimeout = lock)
        p = p.copy(hideScreenshots = p.hideScreenshots || s.hideScreenshots == true, hideRecents = p.hideRecents || s.hideRecents == true)
        return p
    }
}
