package com.bd4search.ffliveevidencemonitor

import android.content.Context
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

    private fun newStore(): Pair<EvidenceDatabase, FreeFireSettingsProfileStore> {
        val context = org.robolectric.RuntimeEnvironment.getApplication() as Context
        context.deleteDatabase("ff_evidence.db")
        val database = EvidenceDatabase(context)
        return database to FreeFireSettingsProfileStore(database)
    }

    @Test fun savesAndReadsCompleteProfileThroughCanonicalDatabase() {
        val (database, store) = newStore()
        try {
            store.save(sample())
            assertEquals(sample(), store.get("profile-1"))
        } finally {
            database.close()
        }
    }

    @Test fun replacesExistingProfileById() {
        val (database, store) = newStore()
        try {
            store.save(sample())
            store.save(sample().copy(notes = "updated"))
            assertEquals("updated", store.get("profile-1")?.notes)
            assertEquals(1, store.all().size)
        } finally {
            database.close()
        }
    }

    @Test fun rejectsInvalidProfileAndSupportsDelete() {
        val (database, store) = newStore()
        try {
            assertThrows(IllegalArgumentException::class.java) {
                store.save(sample().copy(settings = listOf(NumericGameSetting("general", 500, 0, 200))))
            }
            store.save(sample())
            assertTrue(store.delete("profile-1"))
            assertFalse(store.delete("profile-1"))
        } finally {
            database.close()
        }
    }

    @Test fun savesAppendImmutableProfileHistory() {
        val (database, store) = newStore()
        try {
            store.save(sample())
            store.save(sample().copy(settings = listOf(NumericGameSetting("general", 100, 0, 200))))
            val history = store.history("profile-1")
            assertEquals(2, history.size)
            assertTrue(history.first().contains("\"value\":100"))
        } finally { database.close() }
    }

    @Test fun profileCanBeLinkedToExistingSessionAndDeletedCleanly() {
        val (database, store) = newStore()
        try {
            store.save(sample())
            database.createSession("session-linked", 1_000L, 500L, null)
            store.linkToSession("profile-1", "session-linked")
            assertEquals(listOf("session-linked"), store.sessionsForProfile("profile-1"))
            assertTrue(store.delete("profile-1"))
            assertTrue(store.history("profile-1").isEmpty())
            assertTrue(store.sessionsForProfile("profile-1").isEmpty())
        } finally { database.close() }
    }

    @Test fun cannotLinkUnknownSessionOrProfile() {
        val (database, store) = newStore()
        try {
            store.save(sample())
            assertThrows(IllegalArgumentException::class.java) {
                store.linkToSession("profile-1", "missing-session")
            }
            assertThrows(IllegalArgumentException::class.java) {
                store.linkToSession("missing-profile", "missing-session")
            }
        } finally { database.close() }
    }

    @Test fun profileTableIsOwnedByEvidenceDatabaseSchema() {
        val (database, store) = newStore()
        try {
            store.save(sample())
            assertEquals("profile-1", database.readableDatabase.rawQuery(
                "SELECT profile_id FROM freefire_settings_profiles", null
            ).use { cursor -> if (cursor.moveToFirst()) cursor.getString(0) else null })
        } finally {
            database.close()
        }
    }

    @Test fun profileAndHistorySaveRollBackTogetherWhenHistoryInsertFails() {
        val (database, store) = newStore()
        try {
            database.writableDatabase.execSQL(
                """CREATE TRIGGER reject_profile_history BEFORE INSERT ON freefire_profile_history
                    BEGIN SELECT RAISE(ABORT, 'simulated history failure'); END"""
            )
            assertThrows(Exception::class.java) { store.save(sample()) }
            assertNull(store.get("profile-1"))
            assertTrue(store.history("profile-1").isEmpty())
        } finally {
            database.close()
        }
    }
}
