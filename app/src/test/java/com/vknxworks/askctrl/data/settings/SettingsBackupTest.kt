package com.vknxworks.askctrl.data.settings

import com.vknxworks.askctrl.data.store.Project
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Test

class SettingsBackupTest {
    @Test
    fun roundTrip() {
        val p = AppSettings(defaultModel = "claude-sonnet-5-5", endpoints = listOf(CustomEndpoint("ep-abc", "Ollama", "http://127.0.0.1:11434/v1", listOf("llama3.2"))))
        val projects = listOf(Project(id = "pr1", name = "Work", instructions = "Be formal"))
        val text = SettingsBackups.export(p, true, false, projects, "0.1.0", "2026-12-14T12:00:00+01:00")
        assertFalse(text.lowercase().contains("sk-"))
        assertTrue(text.contains("\"base_url\""))
        val e = SettingsBackups.parse(text)
        val q = SettingsBackups.apply(e.settings, AppSettings())
        assertEquals("claude-sonnet-5-5", q.defaultModel)
        assertEquals(1, q.endpoints.size)
        assertEquals("Be formal", e.projects[0].instructions)
        assertEquals(true, e.settings.wallpaperColour)
    }

    /** A file written by AskCtrl for Linux (export in backup.rs) restores here. */
    @Test
    fun fromLinux() {
        val linux = """{"app":"AskCtrl","format":1,"created":"2026-12-14T12:00:00+01:00","appVersion":"1.0.1","settings":{"theme":"dark","wallpaperColour":false,
            "reduceTransparency":true,"defaultProvider":"openai","defaultModel":"gpt-6.2-sol","maxTokens":8000,"temperature":0.7,"effort":"low","showThinking":false,
            "thinkingBudget":2048,"webSearch":true,"caching":false,"fallbacks":false,"aboutYou":"I'm a nurse","enterSends":true,"anthropicUrl":"https://api.anthropic.com",
            "openaiUrl":"https://api.openai.com/v1","endpoints":[{"id":"ep-x1","name":"Ollama","base_url":"http://127.0.0.1:11434/v1","models":["llama3.2"]}],
            "prices":[{"model":"llama3.2","input":0.5,"output":1.0}]},"projects":[{"id":"abc123","name":"Garden","instructions":"Short","provider":"","model":"","created":5}]}"""
        val e = SettingsBackups.parse(linux)
        val s = SettingsBackups.apply(e.settings, AppSettings())
        assertEquals("openai", s.defaultProvider)
        assertEquals(8000, s.maxTokens)
        assertEquals(0.7, s.temperature!!, 0.0)
        assertEquals("I'm a nurse", s.aboutYou)
        assertEquals("http://127.0.0.1:11434/v1", s.endpoints[0].baseUrl)
        assertEquals(0.5 to 1.0, s.price("llama3.2"))
        assertEquals("Garden", e.projects[0].name)
    }

    @Test
    fun rejects() {
        for ((text, newer) in listOf("{\"app\":\"AskCtrl\",\"format\":2}" to true, "{\"app\":\"Other\"}" to false, "{}" to false, "not json" to false)) {
            try {
                SettingsBackups.parse(text)
                fail(text)
            } catch (e: BackupFormatException) {
                assertEquals(text, newer, e.newer)
            }
        }
        // An endpoint with a bad address makes the file invalid.
        try {
            SettingsBackups.parse("""{"app":"AskCtrl","settings":{"endpoints":[{"id":"ep-1","name":"x","base_url":"ftp://x"}]}}""")
            fail()
        } catch (_: BackupFormatException) {
        }
    }

    @Test
    fun privacyOnlyStricter() {
        val cur = AppSettings(lockTimeout = LockTimeout.MINUTE_1, hideScreenshots = true)
        val loose = SettingsBackups.apply(ExportedSettings(lockTimeout = "RESTART", hideScreenshots = false, hideRecents = true), cur)
        assertEquals(LockTimeout.MINUTE_1, loose.lockTimeout)
        assertTrue(loose.hideScreenshots)
        assertTrue(loose.hideRecents)
        val strict = SettingsBackups.apply(ExportedSettings(lockTimeout = "IMMEDIATELY"), cur)
        assertEquals(LockTimeout.IMMEDIATELY, strict.lockTimeout)
        // Missing temperature means "the model's own", as on Linux; out-of-range values are ignored.
        assertNull(SettingsBackups.apply(ExportedSettings(), AppSettings(temperature = 0.3)).temperature)
        assertEquals(16000, SettingsBackups.apply(ExportedSettings(maxTokens = 5), AppSettings()).maxTokens)
    }
}
