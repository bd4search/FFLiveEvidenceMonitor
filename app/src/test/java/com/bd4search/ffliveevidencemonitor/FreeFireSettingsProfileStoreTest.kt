package com.bd4search.ffliveevidencemonitor

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class FreeFireSettingsProfileStoreTest {
    private fun sample(id: String = "profile-1") = FreeFireSettingsProfile(
        profileId = id, edition = FreeFireEdition.FREE_FIRE_MAX, gameVersion = "user-version",
        deviceManufacturer = "Example", deviceModel = "Phone", androidApiLevel = 34,
        displayWidthPx = 1080, displayHeightPx = 2400, refreshRateHz = 120f,
        captureSource = SettingsCaptureSource.MANUAL_ENTRY, capturedAtUtcMs = 1_767_000_000_000,
        settings = listOf(NumericGameSetting("general", 90, 0, 200), NumericGameSetting("red_dot", 75, 0, 200)),
        notes = "user-entered"
    )

    @Test fun savesAndReadsCompleteProfile() {
        val context = org.robolectric.RuntimeEnvironment.getApplication() as Context
        context.deleteDatabase("ff_evidence.db")
        val store = FreeFireSettingsProfileStore(context)
        store.save(sample())
        val loaded = store.get("profile-1")
        assertEquals(sample(), loaded)
        store.close()
    }

    @Test fun replacesExistingProfileById() {
        val context = org.robolectric.RuntimeEnvironment.getApplication() as Context
        context.deleteDatabase("ff_evidence.db")
        val store = FreeFireSettingsProfileStore(context)
        store.save(sample())
        store.save(sample().copy(notes = "updated"))
        assertEquals("updated", store.get("profile-1")?.notes)
        assertEquals(1, store.all().size)
        store.close()
    }

    @Test fun rejectsInvalidProfileAndSupportsDelete() {
        val context = org.robolectric.RuntimeEnvironment.getApplication() as Context
        context.deleteDatabase("ff_evidence.db")
        val store = FreeFireSettingsProfileStore(context)
        assertThrows(IllegalArgumentException::class.java) {
            store.save(sample().copy(settings = listOf(NumericGameSetting("general", 500, 0, 200))))
        }
        store.save(sample())
        assertTrue(store.delete("profile-1"))
        assertFalse(store.delete("profile-1"))
        store.close()
    }
}
