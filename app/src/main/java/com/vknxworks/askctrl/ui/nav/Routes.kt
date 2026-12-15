package com.vknxworks.askctrl.ui.nav

import kotlinx.serialization.Serializable

// Tabs
@Serializable data object ChatsRoute
@Serializable data object ProjectsRoute
@Serializable data object UsageRoute

/** A chat; [isNew]: a new one in [project] that isn't saved until its first message ([shared]: with files handed over). */
@Serializable data class ChatRoute(val id: String, val isNew: Boolean = false, val project: String = "", val shared: Boolean = false)
@Serializable data class ProjectRoute(val id: String)

// Opened from the profile picture: the You page, and Settings, providers and "About you" from there
@Serializable data object YouRoute
@Serializable data object SettingsRoute
@Serializable data object ProvidersRoute
@Serializable data class ProviderRoute(val id: String)
@Serializable data object AboutYouRoute
