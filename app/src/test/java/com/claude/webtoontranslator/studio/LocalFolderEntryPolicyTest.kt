package com.claude.webtoontranslator.studio

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class LocalFolderEntryPolicyTest {
    @Test
    fun includesDirectoriesAndOnlySupportedImageFiles() {
        assertTrue(LocalFolderEntryPolicy.include("Chapter 1", null, true))
        assertTrue(LocalFolderEntryPolicy.include("page.JPG", null, false))
        assertTrue(LocalFolderEntryPolicy.include("page.bin", "image/webp", false))
        assertFalse(LocalFolderEntryPolicy.include("notes.txt", "text/plain", false))
        assertFalse(LocalFolderEntryPolicy.include("animation.gif", "image/gif", false))
    }

    @Test
    fun naturalOrderingPlacesDirectoriesFirstAndSortsNumericNames() {
        val entries = listOf(
            LocalFolderEntry("f10", "page10.png", "image/png", 10, false),
            LocalFolderEntry("d2", "Chapter 2", "vnd.android.document/directory", null, true),
            LocalFolderEntry("f2", "page2.png", "image/png", 10, false),
            LocalFolderEntry("d10", "Chapter 10", "vnd.android.document/directory", null, true)
        )

        val sorted = LocalFolderEntryPolicy.sort(entries)

        assertEquals(
            listOf("Chapter 2", "Chapter 10", "page2.png", "page10.png"),
            sorted.map { it.displayName }
        )
    }

    @Test
    fun naturalComparisonDoesNotTreatLeadingZeroesAsLargerNumbers() {
        assertTrue(LocalFolderEntryPolicy.compareNatural("page2", "page10") < 0)
        assertTrue(LocalFolderEntryPolicy.compareNatural("page02", "page2") > 0)
    }
}
