package com.bd4search.ffliveevidencemonitor

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertThrows
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class FreeFireSettingsProfileCodecTest {
    private fun sample() = FreeFireSettingsProfile(
        profileId = "portable-profile",
        edition = FreeFireEdition.FREE_FIRE_MAX,
        gameVersion = "user-version",
        deviceManufacturer = "Example",
        deviceModel = "Device",
        androidApiLevel = 34,
        displayWidthPx = 1080,
        displayHeightPx = 2400,
        refreshRateHz = 120f,
        captureSource = SettingsCaptureSource.MANUAL_ENTRY,
        capturedAtUtcMs = 1_767_000_000_000,
        settings = listOf(NumericGameSetting("general", 90, 0, 200, "General 90", "REVIEW_REQUIRED")),
        notes = "export test"
    )

    @Test fun exportImportRoundTripPreservesAllProfileFields() {
        val original = sample()
        assertEquals(original, FreeFireSettingsProfileCodec.import(FreeFireSettingsProfileCodec.export(original)))
    }

    @Test fun importCanAssignNewIdToAvoidOverwritingExistingProfile() {
        val imported = FreeFireSettingsProfileCodec.import(
            FreeFireSettingsProfileCodec.export(sample()), "new-local-id"
        )
        assertEquals("new-local-id", imported.profileId)
        assertNotEquals("portable-profile", imported.profileId)
    }

    @Test fun rejectsUnsupportedSchemaAndOutOfRangeValues() {
        assertThrows(IllegalArgumentException::class.java) {
            FreeFireSettingsProfileCodec.import("""{"schema_version":99,"profile":{}}""")
        }
        val invalid = FreeFireSettingsProfileCodec.export(sample())
            .replace("\"value\":90", "\"value\":999")
        assertThrows(IllegalArgumentException::class.java) {
            FreeFireSettingsProfileCodec.import(invalid)
        }
    }

    @Test fun rejectsUnknownEnumAndMalformedJson() {
        val invalidEnum = FreeFireSettingsProfileCodec.export(sample())
            .replace("FREE_FIRE_MAX", "UNKNOWN_GAME")
        assertThrows(IllegalArgumentException::class.java) {
            FreeFireSettingsProfileCodec.import(invalidEnum)
        }
        assertThrows(Exception::class.java) {
            FreeFireSettingsProfileCodec.import("not-json")
        }
    }
}
