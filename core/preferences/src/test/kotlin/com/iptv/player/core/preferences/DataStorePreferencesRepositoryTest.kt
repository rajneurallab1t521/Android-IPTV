package com.iptv.player.core.preferences

import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import com.iptv.player.domain.repository.ThemePreference
import java.io.File
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

class DataStorePreferencesRepositoryTest {

    @get:Rule
    val tempFolder = TemporaryFolder()

    @Test
    fun `updates and reads non-secret preferences with safe bounds`() = runTest {
        val ds = PreferenceDataStoreFactory.create(
            scope = backgroundScope,
            produceFile = { File(tempFolder.newFolder("ds"), "test.preferences_pb") },
        )
        val repo = DataStorePreferencesRepository(ds)

        val defaults = repo.observePreferences().first()
        assertEquals(ThemePreference.DARK, defaults.theme)
        assertTrue(defaults.wifiOnlyDownloads)
        assertFalse(defaults.autoDeleteWatchedDownloads)

        repo.updateTheme(ThemePreference.LIGHT)
        repo.setMaxConcurrentDownloads(99) // clamped to 2
        repo.setOfflineStorageQuotaMb(10L) // clamped to 256

        val updated = repo.observePreferences().first()
        assertEquals(ThemePreference.LIGHT, updated.theme)
        assertEquals(2, updated.maxConcurrentDownloads)
        assertEquals(256L, updated.offlineStorageQuotaMb)
    }
}
