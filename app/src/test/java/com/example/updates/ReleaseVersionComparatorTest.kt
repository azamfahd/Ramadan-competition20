package com.example.updates

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class ReleaseVersionComparatorTest {
    @Test
    fun comparesNumericSegmentsInsteadOfLexicographicText() {
        assertTrue(isRemoteVersionNewer("1.0.10", "1.0.9"))
        assertFalse(isRemoteVersionNewer("1.0.9", "1.0.10"))
        assertFalse(isRemoteVersionNewer("1.0.6", "1.0.6"))
    }

    @Test
    fun handlesDifferentSegmentCounts() {
        assertTrue(isRemoteVersionNewer("1.1", "1.0.99"))
        assertFalse(isRemoteVersionNewer("1.0.0", "1.0"))
    }

    @Test
    fun parsesReleaseNotesAndPrefersLatestApkAsset() {
        val json = """
            {
              "tag_name": "v1.0.15",
              "name": "المسابقة الرمضانية v1.0.15",
              "body": "## تحديث جديد\n- **تحسين:** إشعارات التحديث داخل التطبيق\n<!-- comment -->\nFull Changelog: https://example.com",
              "html_url": "https://github.com/azamfahd/Ramadan-competition20/releases/tag/v1.0.15",
              "updated_at": "2026-12-09T10:00:00Z",
              "draft": false,
              "prerelease": false,
              "assets": [
                {
                  "name": "ramadan-quiz-v1.0.15.apk",
                  "browser_download_url": "https://github.com/azamfahd/Ramadan-competition20/releases/download/v1.0.15/ramadan-quiz-v1.0.15.apk"
                },
                {
                  "name": "ramadan-quiz-latest.apk",
                  "browser_download_url": "https://github.com/azamfahd/Ramadan-competition20/releases/download/v1.0.15/ramadan-quiz-latest.apk"
                }
              ]
            }
        """.trimIndent()

        val parsed = parseLatestReleaseJson(json)
        assertNotNull(parsed)
        assertEquals("1.0.15", parsed!!.version)
        assertEquals("المسابقة الرمضانية v1.0.15", parsed.title)
        assertEquals(
            "https://github.com/azamfahd/Ramadan-competition20/releases/download/v1.0.15/ramadan-quiz-latest.apk",
            parsed.apkUrl
        )

        val formatted = formatReleaseNotesForUi(parsed.releaseNotes)
        assertTrue(formatted.contains("تحديث جديد"))
        assertTrue(formatted.contains("• تحسين: إشعارات التحديث داخل التطبيق"))
        assertFalse(formatted.contains("Full Changelog"))
        assertFalse(formatted.contains("<!--"))
    }

    @Test
    fun fallsBackToVersionedApkAndDetectsReleaseBodyChanges() {
        val baseJson = """
            {
              "tag_name": "v1.0.20",
              "name": "Release 1.0.20",
              "body": "- Initial notes",
              "html_url": "https://github.com/azamfahd/Ramadan-competition20/releases/tag/v1.0.20",
              "updated_at": "2026-12-09T10:00:00Z",
              "draft": false,
              "prerelease": false,
              "assets": [
                {
                  "name": "ramadan-quiz-v1.0.20.apk",
                  "browser_download_url": "https://github.com/azamfahd/Ramadan-competition20/releases/download/v1.0.20/ramadan-quiz-v1.0.20.apk"
                }
              ]
            }
        """.trimIndent()
        val editedJson = baseJson.replace("- Initial notes", "- Initial notes\n- Hotfix changelog")

        val first = parseLatestReleaseJson(baseJson)!!
        val edited = parseLatestReleaseJson(editedJson)!!

        assertEquals(
            "https://github.com/azamfahd/Ramadan-competition20/releases/download/v1.0.20/ramadan-quiz-v1.0.20.apk",
            first.downloadUrl
        )
        assertNotEquals(first.fingerprint, edited.fingerprint)
    }

    @Test
    fun ignoresDraftOrPrereleaseEntries() {
        val draftJson = """{"tag_name":"v1.0.99","draft":true,"prerelease":false,"assets":[]}"""
        val preJson = """{"tag_name":"v1.0.99","draft":false,"prerelease":true,"assets":[]}"""
        assertNull(parseLatestReleaseJson(draftJson))
        assertNull(parseLatestReleaseJson(preJson))
    }

    @Test
    fun formatsReleaseApkSizeInArabicSafely() {
        val json = """
            {
              "tag_name": "v1.0.25",
              "name": "Release 1.0.25",
              "body": "- Bug fix",
              "html_url": "https://github.com/azamfahd/Ramadan-competition20/releases/tag/v1.0.25",
              "updated_at": "2026-12-09T12:00:00Z",
              "draft": false,
              "prerelease": false,
              "assets": [
                {
                  "name": "ramadan-quiz-latest.apk",
                  "size": 12582912,
                  "browser_download_url": "https://github.com/azamfahd/Ramadan-competition20/releases/download/v1.0.25/ramadan-quiz-latest.apk"
                }
              ]
            }
        """.trimIndent()
        val parsed = parseLatestReleaseJson(json)!!
        assertEquals(12582912L, parsed.apkSizeBytes)
        assertEquals("12.0 ميجابايت", parsed.formattedSizeArabic())
        assertEquals("512 كيلوبايت", formatApkSizeArabic(512L * 1024L))
        assertNull(formatApkSizeArabic(0L))
    }

    @Test
    fun verifiesInAppUpdateDownloaderSetup() {
        val context = org.robolectric.RuntimeEnvironment.getApplication()
        val updatesDir = InAppUpdateDownloader.getUpdatesDir(context)
        assertTrue(updatesDir.exists())
        assertEquals("updates", updatesDir.name)

        // Initially idle
        assertEquals(InAppDownloadStatus.Idle, InAppUpdateDownloader.downloadStatusFlow.value)
    }
}
